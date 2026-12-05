package com.gyan.agentx.agents.orchestration

import com.gyan.agentx.ai.AiProvider
import com.gyan.agentx.ai.AiProviderRegistry
import com.gyan.agentx.ai.LocalModelCatalog
import com.gyan.agentx.ai.LocalModelManager
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.ProviderType
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Result of resolving an agent to a provider. */
sealed class SelectionResult {
    data class Ready(val provider: AiProvider) : SelectionResult()
    data class NotReady(val message: String) : SelectionResult()
}

/** Resolves an agent to a real, configured provider — or an honest reason why not. */
class AgentSelector @Inject constructor(
    private val registry: AiProviderRegistry,
    private val settingsRepository: SettingsRepository,
    private val localModelManager: LocalModelManager
) {
    suspend fun select(agent: Agent): SelectionResult {
        val provider = registry.providerForModel(agent.modelId)
            ?: return SelectionResult.NotReady(
                "Agent “${agent.name}” uses a model that is not available. " +
                    "Pick an agent with a Gemini model."
            )
        val settings = settingsRepository.settings.first()
        if (!registry.isConfigured(provider.providerType, settings)) {
            return if (provider.providerType == ProviderType.LOCAL) {
                SelectionResult.NotReady(
                    "Local AI is turned off. Enable it in AI Model Settings " +
                        "to run ${agent.name}."
                )
            } else {
                SelectionResult.NotReady(
                    "Add your ${provider.displayName} API key in AI Model Settings " +
                        "to run ${agent.name}."
                )
            }
        }
        if (provider.providerType == ProviderType.LOCAL &&
            !localModelManager.isDownloaded(agent.modelId)
        ) {
            val name = LocalModelCatalog.byId(agent.modelId)?.displayName ?: agent.modelId
            return SelectionResult.NotReady(
                "Download $name in AI Model Settings to run ${agent.name} — " +
                    "local chat works offline once downloaded."
            )
        }
        return SelectionResult.Ready(provider)
    }
}
