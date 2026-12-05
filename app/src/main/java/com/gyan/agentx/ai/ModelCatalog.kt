package com.gyan.agentx.ai

import com.gyan.agentx.domain.model.AiModel
import com.gyan.agentx.domain.model.ModelStatus
import com.gyan.agentx.domain.model.ProviderType

/**
 * Model catalog — metadata only. No implementations, no network calls, no keys.
 * Free-tier flags describe the provider's public free tier; paid models are
 * never described as free. All models are NOT_CONNECTED until Phase 3.
 */
object ModelCatalog {

    val models: List<AiModel> = listOf(
        AiModel(
            id = "gemini-2.0-flash",
            name = "Gemini 2.0 Flash",
            provider = ProviderType.GEMINI,
            description = "Fast general model. Free tier available on Google AI Studio.",
            isFreeTier = true,
            contextWindow = "1M tokens",
            status = ModelStatus.NOT_CONNECTED
        ),
        AiModel(
            id = "gemini-1.5-pro",
            name = "Gemini 1.5 Pro",
            provider = ProviderType.GEMINI,
            description = "Strong reasoning model. Free tier with daily limits.",
            isFreeTier = true,
            contextWindow = "2M tokens",
            status = ModelStatus.NOT_CONNECTED
        ),
        AiModel(
            id = "gpt-4o-mini",
            name = "GPT-4o mini (OpenAI-compatible)",
            provider = ProviderType.OPENAI_COMPATIBLE,
            description = "OpenAI-compatible endpoint. Paid model — needs your own key.",
            isFreeTier = false,
            contextWindow = "128K tokens",
            status = ModelStatus.NOT_CONNECTED
        ),
        AiModel(
            id = "llama-3.2-3b-q4",
            name = "Llama 3.2 3B (Local, GGUF Q4)",
            provider = ProviderType.LOCAL,
            description = "On-device model, about 2 GB download. Needs 6 GB+ RAM.",
            isFreeTier = true,
            contextWindow = "8K tokens",
            status = ModelStatus.COMING_SOON
        ),
        AiModel(
            id = "qwen2.5-1.5b-q4",
            name = "Qwen 2.5 1.5B (Local, GGUF Q4)",
            provider = ProviderType.LOCAL,
            description = "Small on-device model, about 1 GB download. Needs 4 GB+ RAM.",
            isFreeTier = true,
            contextWindow = "32K tokens",
            status = ModelStatus.COMING_SOON
        )
    )

    fun modelsFor(provider: ProviderType): List<AiModel> =
        models.filter { it.provider == provider }

    fun byId(id: String): AiModel? = models.firstOrNull { it.id == id }
}
