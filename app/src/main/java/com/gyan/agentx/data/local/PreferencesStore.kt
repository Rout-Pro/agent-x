package com.gyan.agentx.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gyan.agentx.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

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
            } ?: emptyList()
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
