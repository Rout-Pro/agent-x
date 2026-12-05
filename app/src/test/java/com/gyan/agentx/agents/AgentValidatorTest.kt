package com.gyan.agentx.agents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentValidatorTest {

    @Test
    fun blankNameIsInvalid() {
        val result = AgentValidator.validate("", "Do research and write a summary.")
        assertFalse(result.isValid)
        assertEquals("Agent name is required.", result.nameError)
    }

    @Test
    fun shortNameIsInvalid() {
        val result = AgentValidator.validate("Ab", "Do research and write a summary.")
        assertFalse(result.isValid)
        assertEquals("Name must be at least 3 characters.", result.nameError)
    }

    @Test
    fun longNameIsInvalid() {
        val result = AgentValidator.validate("A".repeat(41), "Do research and write a summary.")
        assertFalse(result.isValid)
        assertEquals("Name must be under 40 characters.", result.nameError)
    }

    @Test
    fun blankInstructionsAreInvalid() {
        val result = AgentValidator.validate("Researcher", "")
        assertFalse(result.isValid)
        assertEquals(
            "Instructions are required — tell the agent what to do.",
            result.instructionsError
        )
    }

    @Test
    fun shortInstructionsAreInvalid() {
        val result = AgentValidator.validate("Researcher", "Too short")
        assertFalse(result.isValid)
        assertEquals("Instructions must be at least 10 characters.", result.instructionsError)
    }

    @Test
    fun validAgentPasses() {
        val result = AgentValidator.validate("Researcher", "Do research and write a summary.")
        assertTrue(result.isValid)
        assertNull(result.nameError)
        assertNull(result.instructionsError)
    }

    @Test
    fun whitespaceOnlyNameIsInvalid() {
        val result = AgentValidator.validate("   ", "Do research and write a summary.")
        assertFalse(result.isValid)
    }
}
