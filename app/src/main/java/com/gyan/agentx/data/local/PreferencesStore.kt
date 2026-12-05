package com.gyan.agentx.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gyan.agentx.domain.model.AppSettings
import com.gyan.agentx.domain.model.UsageTotals
import com.gyan.agentx.domain.model.applyUsage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import java.time.LocalDate

private val Context.agentXDataStore: DataStore<Preferences> by preferencesDataStore(name = "agentx_prefs")

/**
 * All Phase 1 settings, kept in DataStore Preferences.
 * One [settings] flow is built with a single map over the raw preferences,
 * so no multi-flow combine is needed anywhere in the app.
 */
class PreferencesStore(private val context: Context) {

    private val dataStore = context.agentXDataStore

    companion object {
        private val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        private val KEY_GUEST_MODE = booleanPreferencesKey("guest_mode")
        private val KEY_USER_NAME = stringPreferencesKey("user_name")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode") // black | dark
        private val KEY_NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        private val KEY_SELECTED_MODEL = stringPreferencesKey("selected_model_id")
        private val KEY_KNOWLEDGE_DOCS = stringPreferencesKey("knowledge_docs_json")
        // Phase 3: user-entered provider credentials (never hardcoded, never logged).
        private val KEY_GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        private val KEY_OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        private val KEY_OPENAI_BASE_URL = stringPreferencesKey("openai_base_url")
        // Phase 3: real per-day usage (from provider usageMetadata).
        private val KEY_USAGE_DATE = stringPreferencesKey("usage_date")
        private val KEY_USAGE_REQUESTS = intPreferencesKey("usage_requests")
        private val KEY_USAGE_PROMPT_TOKENS = intPreferencesKey("usage_prompt_tokens")
        private val KEY_USAGE_COMPLETION_TOKENS = intPreferencesKey("usage_completion_tokens")
        // Phase 4: last agent opened in the Chat Playground.
        private val KEY_LAST_AGENT_ID = stringPreferencesKey("last_agent_id")
        // Phase 7: Local AI master switch.
        private val KEY_LOCAL_AI_ENABLED = booleanPreferencesKey("local_ai_enabled")
        // Phase 8: Supabase project + session (user-entered, never hardcoded,
        // never logged). The anon key is a public client key; the access token
        // is the user's own JWT from GoTrue sign-in.
        private val KEY_SUPABASE_URL = stringPreferencesKey("supabase_url")
        private val KEY_SUPABASE_ANON_KEY = stringPreferencesKey("supabase_anon_key")
        private val KEY_SUPABASE_ACCESS_TOKEN = stringPreferencesKey("supabase_access_token")
        private val KEY_SUPABASE_REFRESH_TOKEN = stringPreferencesKey("supabase_refresh_token")
        private val KEY_SUPABASE_USER_ID = stringPreferencesKey("supabase_user_id")
        private val KEY_SUPABASE_EMAIL = stringPreferencesKey("supabase_email")
        private val KEY_SUPABASE_LAST_SYNC = stringPreferencesKey("supabase_last_sync")
    }

