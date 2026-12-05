package com.gyan.agentx.ai

import com.google.gson.Gson
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.ProviderType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * OpenAI-compatible provider: any server speaking the OpenAI chat API
 * (OpenAI, Groq, Together, OpenRouter, a local Ollama/LM Studio server, ...).
 * Base URL and key are both user-entered in AI Model Settings and stored in
 * DataStore. Neither is ever hardcoded or logged.
 */
@Singleton
class OpenAiCompatibleProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val settingsRepository: SettingsRepository,
    private val usageTracker: UsageTracker
) : AiProvider {

    override val providerType: ProviderType = ProviderType.OPENAI_COMPATIBLE
    override val displayName: String = "OpenAI-compatible"

    private val gson = Gson()

    /** Retrofit needs a syntactically valid base URL; real calls use @Url. */
    private val api: OpenAiApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.openai.com/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(OpenAiApi::class.java)
    }

    private data class Credentials(val baseUrl: String, val apiKey: String)

    private suspend fun credentials(): Credentials? {
        val settings = settingsRepository.settings.first()
        val key = settings.openAiApiKey.takeIf { it.isNotBlank() } ?: return null
        val base = settings.openAiBaseUrl.trim().trimEnd('/').ifBlank { "https://api.openai.com/v1" }
        return Credentials(base, key)
    }

    private fun completionsUrl(baseUrl: String) = "$baseUrl/chat/completions"

    private fun modelsUrl(baseUrl: String) = "$baseUrl/models"

    private fun buildRequest(request: AiRequest): OpenAiChatRequest {
        val historyTurns = normalizeHistory(request.history, "user", "assistant")
        val messages = mutableListOf<OpenAiMessage>()
        request.systemPrompt?.takeIf { it.isNotBlank() }?.let {
            messages.add(OpenAiMessage("system", it))
        }
        historyTurns.forEach { turn ->
            messages.add(OpenAiMessage(turn.role, turn.text))
        }
        messages.add(OpenAiMessage("user", request.prompt))
        return OpenAiChatRequest(
            model = request.modelId,
            messages = messages,
            temperature = 0.7f,
            max_tokens = 2048
        )
    }

    private fun mapError(e: HttpException): String {
        val serverMessage = runCatching {
            e.response()?.errorBody()?.string()?.let { raw ->
                gson.fromJson(raw, OpenAiErrorBody::class.java)?.error?.message
            }
        }.getOrNull()
        return mapProviderError(e.code(), serverMessage, invalidKeyCodes = setOf(401))
    }

    override suspend fun generate(request: AiRequest): AiResponse {
        val creds = credentials()
            ?: throw AiException("No OpenAI-compatible key saved. Add your key in AI Model Settings.")
        val response = try {
            api.chatCompletions(
                authorization = "Bearer ${creds.apiKey}",
                url = completionsUrl(creds.baseUrl),
                request = buildRequest(request)
            )
        } catch (e: HttpException) {
            throw AiException(mapError(e))
        } catch (e: IOException) {
            throw AiException("Network error — check your connection and try again.")
        }
        val text = response.choices?.firstOrNull()?.message?.content.orEmpty()
        val usage = response.usage
        if (usage != null) {
            usageTracker.record(usage.prompt_tokens ?: 0, usage.completion_tokens ?: 0)
        }
        return AiResponse(
            text = text,
            modelId = request.modelId,
            tokensUsed = usage?.total_tokens,
            promptTokens = usage?.prompt_tokens,
            completionTokens = usage?.completion_tokens
        )
    }

    override fun generateStream(request: AiRequest): Flow<String> = callbackFlow {
        val creds = credentials()
        if (creds == null) {
            close(AiException("No OpenAI-compatible key saved. Add your key in AI Model Settings."))
            return@callbackFlow
        }
        val streamRequest = buildRequest(request).copy(stream = true)
        val call = api.chatCompletionsStream(
            authorization = "Bearer ${creds.apiKey}",
            url = completionsUrl(creds.baseUrl),
            request = streamRequest
        )
        val response = try {
            withContext(Dispatchers.IO) { call.execute() }
        } catch (e: IOException) {
            close(AiException("Network error — check your connection and try again."))
            return@callbackFlow
        }
        if (!response.isSuccessful) {
            val serverMessage = runCatching {
                response.errorBody()?.string()?.let { raw ->
                    gson.fromJson(raw, OpenAiErrorBody::class.java)?.error?.message
                }
            }.getOrNull()
            close(AiException(mapProviderError(response.code(), serverMessage, invalidKeyCodes = setOf(401))))
            return@callbackFlow
        }
        val responseBody = response.body()
        if (responseBody == null) {
            close(AiException("Empty response from the provider. Try again."))
            return@callbackFlow
        }
        val reader = responseBody.byteStream().bufferedReader()
        launch(Dispatchers.IO) {
            try {
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val data = line!!.trim()
                    if (!data.startsWith("data:")) continue
                    val json = data.removePrefix("data:").trim()
                    if (json.isEmpty() || json == "[DONE]") continue
                    val chunk = runCatching { gson.fromJson(json, OpenAiChatResponse::class.java) }.getOrNull()
                        ?: continue
                    val text = chunk.choices?.firstOrNull()?.delta?.content
                    if (!text.isNullOrEmpty()) trySend(text)
                    val usage = chunk.usage
                    if (usage != null) {
                        usageTracker.record(usage.prompt_tokens ?: 0, usage.completion_tokens ?: 0)
                    }
                }
                close()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                close(e)
            } finally {
                runCatching { reader.close() }
            }
        }
        // Cancelling the flow cancels the HTTP call, which unblocks the reader.
        awaitClose {
            call.cancel()
            runCatching { reader.close() }
        }
    }

    override suspend fun testConnection(): AiConnectionResult {
        val creds = credentials()
            ?: return AiConnectionResult.NotConfigured(
                "No OpenAI-compatible key saved yet. Add your key and base URL in AI Model Settings."
            )
        return try {
            val list = api.listModels(
                authorization = "Bearer ${creds.apiKey}",
                url = modelsUrl(creds.baseUrl)
            )
            val count = list.data?.size ?: 0
            if (count > 0) {
                AiConnectionResult.Success("Connected — this endpoint lists $count models.")
            } else {
                AiConnectionResult.Success("Connected — the key works, but no models were listed.")
            }
        } catch (e: HttpException) {
            if (e.code() == 404) {
                AiConnectionResult.Failure(
                    "This server does not support /models — check the base URL in AI Model Settings."
                )
            } else {
                AiConnectionResult.Failure(mapError(e))
            }
        } catch (e: IOException) {
            AiConnectionResult.Failure("Network error — check your connection and try again.")
        }
    }
}
