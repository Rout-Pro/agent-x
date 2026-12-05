package com.gyan.agentx.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import net.ladenthin.llama.LlamaModel
import net.ladenthin.llama.kotlin.chatCompleteTextSuspend
import net.ladenthin.llama.kotlin.generateChatFlow
import net.ladenthin.llama.parameters.InferenceParameters
import net.ladenthin.llama.parameters.ModelParameters
import net.ladenthin.llama.value.ChatMessage as LlamaChatMessage
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin wrapper around the on-device llama.cpp runtime
 * (net.ladenthin:llama-android, published on Maven Central — real GGUF
 * inference, no vendored C++ tree). All native calls run off the main
 * thread. Only one model is loaded at a time; loading another unloads the
 * first. Nothing here fakes a reply: every failure is a real exception.
 */
@Singleton
class LocalInferenceEngine @Inject constructor() {

    companion object {
        /** Context window for on-device chat: small models, saves RAM. */
        const val CTX_SIZE = 2048

        /** Max new tokens per reply. */
        const val MAX_TOKENS = 512
    }

    @Volatile
    private var model: LlamaModel? = null

    @Volatile
    private var loadedModelId: String? = null

    val isLoaded: Boolean get() = model != null
    val currentModelId: String? get() = loadedModelId

    /**
     * Loads a GGUF file into llama.cpp. Blocking native call — runs on
     * Dispatchers.Default. Returns failure with the real error message.
     */
    suspend fun load(modelFile: File, modelId: String): Result<Unit> = runCatching {
        withContext(Dispatchers.Default) {
            unloadInternal()
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            val params = ModelParameters()
                .setModel(modelFile.absolutePath)
                .setCtxSize(CTX_SIZE)
                .setThreads(threads)
                .setPredict(MAX_TOKENS)
                .setTemp(0.7f)
            model = LlamaModel(params)
            loadedModelId = modelId
        }
    }

    /** Frees the loaded model. Safe to call when nothing is loaded. */
    fun unload() {
        unloadInternal()
    }

    private fun unloadInternal() {
        runCatching { model?.close() }
        model = null
        loadedModelId = null
    }

    /** One full on-device reply. Throws [AiException] when nothing is loaded. */
    suspend fun generate(request: AiRequest): AiResponse = withContext(Dispatchers.Default) {
        val active = model
            ?: throw AiException("No local model is loaded. Load one in AI Model Settings first.")
        val text = active.chatCompleteTextSuspend(buildParams(request))
        AiResponse(text = text, modelId = request.modelId)
    }

    /** Token-by-token on-device stream. Cancelling the flow stops the native run. */
    fun generateStream(request: AiRequest): Flow<String> = flow {
        val active = model
            ?: throw AiException("No local model is loaded. Load one in AI Model Settings first.")
        val params = buildParams(request)
        generateChatFlow(active, params).collect { output ->
            if (output.text.isNotEmpty()) emit(output.text)
        }
    }.flowOn(Dispatchers.Default)

    private fun buildParams(request: AiRequest): InferenceParameters {
        val messages = mutableListOf<LlamaChatMessage>()
        request.systemPrompt?.takeIf { it.isNotBlank() }?.let {
            messages += LlamaChatMessage("system", it)
        }
        for (turn in normalizeHistory(request.history, "user", "assistant")) {
            messages += LlamaChatMessage(turn.role, turn.text)
        }
        messages += LlamaChatMessage("user", request.prompt)
        return InferenceParameters.empty()
            .withMessages(messages)
            .withTemperature(0.7f)
            .withTopP(0.9f)
            .withNPredict(MAX_TOKENS)
    }
}
