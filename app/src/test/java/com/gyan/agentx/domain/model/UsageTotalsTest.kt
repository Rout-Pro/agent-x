package com.gyan.agentx.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageTotalsTest {

    @Test
    fun firstCallStartsToday() {
        val next = applyUsage(UsageTotals.EMPTY, "2026-12-05", 120, 45)
        assertEquals(UsageTotals("2026-12-05", 1, 120, 45), next)
    }

    @Test
    fun sameDayAccumulates() {
        val current = UsageTotals("2026-12-05", 2, 300, 150)
        val next = applyUsage(current, "2026-12-05", 100, 50)
        assertEquals(UsageTotals("2026-12-05", 3, 400, 200), next)
    }

    @Test
    fun newDayResetsEverything() {
        val current = UsageTotals("2026-12-04", 9, 5000, 2500)
        val next = applyUsage(current, "2026-12-05", 80, 20)
        assertEquals(UsageTotals("2026-12-05", 1, 80, 20), next)
    }

    @Test
    fun emptyDateStartsFresh() {
        val next = applyUsage(UsageTotals.EMPTY, "2026-12-05", 0, 0)
        assertEquals(UsageTotals("2026-12-05", 1, 0, 0), next)
    }
}
