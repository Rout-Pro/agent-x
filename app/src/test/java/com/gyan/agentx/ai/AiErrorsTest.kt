package com.gyan.agentx.ai

import com.gyan.agentx.domain.model.ChatMessage
import com.gyan.agentx.domain.model.ChatRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiErrorsTest {

    @Test
    fun invalidKeyMapsToKeyMessage() {
        val message = mapProviderError(401, null)
        assertTrue("bad key" in message.lowercase() || "api key" in message.lowercase())
    }

    @Test
    fun rateLimitMapsToFreeTierMessage() {
        val message = mapProviderError(429, null)
        assertTrue("limit" in message.lowercase())
    }

    @Test
    fun serverErrorMapsToProviderTrouble() {
        val message = mapProviderError(503, null)
        assertTrue("trouble" in message.lowercase())
    }

    @Test
    fun notFoundMapsToModelMessage() {
        val message = mapProviderError(404, null)
        assertTrue("model" in message.lowercase())
    }

    @Test
    fun badRequestKeepsServerDetail() {
        val message = mapProviderError(400, "API_KEY_INVALID")
        assertTrue("API_KEY_INVALID" in message)
    }

    @Test
    fun unknownCodeFallsBackToDetailOrCode() {
        assertEquals("Something odd happened.", mapProviderError(418, "Something odd happened."))
        assertTrue("418" in mapProviderError(418, null))
    }

    private fun message(role: ChatRole, content: String) = ChatMessage(
        id = "m",
        agentId = "a",
        role = role,
        content = content,
        timestamp = 0L
    )

    @Test
    fun normalizeHistoryDropsLeadingAssistantTurns() {
        val turns = normalizeHistory(
            listOf(
                message(ChatRole.AGENT, "Hello!"),
                message(ChatRole.USER, "Hi there"),
                message(ChatRole.AGENT, "How can I help?")
            ),
            "user",
            "model"
        )
        assertEquals(listOf("user", "model"), turns.map { it.role })
        assertEquals("Hi there", turns[0].text)
    }

    @Test
    fun normalizeHistoryMergesConsecutiveSameRoleTurns() {
        val turns = normalizeHistory(
            listOf(
                message(ChatRole.USER, "First part"),
                message(ChatRole.USER, "Second part"),
                message(ChatRole.AGENT, "Answer")
            ),
            "user",
            "model"
        )
        assertEquals(2, turns.size)
        assertEquals("First part\nSecond part", turns[0].text)
    }

    @Test
    fun normalizeHistorySkipsEmptyTurns() {
        val turns = normalizeHistory(
            listOf(
                message(ChatRole.USER, "   "),
                message(ChatRole.USER, "Real question")
            ),
            "user",
            "model"
        )
        assertEquals(1, turns.size)
        assertEquals("Real question", turns[0].text)
    }
}
