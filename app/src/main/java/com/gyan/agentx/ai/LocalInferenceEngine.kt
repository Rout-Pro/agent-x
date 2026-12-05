package com.gyan.agentx.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import net.ladenthin.llama.LlamaIterable
import net.ladenthin.llama.LlamaIterator
import net.ladenthin.llama.LlamaModel
import net.ladenthin.llama.parameters.ChatRequest
import net.ladenthin.llama.parameters.InferenceParameters
import net.ladenthin.llama.parameters.ModelParameters
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin wrapper around the on-device llama.cpp runtime
 * (net.ladenthin:llama-android, published on Maven Central — real GGUF
 * inference, no vendored C++ tree). All native calls run off the main
 * thread. Only one model is loaded at a time; loading another unloads the
 * first. Nothing here fakes a reply: every failure is a real exception.
 *
 * Pure-Java API only: the Kotlin facade artifact was removed because it is
 * compiled with Kotlin 2.4.21 and pulls kotlin-stdlib 2.4.21 /
 * kotlinx-coroutines 1.11.0, whose Kotlin metadata (2.4.0 / 2.2.0) Room
 * 2.6.1's kapt metadata reader cannot read — that broke the build at
 * :app:kaptDebugKotlin. The llama-android AAR is pure Java (no Kotlin
 * metadata at all), so Room and the Kotlin 2.0.21 compiler consume it
 * freely. Chat uses [LlamaModel.chat] with the model's chat template;
 * streaming uses [LlamaModel.generate] over a [LlamaIterable] whose
 * iterator is cancelled for real when the flow is cancelled.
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
        val text = try {
            chatWithTemplate(active, request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Chat-template path failed (some GGUF files ship no usable
            // template): fall back to plain completion with the same context.
            chatPlain(active, request)
        }
        AiResponse(text = text, modelId = request.modelId)
    }

    /** Token-by-token on-device stream. Cancelling the flow stops the native run. */
    fun generateStream(request: AiRequest): Flow<String> = callbackFlow {
        val active = model
            ?: throw AiException("No local model is loaded. Load one in AI Model Settings first.")
        val params = InferenceParameters.empty().withPrompt(buildPlainPrompt(request))
            .withTemperature(0.7f)
            .withTopP(0.95f)
            .withNPredict(MAX_TOKENS)
            .withStream(true)
        val iterable: LlamaIterable = active.generate(params)
        val iterator: LlamaIterator = iterable.iterator() as LlamaIterator
        try {
            while (iterator.hasNext()) {
                ensureActive()
                val output = iterator.next()
                if (output.stop) break
                if (output.text.isNotEmpty()) trySend(output.text)
            }
            close()
        } finally {
            runCatching { iterator.cancel() }
            runCatching { iterable.close() }
        }
        awaitClose {
            runCatching { iterator.cancel() }
            runCatching { iterable.close() }
        }
    }.flowOn(Dispatchers.Default)

    /**
     * Chat via the model's chat template: system prompt, history, then the
     * user turn, with sampling tuned for chat (temp 0.7, top-p 0.9).
     */
    private fun chatWithTemplate(active: LlamaModel, request: AiRequest): String {
        val chatRequest = ChatRequest.empty()
        request.systemPrompt?.takeIf { it.isNotBlank() }?.let {
            chatRequest.appendMessage("system", it)
        }
        for (turn in normalizeHistory(request.history, "user", "assistant")) {
            chatRequest.appendMessage(turn.role, turn.text)
        }
        chatRequest.appendMessage("user", request.prompt)
        chatRequest.withInferenceCustomizer { params ->
            params.withTemperature(0.7f).withTopP(0.9f).withNPredict(MAX_TOKENS)
        }
        return active.chat(chatRequest).getFirstContent()
    }

    /** Plain completion over the same context, used when chat() fails. */
    private fun chatPlain(active: LlamaModel, request: AiRequest): String {
        val params = InferenceParameters.empty().withPrompt(buildPlainPrompt(request))
            .withTemperature(0.7f)
            .withTopP(0.9f)
            .withNPredict(MAX_TOKENS)
        return active.chatCompleteText(params)
    }

    /** System prompt + history + user turn as plain text, for completion calls. */
    private fun buildPlainPrompt(request: AiRequest): String {
        val lines = StringBuilder()
        request.systemPrompt?.takeIf { it.isNotBlank() }?.let {
            lines.append(it).append("\n\n")
        }
        for (turn in normalizeHistory(request.history, "user", "assistant")) {
            val label = if (turn.role == "user") "User" else "Assistant"
            lines.append(label).append(": ").append(turn.text).append("\n\n")
        }
        lines.append("User: ").append(request.prompt).append("\nAssistant:")
        return lines.toString()
    }
}
