package com.gyan.agentx.agents.orchestration

import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.AgentRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskPlannerTest {

    private val planner = TaskPlanner()

    private fun agent(name: String, role: AgentRole) = Agent(
        id = name,
        name = name,
        role = role,
        instructions = "Do the job properly.",
        modelId = "gemini-2.0-flash",
        tools = emptyList(),
        createdAt = 0L
    )

    @Test
    fun blankGoalIsInvalid() {
        assertEquals("Describe the task first.", planner.validate("   ", listOf(agent("A", AgentRole.ASSISTANT))))
    }

    @Test
    fun emptyChainIsInvalid() {
        assertEquals("Pick at least one agent for the chain.", planner.validate("Write a report", emptyList()))
    }

    @Test
    fun chainOverFiveIsInvalid() {
        val six = (1..6).map { agent("Agent$it", AgentRole.ASSISTANT) }
        assertEquals("A task can chain at most 5 agents.", planner.validate("Write a report", six))
    }

    @Test
    fun fiveAgentsAreValid() {
        val five = (1..5).map { agent("Agent$it", AgentRole.ASSISTANT) }
        assertNull(planner.validate("Write a report", five))
    }

    @Test
    fun suggestChainOrdersByRole() {
        val agents = listOf(
            agent("Writer", AgentRole.WRITER),
            agent("Helper", AgentRole.ASSISTANT),
            agent("Researcher", AgentRole.RESEARCHER),
            agent("Analyst", AgentRole.ANALYST)
        )
        val chain = planner.suggestChain(agents)
        assertEquals(
            listOf("Researcher", "Analyst", "Writer", "Helper"),
            chain.map { it.name }
        )
    }

    @Test
    fun suggestChainCapsAtFive() {
        val seven = (1..7).map { agent("Agent$it", AgentRole.ASSISTANT) }
        assertEquals(5, planner.suggestChain(seven).size)
        assertTrue(planner.suggestChain(emptyList()).isEmpty())
    }
}
