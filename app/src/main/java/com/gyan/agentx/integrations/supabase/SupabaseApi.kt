package com.gyan.agentx.integrations.supabase

import com.google.gson.annotations.SerializedName
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Url

// ---------------------------------------------------------------------------
// Supabase — GoTrue auth + PostgREST, over Retrofit/OkHttp.
// Docs: https://supabase.com/docs/reference/api
// Auth: every call carries the user's own anon key (`apikey` header) and,
// once signed in, their own JWT (`Authorization: Bearer <token>`), so Row
// Level Security applies server-side. No credentials are ever hardcoded
// here — the project URL and anon key come only from the user's entry in
// Integrations, and tokens are never logged.
// ---------------------------------------------------------------------------

data class SupabaseAuthRequest(
    val email: String,
    val password: String
)

data class SupabaseUser(
    val id: String? = null,
    val email: String? = null
)

data class SupabaseAuthResponse(
    @SerializedName("access_token") val accessToken: String? = null,
    @SerializedName("refresh_token") val refreshToken: String? = null,
    @SerializedName("expires_in") val expiresIn: Int? = null,
    val user: SupabaseUser? = null
)

data class SupabaseRefreshRequest(
    @SerializedName("refresh_token") val refreshToken: String
)

/**
 * One row of the `agents` table. Columns match the setup SQL in
 * [SupabaseSetupSql]: id/owner_id/name/role/instructions/model_id/
 * tool_permissions (jsonb)/knowledge_access (jsonb)/created_at/updated_at
 * (epoch millis as bigint).
 */
data class SupabaseAgentRow(
    val id: String,
    @SerializedName("owner_id") val ownerId: String?,
    val name: String,
    val role: String,
    val instructions: String,
    @SerializedName("model_id") val modelId: String,
    @SerializedName("tool_permissions") val toolPermissions: List<String>?,
    @SerializedName("knowledge_access") val knowledgeAccess: List<String>?,
    @SerializedName("created_at") val createdAt: Long,
    @SerializedName("updated_at") val updatedAt: Long
)

interface SupabaseApi {

    // ---- GoTrue ----
    @POST("auth/v1/signup")
    suspend fun signUp(
        @Header("apikey") apiKey: String,
        @Body request: SupabaseAuthRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=password")
    suspend fun signIn(
        @Header("apikey") apiKey: String,
        @Body request: SupabaseAuthRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/token?grant_type=refresh_token")
    suspend fun refreshSession(
        @Header("apikey") apiKey: String,
        @Body request: SupabaseRefreshRequest
    ): Response<SupabaseAuthResponse>

    @POST("auth/v1/logout")
    suspend fun signOut(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String
    ): Response<ResponseBody>

    // ---- PostgREST ----
    @GET("rest/v1/agents?select=*")
    suspend fun listAgents(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String
    ): Response<List<SupabaseAgentRow>>

    @POST("rest/v1/agents")
    suspend fun insertAgent(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Body row: SupabaseAgentRow
    ): Response<List<SupabaseAgentRow>>

    @PATCH("rest/v1/agents")
    suspend fun updateAgent(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Header("Prefer") prefer: String = "return=representation",
        @Query("id") idEq: String,
        @Body row: SupabaseAgentRow
    ): Response<List<SupabaseAgentRow>>

    /** Root PostgREST document — a cheap way to check the project is reachable. */
    @GET
    suspend fun postgrestRoot(
        @Header("apikey") apiKey: String,
        @Url url: String
    ): Response<ResponseBody>

    @DELETE
    @Suppress("unused")
    suspend fun deleteAgent(
        @Header("apikey") apiKey: String,
        @Header("Authorization") authorization: String,
        @Url url: String
    ): Response<ResponseBody>
}
