package com.gyan.agentx.ai

import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import retrofit2.http.Url

// ---------------------------------------------------------------------------
// Gemini (Google AI) — REST v1beta
// Docs: https://ai.google.dev/api/generate-content
// Auth: `x-goog-api-key` header. Base:
// https://generativelanguage.googleapis.com/v1beta
// ---------------------------------------------------------------------------

data class GeminiPart(val text: String)

data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>
)

data class GeminiGenerationConfig(
    val temperature: Float? = null,
    val maxOutputTokens: Int? = null
)

data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val generationConfig: GeminiGenerationConfig? = null
)

data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null
)

data class GeminiUsage(
    val promptTokenCount: Int? = null,
    val candidatesTokenCount: Int? = null,
    val totalTokenCount: Int? = null
)

data class GeminiResponse(
    val candidates: List<GeminiCandidate>? = null,
    val usageMetadata: GeminiUsage? = null
)

data class GeminiModelInfo(
    val name: String? = null,
    val displayName: String? = null,
    val supportedGenerationMethods: List<String>? = null
)

data class GeminiModelList(val models: List<GeminiModelInfo>? = null)

data class GeminiErrorDetail(
    val code: Int? = null,
    val message: String? = null,
    val status: String? = null
)

data class GeminiErrorBody(val error: GeminiErrorDetail? = null)

interface GeminiApi {

    @POST("models/{model}:generateContent")
    suspend fun generateContent(
        @Header("x-goog-api-key") apiKey: String,
        @Path("model") model: String,
        @Body request: GeminiRequest
    ): GeminiResponse

    /** Streaming call; returns the raw Call so the caller can cancel it. */
    @Streaming
    @POST("models/{model}:streamGenerateContent")
    fun streamGenerateContent(
        @Header("x-goog-api-key") apiKey: String,
        @Path("model") model: String,
        @Query("alt") alt: String = "sse",
        @Body request: GeminiRequest
    ): Call<ResponseBody>

    @GET("models")
    suspend fun listModels(
        @Header("x-goog-api-key") apiKey: String
    ): GeminiModelList
}

// ---------------------------------------------------------------------------
// OpenAI-compatible — /chat/completions (+ /models for the connection test)
// Any server speaking the OpenAI chat API works (OpenAI, Groq, Together,
// OpenRouter, a local Ollama/LM Studio server, ...). Base URL is user-entered.
// ---------------------------------------------------------------------------

data class OpenAiMessage(val role: String, val content: String)

data class OpenAiChatRequest(
    val model: String,
    val messages: List<OpenAiMessage>,
    val temperature: Float? = null,
    val max_tokens: Int? = null,
    val stream: Boolean = false
)

data class OpenAiChoice(
    val message: OpenAiMessage? = null,
    val delta: OpenAiMessage? = null,
    val finish_reason: String? = null
)

data class OpenAiUsage(
    val prompt_tokens: Int? = null,
    val completion_tokens: Int? = null,
    val total_tokens: Int? = null
)

data class OpenAiChatResponse(
    val choices: List<OpenAiChoice>? = null,
    val usage: OpenAiUsage? = null
)

data class OpenAiModelInfo(val id: String? = null)

data class OpenAiModelList(val data: List<OpenAiModelInfo>? = null)

data class OpenAiErrorDetail(
    val message: String? = null,
    val type: String? = null,
    val code: String? = null
)

data class OpenAiErrorBody(val error: OpenAiErrorDetail? = null)

interface OpenAiApi {

    @POST
    suspend fun chatCompletions(
        @Header("Authorization") authorization: String,
        @Url url: String,
        @Body request: OpenAiChatRequest
    ): OpenAiChatResponse

    /** Streaming call; returns the raw Call so the caller can cancel it. */
    @Streaming
    @POST
    fun chatCompletionsStream(
        @Header("Authorization") authorization: String,
        @Url url: String,
        @Body request: OpenAiChatRequest
    ): Call<ResponseBody>

    @GET
    suspend fun listModels(
        @Header("Authorization") authorization: String,
        @Url url: String
    ): OpenAiModelList
}
