package com.gyan.agentx.ai

import com.gyan.agentx.domain.model.AiModel
import com.gyan.agentx.domain.model.ModelStatus
import com.gyan.agentx.domain.model.ProviderType

/**
 * Model catalog — metadata only. No implementations, no network calls, no keys.
 * Free-tier flags describe the provider's public free tier; paid models are
 * never described as free. Status is metadata: screens compute the live
 * connection state from the user's saved key (Phase 3).
 */
object ModelCatalog {

    /** The default model used when an agent's model is unavailable. */
    const val DEFAULT_MODEL_ID = "gemini-2.0-flash"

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
            id = "gemini-2.0-flash-lite",
            name = "Gemini 2.0 Flash-Lite",
            provider = ProviderType.GEMINI,
            description = "Smallest, cheapest fast model. Free tier available.",
            isFreeTier = true,
            contextWindow = "1M tokens",
            status = ModelStatus.NOT_CONNECTED
        ),
        AiModel(
            id = "gemini-1.5-flash",
            name = "Gemini 1.5 Flash",
            provider = ProviderType.GEMINI,
            description = "Previous-generation fast model. Free tier available.",
            isFreeTier = true,
            contextWindow = "1M tokens",
            status = ModelStatus.NOT_CONNECTED
        ),
        AiModel(
            id = "gemini-1.5-pro",
            name = "Gemini 1.5 Pro",
            provider = ProviderType.GEMINI,
            description = "Strong reasoning model. Paid model — not free.",
            isFreeTier = false,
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
            id = "smollm2-360m-q8",
            name = "SmolLM2 360M (Local, GGUF Q8)",
            provider = ProviderType.LOCAL,
            description = "Smallest on-device model, about 369 MB download. Needs 3 GB+ RAM.",
            isFreeTier = true,
            contextWindow = "8K tokens",
            status = ModelStatus.NOT_CONNECTED
        ),
        AiModel(
            id = "qwen2.5-0.5b-q4",
            name = "Qwen 2.5 0.5B (Local, GGUF Q4)",
            provider = ProviderType.LOCAL,
            description = "Tiny on-device model, about 469 MB download. Needs 3 GB+ RAM.",
            isFreeTier = true,
            contextWindow = "32K tokens",
            status = ModelStatus.NOT_CONNECTED
        ),
        AiModel(
            id = "qwen2.5-1.5b-q4",
            name = "Qwen 2.5 1.5B (Local, GGUF Q4)",
            provider = ProviderType.LOCAL,
            description = "Small on-device model, about 1.0 GB download. Needs 4 GB+ RAM.",
            isFreeTier = true,
            contextWindow = "32K tokens",
            status = ModelStatus.NOT_CONNECTED
        ),
        AiModel(
            id = "qwen2.5-3b-q4",
            name = "Qwen 2.5 3B (Local, GGUF Q4)",
            provider = ProviderType.LOCAL,
            description = "Most capable on-device model, about 2.0 GB download. Needs 6 GB+ RAM.",
            isFreeTier = true,
            contextWindow = "32K tokens",
            status = ModelStatus.NOT_CONNECTED
        )
    )

    fun modelsFor(provider: ProviderType): List<AiModel> =
        models.filter { it.provider == provider }

    fun byId(id: String): AiModel? = models.firstOrNull { it.id == id }
}
