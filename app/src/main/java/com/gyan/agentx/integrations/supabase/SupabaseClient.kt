package com.gyan.agentx.integrations.supabase

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.AppSettings
import com.gyan.agentx.domain.repository.AgentRepository
import com.gyan.agentx.integrations.supabase.SupabaseSync.toAgent
import com.gyan.agentx.integrations.supabase.SupabaseSync.toRow
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Honest error from a Supabase call — shown to the user as-is. */
class SupabaseException(message: String) : Exception(message)

/** Outcome of a sign-up / sign-in attempt. */
sealed class SupabaseAuthResult {
    data class Success(val email: String) : SupabaseAuthResult()
    /** The project has email confirmation on: the user must confirm, then sign in. */
    data object NeedsEmailConfirmation : SupabaseAuthResult()
    data class Failure(val message: String) : SupabaseAuthResult()
}

/** Outcome of a connection test. */
sealed class SupabaseTestResult {
    data class Success(val message: String) : SupabaseTestResult()
    data class Failure(val message: String) : SupabaseTestResult()
}

/**
 * Supabase client (Phase 8): GoTrue auth + PostgREST agent sync.
 *
 * Credentials come ONLY from the user's entry in Integrations (stored in
 * DataStore) and are read at call time. Tokens and keys are NEVER logged
 * and never leave the device except in the Authorization/apikey headers of
 * the user's own Supabase project. Local-first is preserved: without a
 * project the app works fully offline; sync is additive and never deletes.
 */