    private fun integrationKey(id: String) = booleanPreferencesKey("integration_$id")

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            onboardingDone = prefs[KEY_ONBOARDING_DONE] ?: false,
            guestMode = prefs[KEY_GUEST_MODE] ?: false,
            userName = prefs[KEY_USER_NAME] ?: "",
            themeMode = prefs[KEY_THEME_MODE] ?: "black",
            notificationsEnabled = prefs[KEY_NOTIFICATIONS] ?: true,
            selectedModelId = prefs[KEY_SELECTED_MODEL] ?: "gemini-2.0-flash",
            integrationToggles = mapOf(
                "supabase" to (prefs[integrationKey("supabase")] ?: false),
                "google_drive" to (prefs[integrationKey("google_drive")] ?: false),
                "slack" to (prefs[integrationKey("slack")] ?: false),
                "github" to (prefs[integrationKey("github")] ?: false),
                "notion" to (prefs[integrationKey("notion")] ?: false),
                "zapier" to (prefs[integrationKey("zapier")] ?: false)
            ),
            knowledgeDocs = prefs[KEY_KNOWLEDGE_DOCS]?.let { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    List(arr.length()) { i -> arr.getString(i) }
                }.getOrDefault(emptyList())
            } ?: emptyList(),
            geminiApiKey = prefs[KEY_GEMINI_API_KEY] ?: "",
            openAiApiKey = prefs[KEY_OPENAI_API_KEY] ?: "",
            openAiBaseUrl = prefs[KEY_OPENAI_BASE_URL] ?: "https://api.openai.com/v1",
            usageDate = prefs[KEY_USAGE_DATE] ?: "",
            usageRequestsToday = prefs[KEY_USAGE_REQUESTS] ?: 0,
            usagePromptTokensToday = prefs[KEY_USAGE_PROMPT_TOKENS] ?: 0,
            usageCompletionTokensToday = prefs[KEY_USAGE_COMPLETION_TOKENS] ?: 0,
            lastAgentId = prefs[KEY_LAST_AGENT_ID] ?: "",
            localAiEnabled = prefs[KEY_LOCAL_AI_ENABLED] ?: true,
            supabaseUrl = prefs[KEY_SUPABASE_URL] ?: "",
            supabaseAnonKey = prefs[KEY_SUPABASE_ANON_KEY] ?: "",
            supabaseAccessToken = prefs[KEY_SUPABASE_ACCESS_TOKEN] ?: "",
            supabaseRefreshToken = prefs[KEY_SUPABASE_REFRESH_TOKEN] ?: "",
            supabaseUserId = prefs[KEY_SUPABASE_USER_ID] ?: "",
            supabaseEmail = prefs[KEY_SUPABASE_EMAIL] ?: "",
            supabaseLastSyncMillis = prefs[KEY_SUPABASE_LAST_SYNC]?.toLongOrNull() ?: 0L
        )
    }

    suspend fun setOnboardingDone(done: Boolean) {
        dataStore.edit { it[KEY_ONBOARDING_DONE] = done }
    }

    suspend fun setGuestMode(enabled: Boolean) {
        dataStore.edit { it[KEY_GUEST_MODE] = enabled }
    }

    suspend fun setUserName(name: String) {
        dataStore.edit { it[KEY_USER_NAME] = name.trim() }
    }

    suspend fun setThemeMode(mode: String) {
        dataStore.edit { it[KEY_THEME_MODE] = mode }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_NOTIFICATIONS] = enabled }
    }

    suspend fun setSelectedModelId(modelId: String) {
        dataStore.edit { it[KEY_SELECTED_MODEL] = modelId }
    }

    /** Stores the user's own Gemini key (Phase 3). The key is never logged. */
    suspend fun setGeminiApiKey(apiKey: String) {
        dataStore.edit { it[KEY_GEMINI_API_KEY] = apiKey.trim() }
    }

    /** Stores the user's own OpenAI-compatible key (Phase 3). Never logged. */
    suspend fun setOpenAiApiKey(apiKey: String) {
        dataStore.edit { it[KEY_OPENAI_API_KEY] = apiKey.trim() }
    }

    suspend fun setOpenAiBaseUrl(baseUrl: String) {
        dataStore.edit { it[KEY_OPENAI_BASE_URL] = baseUrl.trim().trimEnd('/') }
    }

    /**
     * Adds one real provider call to today's usage totals. Counters reset
     * automatically when the day changes (see [applyUsage]). Only real
     * numbers are stored.
     */
    suspend fun recordUsage(promptTokens: Int, completionTokens: Int) {
        val today = LocalDate.now().toString()
        dataStore.edit { prefs ->
            val current = UsageTotals(
                date = prefs[KEY_USAGE_DATE] ?: "",
                requests = prefs[KEY_USAGE_REQUESTS] ?: 0,
                promptTokens = prefs[KEY_USAGE_PROMPT_TOKENS] ?: 0,
                completionTokens = prefs[KEY_USAGE_COMPLETION_TOKENS] ?: 0
            )
            val next = applyUsage(current, today, promptTokens, completionTokens)
            prefs[KEY_USAGE_DATE] = next.date
            prefs[KEY_USAGE_REQUESTS] = next.requests
            prefs[KEY_USAGE_PROMPT_TOKENS] = next.promptTokens
            prefs[KEY_USAGE_COMPLETION_TOKENS] = next.completionTokens
        }
    }

    suspend fun setLastAgentId(agentId: String) {
        dataStore.edit { it[KEY_LAST_AGENT_ID] = agentId }
    }

    /** Local AI master switch (Phase 7). */
    suspend fun setLocalAiEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_LOCAL_AI_ENABLED] = enabled }
    }

    /** Stores the user's own Supabase project (Phase 8). Never logged. */
    suspend fun setSupabaseProject(url: String, anonKey: String) {
        dataStore.edit {
            it[KEY_SUPABASE_URL] = url.trim().trimEnd('/')
            it[KEY_SUPABASE_ANON_KEY] = anonKey.trim()
        }
    }

    /** Removes the saved Supabase project and any session with it. */
    suspend fun removeSupabaseProject() {
        dataStore.edit {
            it.remove(KEY_SUPABASE_URL)
            it.remove(KEY_SUPABASE_ANON_KEY)
            it.remove(KEY_SUPABASE_ACCESS_TOKEN)
            it.remove(KEY_SUPABASE_REFRESH_TOKEN)
            it.remove(KEY_SUPABASE_USER_ID)
            it.remove(KEY_SUPABASE_EMAIL)
            it.remove(KEY_SUPABASE_LAST_SYNC)
        }
    }

    /** Stores a GoTrue session (Phase 8). The token is never logged. */
    suspend fun setSupabaseSession(
        accessToken: String,
        refreshToken: String,
        userId: String,
        email: String
    ) {
        dataStore.edit {
            it[KEY_SUPABASE_ACCESS_TOKEN] = accessToken
            it[KEY_SUPABASE_REFRESH_TOKEN] = refreshToken
            it[KEY_SUPABASE_USER_ID] = userId
            it[KEY_SUPABASE_EMAIL] = email
        }
    }

    /** Clears the GoTrue session only (the project stays saved). */
    suspend fun clearSupabaseSession() {
        dataStore.edit {
            it.remove(KEY_SUPABASE_ACCESS_TOKEN)
            it.remove(KEY_SUPABASE_REFRESH_TOKEN)
            it.remove(KEY_SUPABASE_USER_ID)
            it.remove(KEY_SUPABASE_EMAIL)
        }
    }

    /** Epoch millis of the last successful agent sync (Phase 8). */
    suspend fun setSupabaseLastSync(millis: Long) {
        dataStore.edit { it[KEY_SUPABASE_LAST_SYNC] = millis.toString() }
    }

    suspend fun setIntegrationEnabled(id: String, enabled: Boolean) {
        dataStore.edit { it[integrationKey(id)] = enabled }
    }

    suspend fun addKnowledgeDoc(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_KNOWLEDGE_DOCS]?.let { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    List(arr.length()) { i -> arr.getString(i) }
                }.getOrDefault(emptyList())
            } ?: emptyList()
            if (clean !in current) {
                val arr = JSONArray()
                (current + clean).forEach { arr.put(it) }
                prefs[KEY_KNOWLEDGE_DOCS] = arr.toString()
            }
        }
    }

    suspend fun removeKnowledgeDoc(name: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_KNOWLEDGE_DOCS]?.let { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    List(arr.length()) { i -> arr.getString(i) }
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val arr = JSONArray()
            current.filter { it != name }.forEach { arr.put(it) }
            prefs[KEY_KNOWLEDGE_DOCS] = arr.toString()
        }
    }

    /** Clears every stored preference (used by Settings -> Clear data). */
    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }
}
