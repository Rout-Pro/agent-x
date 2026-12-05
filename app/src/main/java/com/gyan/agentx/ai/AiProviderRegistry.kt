package com.gyan.agentx.ai

import com.gyan.agentx.domain.model.AppSettings
import com.gyan.agentx.domain.model.ProviderType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves the right [AiProvider] for a model id or provider type.
 * Local models are served by the on-device provider (Phase 7).
 */
@Singleton
class AiProviderRegistry @Inject constructor(
    val geminiProvider: GeminiProvider,
    val openAiProvider: OpenAiCompatibleProvider,
    val localProvider: LocalAIProvider
) {
    fun providerForModel(modelId: String): AiProvider? {
        val model = ModelCatalog.byId(modelId) ?: return null
        return providerForType(model.provider)
    }

    fun providerForType(type: ProviderType): AiProvider? = when (type) {
        ProviderType.GEMINI -> geminiProvider
        ProviderType.OPENAI_COMPATIBLE -> openAiProvider
        ProviderType.LOCAL -> localProvider
    }

    /** Whether the user has configured credentials for this provider. */
    fun isConfigured(type: ProviderType, settings: AppSettings): Boolean = when (type) {
        ProviderType.GEMINI -> settings.geminiApiKey.isNotBlank()
        ProviderType.OPENAI_COMPATIBLE ->
            settings.openAiApiKey.isNotBlank() && settings.openAiBaseUrl.isNotBlank()
        ProviderType.LOCAL -> settings.localAiEnabled
    }
}