@Singleton
class SupabaseClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val settingsRepository: SettingsRepository,
    private val agentRepository: AgentRepository
) {

    private val gson = Gson()

    private var cachedBaseUrl: String? = null
    private var cachedApi: SupabaseApi? = null

    /** Project URL the user saved, normalized (no trailing slash), or null. */
    fun normalizeUrl(raw: String): String? {
        val clean = raw.trim().trimEnd('/')
        if (clean.isBlank()) return null
        if (!clean.startsWith("https://")) return null
        return clean
    }

    fun isConfigured(settings: AppSettings): Boolean =
        normalizeUrl(settings.supabaseUrl) != null && settings.supabaseAnonKey.isNotBlank()

    fun isSignedIn(settings: AppSettings): Boolean =
        settings.supabaseAccessToken.isNotBlank() && settings.supabaseEmail.isNotBlank()

    private fun apiFor(baseUrl: String): SupabaseApi {
        if (cachedApi == null || cachedBaseUrl != baseUrl) {
            cachedApi = Retrofit.Builder()
                .baseUrl("$baseUrl/")
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(SupabaseApi::class.java)
            cachedBaseUrl = baseUrl
        }
        return cachedApi!!
    }

    /** The server's own error text, if it sent one — never key material. */
    private fun serverMessage(raw: String?): String? = runCatching {
        val obj = JsonParser.parseString(raw ?: return@runCatching null).asJsonObject
        obj.get("msg")?.asString ?: obj.get("message")?.asString
    }.getOrNull()

    private suspend fun settings(): AppSettings = settingsRepository.settings.first()

    private suspend fun storeSession(response: SupabaseAuthResponse) {
        val token = response.accessToken ?: return
        settingsRepository.setSupabaseSession(
            accessToken = token,
            refreshToken = response.refreshToken ?: "",
            userId = response.user?.id ?: "",
            email = response.user?.email ?: ""
        )
        settingsRepository.setGuestMode(false)
    }

    /** Real sign-up against the user's Supabase project (GoTrue). */
    suspend fun signUp(email: String, password: String): SupabaseAuthResult {
        val config = settings()
        val baseUrl = normalizeUrl(config.supabaseUrl)
            ?: return SupabaseAuthResult.Failure("Add your Supabase project in Integrations first.")
        val anonKey = config.supabaseAnonKey
        if (anonKey.isBlank()) {
            return SupabaseAuthResult.Failure("Add your Supabase project in Integrations first.")
        }
        return try {
            val response = apiFor(baseUrl).signUp(anonKey, SupabaseAuthRequest(email, password))
            if (!response.isSuccessful) {
                val detail = serverMessage(response.errorBody()?.string())
                val message = when (response.code()) {
                    400 -> detail?.takeIf { "already registered" in it.lowercase() }
                        ?.let { "An account with this email already exists. Try signing in instead." }
                        ?: "Sign-up was rejected. Check the email and password and try again."
                    422 -> "This email or password is not accepted by your Supabase project."
                    429 -> "Too many sign-up attempts. Wait a little and try again."
                    else -> detail ?: "Sign-up failed (HTTP ${response.code()}). Try again."
                }
                return SupabaseAuthResult.Failure(message)
            }
            val body = response.body()
            if (body?.accessToken.isNullOrBlank()) {
                SupabaseAuthResult.NeedsEmailConfirmation
            } else {
                storeSession(body!!)
                SupabaseAuthResult.Success(body.user?.email ?: email)
            }
        } catch (e: IOException) {
            SupabaseAuthResult.Failure("Network error — check your connection and try again.")
        } catch (e: Exception) {
            SupabaseAuthResult.Failure("Sign-up failed. Try again.")
        }
    }

    /** Real sign-in against the user's Supabase project (GoTrue). */
    suspend fun signIn(email: String, password: String): SupabaseAuthResult {
        val config = settings()
        val baseUrl = normalizeUrl(config.supabaseUrl)
            ?: return SupabaseAuthResult.Failure("Add your Supabase project in Integrations first.")
        val anonKey = config.supabaseAnonKey
        if (anonKey.isBlank()) {
            return SupabaseAuthResult.Failure("Add your Supabase project in Integrations first.")
        }
        return try {
            val response = apiFor(baseUrl).signIn(anonKey, SupabaseAuthRequest(email, password))
            if (!response.isSuccessful) {
                val detail = serverMessage(response.errorBody()?.string())
                val message = when (response.code()) {
                    400, 401 -> "Wrong email or password, or the account does not exist."
                    422 -> "This email or password is not accepted by your Supabase project."
                    429 -> "Too many sign-in attempts. Wait a little and try again."
                    else -> detail ?: "Sign-in failed (HTTP ${response.code()}). Try again."
                }
                return SupabaseAuthResult.Failure(message)
            }
            val body = response.body()
            if (body?.accessToken.isNullOrBlank()) {
                SupabaseAuthResult.Failure("Sign-in returned no session. Try again.")
            } else {
                storeSession(body!!)
                SupabaseAuthResult.Success(body.user?.email ?: email)
            }
        } catch (e: IOException) {
            SupabaseAuthResult.Failure("Network error — check your connection and try again.")
        } catch (e: Exception) {
            SupabaseAuthResult.Failure("Sign-in failed. Try again.")
        }
    }

    /** Best-effort server sign-out, then the local session is always cleared. */
    suspend fun signOut() {
        val config = runCatching { settings() }.getOrNull()
        if (config != null) {
            val baseUrl = normalizeUrl(config.supabaseUrl)
            val token = config.supabaseAccessToken
            if (baseUrl != null && token.isNotBlank()) {
                runCatching {
                    apiFor(baseUrl).signOut(config.supabaseAnonKey, "Bearer $token")
                }
            }
        }
        settingsRepository.clearSupabaseSession()
        settingsRepository.setGuestMode(true)
    }

    /** Tries the stored refresh token once; true when a new session was stored. */
    private suspend fun tryRefresh(): Boolean {
        val config = settings()
        val baseUrl = normalizeUrl(config.supabaseUrl) ?: return false
        val refreshToken = config.supabaseRefreshToken
        if (refreshToken.isBlank()) return false
        return try {
            val response = apiFor(baseUrl).refreshSession(
                config.supabaseAnonKey,
                SupabaseRefreshRequest(refreshToken)
            )
            val body = response.body()
            if (response.isSuccessful && !body?.accessToken.isNullOrBlank()) {
                storeSession(body!!)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }

    /** Checks the saved project is reachable and the anon key is accepted. */
    suspend fun testConnection(): SupabaseTestResult {
        val config = settings()
        val baseUrl = normalizeUrl(config.supabaseUrl)
            ?: return SupabaseTestResult.Failure(
                "Add your Supabase project URL in Integrations first (https://…supabase.co)."
            )
        val anonKey = config.supabaseAnonKey
        if (anonKey.isBlank()) {
            return SupabaseTestResult.Failure("Add your Supabase anon key in Integrations first.")
        }
        return try {
            val response = apiFor(baseUrl).postgrestRoot(anonKey, "rest/v1/")
            when {
                response.isSuccessful -> SupabaseTestResult.Success(
                    "Connected to your Supabase project."
                )
                response.code() == 401 -> SupabaseTestResult.Failure(
                    "The anon key was rejected — check the key in Integrations."
                )
                else -> SupabaseTestResult.Failure(
                    "Supabase replied with HTTP ${response.code()}. Check the project URL."
                )
            }
        } catch (e: IOException) {
            SupabaseTestResult.Failure("Network error — check your connection and the project URL.")
        } catch (e: Exception) {
            SupabaseTestResult.Failure("Connection test failed. Check the project URL.")
        }
    }

    private suspend fun fetchRemote(
        api: SupabaseApi,
        anonKey: String,
        token: String,
        refreshedOnce: Boolean = false
    ): List<SupabaseAgentRow> {
        val response = try {
            api.listAgents(anonKey, "Bearer $token")
        } catch (e: IOException) {
            throw SupabaseException("Network error — check your connection and try again.")
        }
        if (!response.isSuccessful) {
            val detail = serverMessage(response.errorBody()?.string())
            when (response.code()) {
                401 -> {
                    // Session may have expired: one refresh attempt, then retry once.
                    if (!refreshedOnce && tryRefresh()) {
                        val retry = settings()
                        return fetchRemote(api, anonKey, retry.supabaseAccessToken, true)
                    }
                    throw SupabaseException(
                        "Your Supabase session expired. Sign in again from Authentication."
                    )
                }
                404 -> throw SupabaseException(
                    "The agents table was not found. Run the setup SQL in your " +
                        "Supabase SQL Editor first (see Integrations)."
                )
                else -> throw SupabaseException(
                    detail ?: "Sync failed (HTTP ${response.code()}). Try again."
                )
            }
        }
        return response.body() ?: emptyList()
    }

    /**
     * Syncs agents with the user's Supabase `agents` table. Uploads local-only
     * and locally-newer agents, downloads remote-only and remotely-newer ones.
     * Never deletes anything, on either side. Throws [SupabaseException]
     * with an honest message when it cannot run.
     */
    suspend fun syncAgents(): SupabaseSync.SyncResult {
        val config = settings()
        val baseUrl = normalizeUrl(config.supabaseUrl)
            ?: throw SupabaseException("Add your Supabase project in Integrations first.")
        val anonKey = config.supabaseAnonKey
        if (anonKey.isBlank()) {
            throw SupabaseException("Add your Supabase project in Integrations first.")
        }
        var token = config.supabaseAccessToken
        if (token.isBlank()) {
            throw SupabaseException(
                "Sign in first — open Authentication and sign in with your Supabase account."
            )
        }
        val userId = config.supabaseUserId
        if (userId.isBlank()) {
            throw SupabaseException(
                "Your Supabase session has no user id. Sign out and sign in again."
            )
        }
        val api = apiFor(baseUrl)
        val local = agentRepository.agents.first()
        val remoteRows = fetchRemote(api, anonKey, token)
        // A refreshed token may have been stored by fetchRemote's retry.
        token = settings().supabaseAccessToken.ifBlank { token }
        val remote = remoteRows.map { it.toAgent() }
        val plan = SupabaseSync.planSync(local, remote)
        val remoteIds = remote.map { it.id }.toSet()
        val localIds = local.map { it.id }.toSet()

        var uploadedNew = 0
        var updatedRemote = 0
        for (agent in plan.toUpload) {
            val row = agent.toRow(userId)
            val response = try {
                if (agent.id in remoteIds) {
                    api.updateAgent(anonKey, "Bearer $token", idEq = "eq.${agent.id}", row = row)
                } else {
                    api.insertAgent(anonKey, "Bearer $token", row = row)
                }
            } catch (e: IOException) {
                throw SupabaseException("Network error during sync — check your connection.")
            } catch (e: HttpException) {
                throw SupabaseException(
                    "Sync upload failed (HTTP ${e.code()}). Try again."
                )
            }
            if (!response.isSuccessful) {
                val detail = serverMessage(response.errorBody()?.string())
                if (response.code() == 404) {
                    throw SupabaseException(
                        "The agents table was not found. Run the setup SQL in your " +
                            "Supabase SQL Editor first (see Integrations)."
                    )
                }
                throw SupabaseException(
                    detail ?: "Sync upload failed (HTTP ${response.code()}). Try again."
                )
            }
            if (agent.id in remoteIds) updatedRemote++ else uploadedNew++
        }

        var downloaded = 0
        var updatedLocal = 0
        for (agent in plan.toApplyLocally) {
            if (agent.id in localIds) {
                agentRepository.update(agent)
                updatedLocal++
            } else {
                agentRepository.create(agent)
                downloaded++
            }
        }

        val now = System.currentTimeMillis()
        settingsRepository.setSupabaseLastSync(now)
        return SupabaseSync.SyncResult(
            uploaded = uploadedNew,
            downloaded = downloaded,
            updatedLocal = updatedLocal,
            updatedRemote = updatedRemote,
            syncedAtMillis = now
        )
    }
}
