package com.gyan.agentx.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gyan.agentx.domain.model.LocalDownloadRecord
import com.gyan.agentx.domain.model.LocalDownloadStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

private val Context.agentXLocalModelsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "agentx_local_models"
)

/**
 * Persists local-model download records in DataStore (Phase 7), so download
 * progress survives app restarts. The model files themselves live on disk;
 * only their records live here. The Local AI master switch lives in the
 * main [com.gyan.agentx.data.local.PreferencesStore] (AppSettings) — there
 * is exactly one source of truth for it. No model content or prompt is
 * ever stored here.
 */
@Singleton
class LocalModelStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val dataStore = context.agentXLocalModelsDataStore

    companion object {
        private val KEY_DOWNLOAD_RECORDS = stringPreferencesKey("local_download_records_json")
    }

    val records: Flow<Map<String, LocalDownloadRecord>> = dataStore.data.map { prefs ->
        val raw = prefs[KEY_DOWNLOAD_RECORDS] ?: return@map emptyMap()
        runCatching {
            val arr = JSONArray(raw)
            val out = mutableMapOf<String, LocalDownloadRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val modelId = obj.optString("modelId")
                val statusName = obj.optString("status")
                val status = runCatching {
                    LocalDownloadStatus.valueOf(statusName)
                }.getOrDefault(LocalDownloadStatus.NOT_DOWNLOADED)
                if (modelId.isNotEmpty()) {
                    out[modelId] = LocalDownloadRecord(
                        modelId = modelId,
                        status = status,
                        bytesDownloaded = obj.optLong("bytesDownloaded", 0L)
                    )
                }
            }
            out
        }.getOrDefault(emptyMap())
    }

    suspend fun saveRecord(record: LocalDownloadRecord) {
        dataStore.edit { prefs ->
            val current = readRecords(prefs[KEY_DOWNLOAD_RECORDS])
            val updated = current.toMutableMap()
            updated[record.modelId] = record
            prefs[KEY_DOWNLOAD_RECORDS] = writeRecords(updated)
        }
    }

    suspend fun removeRecord(modelId: String) {
        dataStore.edit { prefs ->
            val current = readRecords(prefs[KEY_DOWNLOAD_RECORDS])
            val updated = current.toMutableMap()
            updated.remove(modelId)
            prefs[KEY_DOWNLOAD_RECORDS] = writeRecords(updated)
        }
    }

    private fun readRecords(raw: String?): Map<String, LocalDownloadRecord> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val out = mutableMapOf<String, LocalDownloadRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val modelId = obj.optString("modelId")
                val status = runCatching {
                    LocalDownloadStatus.valueOf(obj.optString("status"))
                }.getOrDefault(LocalDownloadStatus.NOT_DOWNLOADED)
                if (modelId.isNotEmpty()) {
                    out[modelId] = LocalDownloadRecord(
                        modelId = modelId,
                        status = status,
                        bytesDownloaded = obj.optLong("bytesDownloaded", 0L)
                    )
                }
            }
            out
        }.getOrDefault(emptyMap())
    }

    private fun writeRecords(records: Map<String, LocalDownloadRecord>): String {
        val arr = JSONArray()
        records.values.forEach { record ->
            arr.put(
                JSONObject().apply {
                    put("modelId", record.modelId)
                    put("status", record.status.name)
                    put("bytesDownloaded", record.bytesDownloaded)
                }
            )
        }
        return arr.toString()
    }
}
