package com.gyan.agentx.domain.model

/**
 * Pure per-day usage totals (Phase 3 storage, Phase 9 test).
 * [applyUsage] is the single place that decides whether a new call counts
 * toward today or starts a fresh day — no Android, no DataStore, unit tested.
 */
data class UsageTotals(
    /** ISO date (yyyy-MM-dd) these totals belong to, "" when nothing recorded yet. */
    val date: String,
    val requests: Int,
    val promptTokens: Int,
    val completionTokens: Int
) {
    companion object {
        val EMPTY = UsageTotals(date = "", requests = 0, promptTokens = 0, completionTokens = 0)
    }
}

/** Adds one provider call to the totals. A new day resets everything first. */
fun applyUsage(
    current: UsageTotals,
    today: String,
    promptTokens: Int,
    completionTokens: Int
): UsageTotals {
    if (current.date != today) {
        return UsageTotals(
            date = today,
            requests = 1,
            promptTokens = promptTokens,
            completionTokens = completionTokens
        )
    }
    return current.copy(
        requests = current.requests + 1,
        promptTokens = current.promptTokens + promptTokens,
        completionTokens = current.completionTokens + completionTokens
    )
}
