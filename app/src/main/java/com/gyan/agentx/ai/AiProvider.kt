package com.gyan.agentx.ai

import com.gyan.agentx.domain.model.ProviderType
import kotlinx.coroutines.flow.Flow

/** A single chat request. No credentials travel with it — providers resolve them server-side. */
data class AiRequest(
    val prompt: String,
    val modelId: String,
    val systemPrompt: String? = null
)

/** A completed provider response. */
data class AiResponse(
    val text: String,
    val modelId: String,
    val tokensUsed: Int? = null
)

/** Honest result of a provider connection test. */
sealed class AiConnectionResult {
    /** The provider has no configured backend yet (Phase 3). */
    data class NotConfigured(val message: String) : AiConnectionResult()
    data class Success(val message: String) : AiConnectionResult()
    data class Failure(val message: String) : AiConnectionResult()
}

/** Thrown by providers on real failures. Messages are safe to show to the user. */
class AiException(message: String) : Exception(message)

/**
 * Provider-independent AI interface.
 * Implementations land in Phase 3 (Gemini via secure backend proxy) and Phase 7 (local).
 * No implementation may hardcode API keys or fake responses.
 */
interface AiProvider {
    val providerType: ProviderType
    val displayName: String

    /** One full response. Implementations must support cancellation via the caller's scope. */
    suspend fun generate(request: AiRequest): AiResponse

    /** Token-by-token stream where the provider supports it. */
    fun generateStream(request: AiRequest): Flow<String>

    /** Checks the provider setup without spending usage. */
    suspend fun testConnection(): AiConnectionResult
}
