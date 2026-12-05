package com.gyan.agentx.ai

import com.gyan.agentx.domain.model.ProviderType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-device AI provider (Phase 7). Chat runs through the local llama.cpp
 * runtime — no network, no key, no usage tracking (there is no cloud call
 * to count). A local model is loaded on demand when a chat starts: if it
 * is downloaded but not loaded yet, this loads it first; if it is not
 * downloaded, the error says so honestly instead of faking a reply.
 */
@Singleton
class LocalAIProvider @Inject constructor(
    private val manager: LocalModelManager,
    private val engine: LocalInferenceEngine
) : AiProvider {

    override val providerType: ProviderType = ProviderType.LOCAL
    override val displayName: String = "Local (on-device)"

    /** Loads the requested model if needed, then generates one full reply. */
    override suspend fun generate(request: AiRequest): AiResponse {
        ensureLoaded(request.modelId)
        return try {
            engine.generate(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            throw e
        } catch (e: Exception) {
            throw AiException("Local inference failed: ${e.message ?: "unknown error"}. Try again.")
        }
    }

    /** Loads the requested model if needed, then streams tokens live. */
    override fun generateStream(request: AiRequest): Flow<String> = flow {
        ensureLoaded(request.modelId)
        try {
            emitAll(engine.generateStream(request))
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            throw e
        } catch (e: Exception) {
            throw AiException("Local inference failed: ${e.message ?: "unknown error"}. Try again.")
        }
    }

    override suspend fun testConnection(): AiConnectionResult {
        if (!manager.localAiEnabled.value) {
            return AiConnectionResult.NotConfigured(
                "Local AI is turned off. Enable it in AI Model Settings."
            )
        }
        val loadedId = engine.currentModelId
        if (engine.isLoaded && loadedId != null) {
            val name = LocalModelCatalog.byId(loadedId)?.displayName ?: loadedId
            return AiConnectionResult.Success(
                "Local model $name is loaded and ready — replies run on this phone, offline."
            )
        }
        val downloaded = LocalModelCatalog.models.firstOrNull { manager.isDownloaded(it.id) }
        if (downloaded != null) {
            return AiConnectionResult.Success(
                "${downloaded.displayName} is downloaded — it loads automatically when you chat."
            )
        }
        return AiConnectionResult.NotConfigured(
            "No local model downloaded yet. Download one below to chat on-device."
        )
    }

    private suspend fun ensureLoaded(modelId: String) {
        if (engine.isLoaded && engine.currentModelId == modelId) return
        val result = manager.loadModel(modelId)
        result.onFailure { error ->
            throw AiException(error.message ?: "Local model could not be loaded.")
        }
    }
}
