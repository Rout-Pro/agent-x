package com.gyan.agentx.agents.orchestration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultCollectorTest {

    private val collector = ResultCollector()

    @Test
    fun inputWithoutPriorsIsJustTheGoal() {
        assertEquals("Write a report", collector.buildInput("Write a report", emptyList()))
    }

    @Test
    fun inputIncludesEveryPriorOutputWithLabels() {
        val input = collector.buildInput(
            "Write a report",
            listOf(
                "Researcher" to "Found three sources.",
                "Analyst" to "Key trend: prices rising."
            )
        )
        assertTrue("Write a report" in input)
        assertTrue("Result from Researcher:\nFound three sources." in input)
        assertTrue("Result from Analyst:\nKey trend: prices rising." in input)
    }

    @Test
    fun finalResultIsTheLastOutput() {
        assertEquals("Done.", collector.finalResult(listOf("First.", "Second.", "Done.")))
    }

    @Test
    fun finalResultIsNullWhenNothingSucceeded() {
        assertNull(collector.finalResult(emptyList()))
    }
}
