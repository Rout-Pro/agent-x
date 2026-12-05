package com.gyan.agentx.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConvertersTest {

    private val converters = Converters()

    @Test
    fun stringSetRoundTrip() {
        val original = setOf("web_search", "code_execution", "image_generation")
        val stored = converters.fromStringSet(original)
        assertEquals(original, converters.toStringSet(stored))
    }

    @Test
    fun emptySetRoundTrip() {
        assertEquals(emptySet<String>(), converters.toStringSet(converters.fromStringSet(emptySet())))
    }

    @Test
    fun stringListRoundTripPreservesOrder() {
        val original = listOf("doc-a", "doc-b", "doc-c")
        assertEquals(original, converters.toStringList(converters.fromStringList(original)))
    }

    @Test
    fun emptyListRoundTrip() {
        assertEquals(emptyList<String>(), converters.toStringList(converters.fromStringList(emptyList())))
    }

    @Test
    fun specialCharactersSurviveRoundTrip() {
        val original = setOf("a\"b", "c,d", "emoji \uD83D\uDE00", "line\nbreak")
        assertEquals(original, converters.toStringSet(converters.fromStringSet(original)))
        val listOriginal = listOf("quote\"here", "back\\slash")
        assertEquals(listOriginal, converters.toStringList(converters.fromStringList(listOriginal)))
    }

    @Test
    fun invalidJsonFallsBackToEmpty() {
        assertEquals(emptySet<String>(), converters.toStringSet("not json at all"))
        assertEquals(emptyList<String>(), converters.toStringList("{bad"))
        assertTrue(converters.toStringSet("").isEmpty())
    }
}
