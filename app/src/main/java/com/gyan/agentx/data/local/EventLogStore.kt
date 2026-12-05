package com.gyan.agentx.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gyan.agentx.domain.model.LogEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.agentXLogDataStore: DataStore<Preferences> by preferencesDataStore(name = "agentx_logs")

private const val MAX_EVENTS = 200

/**
 * Persists the activity log in DataStore as a JSON array.
 * Newest event first; capped at [MAX_EVENTS] entries.
 */
class EventLogStore(private val context: Context) {

    private val dataStore = context.agentXLogDataStore

    companion object {
        private val KEY_EVENTS = stringPreferencesKey("events_json")
    }

    val events: Flow<List<LogEvent>> = dataStore.data.map { prefs ->
        prefs[KEY_EVENTS]?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                List(arr.length()) { i ->
                    val obj = arr.getJSONObject(i)
                    LogEvent(
                        id = obj.optString("id"),
                        timestamp = obj.optLong("timestamp"),
                        action = obj.optString("action"),
                        detail = obj.optString("detail")
                    )
                }
            }.getOrDefault(emptyList())
        } ?: emptyList()
    }

    suspend fun append(event: LogEvent) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_EVENTS]?.let { raw ->
                runCatching {
                    val arr = JSONArray(raw)
                    List(arr.length()) { i ->
                        val obj = arr.getJSONObject(i)
                        LogEvent(
                            id = obj.optString("id"),
                            timestamp = obj.optLong("timestamp"),
                            action = obj.optString("action"),
                            detail = obj.optString("detail")
                        )
                    }
                }.getOrDefault(emptyList())
            } ?: emptyList()
            val updated = (listOf(event) + current).take(MAX_EVENTS)
            val arr = JSONArray()
            updated.forEach { item ->
                arr.put(
                    JSONObject()
                        .put("id", item.id)
                        .put("timestamp", item.timestamp)
                        .put("action", item.action)
                        .put("detail", item.detail)
                )
            }
            prefs[KEY_EVENTS] = arr.toString()
        }
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }
}
