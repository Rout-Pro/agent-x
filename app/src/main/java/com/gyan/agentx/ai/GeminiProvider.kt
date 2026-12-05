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
 * Gemini provider (Google AI, REST v1beta). The API key is NEVER hardcoded:
 * it comes only from the user's own entry in AI Model Settings and is read
 * from DataStore at call time. It is never logged.
 *
 * Gemini returns HTTP 400 (API_KEY_INVALID) for a bad key, so 400 is treated
 * as an invalid-key error here.
 */
@Singleton
class GeminiProvider @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val settingsRepository: SettingsRepository,
    private val usageTracker: UsageTracker
) : AiProvider {

    override val providerType: ProviderType = ProviderType.GEMINI
    override val displayName: String = "Gemini"

    private val gson = Gson()

    private val api: GeminiApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://generativelanguage.googleapis.com/v1beta/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(GeminiApi::class.java)
    }

    private suspend fun apiKey(): String? =
        settingsRepository.settings.first().geminiApiKey.takeIf { it.isNotBlank() }

    private fun buildRequest(request: AiRequest): GeminiRequest {
        val historyTurns = normalizeHistory(request.history, "user", "model")
        val contents = historyTurns.map { turn ->
            GeminiContent(role = turn.role, parts = listOf(GeminiPart(turn.text)))
        } + GeminiContent(role = "user", parts = listOf(GeminiPart(request.prompt)))
        return GeminiRequest(
            contents = contents,
            systemInstruction = request.systemPrompt
                ?.takeIf { it.isNotBlank() }
                ?.let { GeminiContent(parts = listOf(GeminiPart(it))) },
            generationConfig = GeminiGenerationConfig(temperature = 0.7f, maxOutputTokens = 2048)
        )
    }

    private fun mapError(e: HttpException): String {
        val serverMessage = runCatching {
            e.response()?.errorBody()?.string()?.let { raw ->
                gson.fromJson(raw, GeminiErrorBody::class.java)?.error?.message
            }
        }.getOrNull()
        return mapProviderError(e.code(), serverMessage, invalidKeyCodes = setOf(400, 401))
    }

    override suspend fun generate(request: AiRequest): AiResponse {
        val key = apiKey()
            ?: throw AiException("No Gemini API key saved. Add your free key in AI Model Settings.")
        val response = try {
            api.generateContent(key, request.modelId, buildRequest(request))
        } catch (e: HttpException) {
            throw AiException(mapError(e))
        } catch (e: IOException) {
            throw AiException("Network error — check your connection and try again.")
        }
        val text = response.candidates
            ?.firstOrNull()?.content?.parts?.firstOrNull()?.text.orEmpty()
        val usage = response.usageMetadata
        if (usage != null) {
            usageTracker.record(usage.promptTokenCount ?: 0, usage.candidatesTokenCount ?: 0)
        }
        return AiResponse(
            text = text,
            modelId = request.modelId,
            tokensUsed = usage?.totalTokenCount,
            promptTokens = usage?.promptTokenCount,
            completionTokens = usage?.candidatesTokenCount
        )
    }

    override fun generateStream(request: AiRequest): Flow<String> = callbackFlow {
        val key = apiKey()
        if (key == null) {
            close(AiException("No Gemini API key saved. Add your free key in AI Model Settings."))
            return@callbackFlow
        }
        val call = api.streamGenerateContent(key, request.modelId, request = buildRequest(request))
        val response = try {
            withContext(Dispatchers.IO) { call.execute() }
        } catch (e: IOException) {
            close(AiException("Network error — check your connection and try again."))
            return@callbackFlow
        }
        if (!response.isSuccessful) {
            val serverMessage = runCatching {
                response.errorBody()?.string()?.let { raw ->
                    gson.fromJson(raw, GeminiErrorBody::class.java)?.error?.message
                }
            }.getOrNull()
            close(
                AiException(
                    mapProviderError(response.code(), serverMessage, invalidKeyCodes = setOf(400, 401))
                )
            )
            return@callbackFlow
        }
        val responseBody = response.body()
        if (responseBody == null) {
            close(AiException("Empty response from Gemini. Try again."))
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
                    if (json.isEmpty()) continue
                    val chunk = runCatching { gson.fromJson(json, GeminiResponse::class.java) }.getOrNull()
                        ?: continue
                    val text = chunk.candidates
                        ?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    if (!text.isNullOrEmpty()) trySend(text)
                    val usage = chunk.usageMetadata
                    if (usage != null) {
                        usageTracker.record(usage.promptTokenCount ?: 0, usage.candidatesTokenCount ?: 0)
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
        val key = apiKey()
            ?: return AiConnectionResult.NotConfigured(
                "No Gemini API key saved yet. Add your free key in AI Model Settings."
            )
        return try {
            val list = api.listModels(key)
            val usable = list.models?.count { model ->
                model.supportedGenerationMethods?.contains("generateContent") == true
            } ?: 0
            if (usable > 0) {
                AiConnectionResult.Success("Connected — this key can use $usable Gemini models.")
            } else {
                AiConnectionResult.Success("Connected — the key works, but no chat models were listed.")
            }
        } catch (e: HttpException) {
            AiConnectionResult.Failure(mapError(e))
        } catch (e: IOException) {
            AiConnectionResult.Failure("Network error — check your connection and try again.")
        }
    }
}
