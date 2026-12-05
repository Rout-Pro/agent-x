package com.gyan.agentx.ai

import com.gyan.agentx.data.repository.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records real token usage (from the provider's usageMetadata) into DataStore.
 * Only real numbers are ever stored — zeros until the first real call.
 */
@Singleton
class UsageTracker @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    suspend fun record(promptTokens: Int, completionTokens: Int) {
        if (promptTokens <= 0 && completionTokens <= 0) return
        runCatching { settingsRepository.recordUsage(promptTokens, completionTokens) }
    }
}
