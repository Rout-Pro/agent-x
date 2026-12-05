package com.gyan.agentx.integrations.supabase

import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.AgentRole
import com.gyan.agentx.integrations.supabase.SupabaseSync.planSync
import com.gyan.agentx.integrations.supabase.SupabaseSync.toAgent
import com.gyan.agentx.integrations.supabase.SupabaseSync.toRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseSyncTest {

    private fun agent(id: String, updatedAt: Long, name: String = "Agent") = Agent(
        id = id,
        name = name,
        role = AgentRole.RESEARCHER,
        instructions = "Do research properly.",
        modelId = "gemini-2.0-flash",
        tools = listOf("web_search"),
        knowledgeAccess = listOf("doc-a"),
        createdAt = 1000L,
        updatedAt = updatedAt
    )

    @Test
    fun localOnlyAgentsUpload() {
        val plan = planSync(listOf(agent("a", 100), agent("b", 100)), emptyList())
        assertEquals(listOf("a", "b"), plan.toUpload.map { it.id })
        assertTrue(plan.toApplyLocally.isEmpty())
    }

    @Test
    fun remoteOnlyAgentsDownload() {
        val plan = planSync(emptyList(), listOf(agent("x", 100), agent("y", 100)))
        assertTrue(plan.toUpload.isEmpty())
        assertEquals(listOf("x", "y"), plan.toApplyLocally.map { it.id })
    }

    @Test
    fun newerLocalVersionUploads() {
        val plan = planSync(listOf(agent("a", 200)), listOf(agent("a", 100)))
        assertEquals(listOf("a"), plan.toUpload.map { it.id })
        assertTrue(plan.toApplyLocally.isEmpty())
    }

    @Test
    fun newerRemoteVersionDownloads() {
        val plan = planSync(listOf(agent("a", 100)), listOf(agent("a", 200)))
        assertTrue(plan.toUpload.isEmpty())
        assertEquals(listOf("a"), plan.toApplyLocally.map { it.id })
    }

    @Test
    fun equalTimestampsMeanAlreadyInSync() {
        val plan = planSync(listOf(agent("a", 100)), listOf(agent("a", 100)))
        assertTrue(plan.toUpload.isEmpty())
        assertTrue(plan.toApplyLocally.isEmpty())
    }

    @Test
    fun mixedPlanSplitsCorrectly() {
        val local = listOf(agent("local-only", 100), agent("newer-local", 300), agent("newer-remote", 100))
        val remote = listOf(agent("remote-only", 100), agent("newer-local", 200), agent("newer-remote", 400))
        val plan = planSync(local, remote)
        assertEquals(setOf("local-only", "newer-local"), plan.toUpload.map { it.id }.toSet())
        assertEquals(
            setOf("remote-only", "newer-remote"),
            plan.toApplyLocally.map { it.id }.toSet()
        )
    }

    @Test
    fun rowRoundTripPreservesEveryField() {
        val original = agent("a", 12345L, "Researcher One")
        val restored = original.toRow("user-42").toAgent()
        assertEquals(original.id, restored.id)
        assertEquals(original.name, restored.name)
        assertEquals(original.role, restored.role)
        assertEquals(original.instructions, restored.instructions)
        assertEquals(original.modelId, restored.modelId)
        assertEquals(original.tools, restored.tools)
        assertEquals(original.knowledgeAccess, restored.knowledgeAccess)
        assertEquals(original.createdAt, restored.createdAt)
        assertEquals(original.updatedAt, restored.updatedAt)
        assertEquals("user-42", original.toRow("user-42").ownerId)
    }

    @Test
    fun unknownRoleFallsBackToCustom() {
        val row = agent("a", 100).toRow("user-42").copy(role = "NOT_A_ROLE")
        assertEquals(AgentRole.CUSTOM, row.toAgent().role)
    }

    @Test
    fun syncResultCountsTotalChanges() {
        val result = SupabaseSync.SyncResult(
            uploaded = 2, downloaded = 1, updatedLocal = 1, updatedRemote = 0,
            syncedAtMillis = 123L
        )
        assertEquals(4, result.totalChanged)
    }
}
