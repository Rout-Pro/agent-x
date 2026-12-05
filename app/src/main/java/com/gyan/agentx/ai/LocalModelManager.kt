package com.gyan.agentx.ai

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import com.gyan.agentx.data.local.LocalModelStore
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.LocalDeviceInfo
import com.gyan.agentx.domain.model.LocalDownloadRecord
import com.gyan.agentx.domain.model.LocalDownloadStatus
import com.gyan.agentx.domain.model.LocalModel
import com.gyan.agentx.domain.model.LocalModelState
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns everything local-AI: model downloads, device compatibility, storage
 * info and model load/unload state. Single source of truth, exposed as
 * StateFlows for the UI and the [LocalAIProvider].
 *
 * Downloads use OkHttp streaming with HTTP Range resume — DownloadManager
 * has no public pause API and cannot resume after remove(), so it cannot
 * provide the real pause/resume/cancel this screen promises. Downloads
 * never start without the user tapping Download; a partial file survives
 * app restarts and resumes from where it stopped. The Hugging Face CDN
 * supports Range requests.
 */
@Singleton
class LocalModelManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val store: LocalModelStore,
    private val settingsRepository: SettingsRepository,
    private val engine: LocalInferenceEngine
) {

    companion object {
        /** Extra free-space headroom required on top of the model file size. */
        const val DOWNLOAD_HEADROOM_BYTES = 100L * 1024L * 1024L

        /** Progress updates at most this often while downloading. */
        const val PROGRESS_UPDATE_MS = 250L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _states = MutableStateFlow(
        LocalModelCatalog.models.associate { model ->
            model.id to LocalModelState(
                modelId = model.id,
                totalBytes = model.sizeBytes
            )
        }
    )
    val states: StateFlow<Map<String, LocalModelState>> = _states

    private val _deviceInfo = MutableStateFlow<LocalDeviceInfo?>(null)
    val deviceInfo: StateFlow<LocalDeviceInfo?> = _deviceInfo

    val localAiEnabled: StateFlow<Boolean> = settingsRepository.settings
        .map { it.localAiEnabled }
        .stateIn(scope, SharingStarted.Eagerly, true)

    private val downloadJobs = ConcurrentHashMap<String, Job>()
    private val pauseRequested = ConcurrentHashMap.newKeySet<String>()

    init {
        scope.launch {
            reconcileFromDisk()
            refreshDeviceInfo()
        }
    }

    /** Rebuilds the in-memory state from the files actually on disk. */
    private suspend fun reconcileFromDisk() {
        val records = store.records.first()
        for (model in LocalModelCatalog.models) {
            val finalFile = modelFile(model)
            val partFile = partFile(model)
            val state = when {
                finalFile.exists() && finalFile.length() == model.sizeBytes ->
                    LocalModelState(
                        modelId = model.id,
                        downloadStatus = LocalDownloadStatus.DOWNLOADED,
                        bytesDownloaded = model.sizeBytes,
                        totalBytes = model.sizeBytes
                    )
                partFile.exists() && partFile.length() > 0 ->
                    LocalModelState(
                        modelId = model.id,
                        downloadStatus = LocalDownloadStatus.PAUSED,
                        bytesDownloaded = partFile.length(),
                        totalBytes = model.sizeBytes
                    )
                else -> {
                    val record = records[model.id]
                    if (record?.status == LocalDownloadStatus.FAILED) {
                        LocalModelState(
                            modelId = model.id,
                            downloadStatus = LocalDownloadStatus.FAILED,
                            totalBytes = model.sizeBytes,
                            errorMessage = "Last download failed. Try again."
                        )
                    } else {
                        LocalModelState(
                            modelId = model.id,
                            downloadStatus = LocalDownloadStatus.NOT_DOWNLOADED,
                            totalBytes = model.sizeBytes
                        )
                    }
                }
            }
            _states.update { it + (model.id to state) }
        }
    }

    /** Real RAM / storage numbers, read from the platform. */
    fun refreshDeviceInfo() {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        val dir = modelsDir()
        val stat = runCatching { StatFs(dir.absolutePath) }.getOrNull()
        val freeBytes = if (stat != null) stat.availableBytes else 0L
        val totalBytes = if (stat != null) stat.totalBytes else 0L
        val used = LocalModelCatalog.models.sumOf { model ->
            val file = modelFile(model)
            if (file.exists()) file.length() else 0L
        }
        _deviceInfo.value = LocalDeviceInfo(
            totalRamBytes = memoryInfo.totalMem,
            availableRamBytes = memoryInfo.availMem,
            freeSpaceBytes = freeBytes,
            totalSpaceBytes = totalBytes,
            modelsUsedBytes = used,
            cpuCores = Runtime.getRuntime().availableProcessors()
        )
    }

    /** Directory holding downloaded GGUF files. App-private, no permission needed. */
    fun modelsDir(): File {
        val external = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val base = external ?: context.filesDir
        return File(base, "agentx-models").apply { mkdirs() }
    }

    fun modelFile(model: LocalModel): File = File(modelsDir(), model.fileName)
    fun partFile(model: LocalModel): File = File(modelsDir(), model.fileName + ".part")

    fun isDownloaded(modelId: String): Boolean =
        _states.value[modelId]?.downloadStatus == LocalDownloadStatus.DOWNLOADED

    fun isLoaded(modelId: String): Boolean =
        _states.value[modelId]?.isLoaded == true

    /** Null when the model may be downloaded, otherwise the honest reason why not. */
    fun downloadBlockReason(model: LocalModel): String? {
        val info = _deviceInfo.value
        if (!localAiEnabled.value) return "Local AI is turned off. Enable it above first."
        if (info == null) return null
        if (info.totalRamBytes < model.minTotalRamBytes) {
            return "Needs ${LocalModelCatalog.formatRam(model.minTotalRamBytes)} RAM, " +
                "this device has ${LocalModelCatalog.formatRam(info.totalRamBytes)}."
        }
        if (info.freeSpaceBytes < model.sizeBytes + DOWNLOAD_HEADROOM_BYTES) {
            return "Not enough free space — needs about " +
                "${LocalModelCatalog.formatSize(model.sizeBytes)} free."
        }
        return null
    }

    fun setLocalAiEnabled(enabled: Boolean) {
        scope.launch {
            settingsRepository.setLocalAiEnabled(enabled)
            if (!enabled) unloadModel()
        }
    }

    /** Starts (or restarts) a download. Never called without a user tap. */
    fun startDownload(modelId: String) {
        val model = LocalModelCatalog.byId(modelId) ?: return
        if (downloadJobs[modelId]?.isActive == true) return
        if (downloadBlockReason(model) != null) return
        pauseRequested.remove(modelId)
        updateState(modelId) {
            it.copy(
                downloadStatus = LocalDownloadStatus.DOWNLOADING,
                errorMessage = null
            )
        }
        downloadJobs[modelId] = scope.launch {
            runDownload(model)
        }
    }

    /** Pauses: stops the stream, keeps the partial file for resume. */
    fun pauseDownload(modelId: String) {
        pauseRequested += modelId
        downloadJobs[modelId]?.cancel()
    }

    /** Resumes from the partial file via an HTTP Range request. */
    fun resumeDownload(modelId: String) {
        startDownload(modelId)
    }

    /** Cancels: stops the stream and deletes the partial file. */
    fun cancelDownload(modelId: String) {
        pauseRequested.remove(modelId)
        downloadJobs[modelId]?.cancel()
        scope.launch {
            val model = LocalModelCatalog.byId(modelId) ?: return@launch
            val current = _states.value[modelId]?.downloadStatus
            if (current != LocalDownloadStatus.DOWNLOADING &&
                current != LocalDownloadStatus.PAUSED &&
                current != LocalDownloadStatus.FAILED
            ) {
                return@launch
            }
            runCatching { partFile(model).delete() }
            updateState(modelId) {
                it.copy(
                    downloadStatus = LocalDownloadStatus.NOT_DOWNLOADED,
                    bytesDownloaded = 0L,
                    errorMessage = null
                )
            }
            store.saveRecord(
                LocalDownloadRecord(modelId, LocalDownloadStatus.NOT_DOWNLOADED, 0L)
            )
        }
    }

    /** Deletes a downloaded model file and its record. Unloads it first if loaded. */
    fun deleteModel(modelId: String) {
        val model = LocalModelCatalog.byId(modelId) ?: return
        scope.launch {
            if (engine.currentModelId == modelId) unloadModel()
            runCatching { modelFile(model).delete() }
            runCatching { partFile(model).delete() }
            store.removeRecord(modelId)
            updateState(modelId) {
                it.copy(
                    downloadStatus = LocalDownloadStatus.NOT_DOWNLOADED,
                    bytesDownloaded = 0L,
                    isLoaded = false,
                    memoryUsedBytes = null,
                    errorMessage = null
                )
            }
            refreshDeviceInfo()
        }
    }

    /**
     * Loads a downloaded model into llama.cpp. Returns failure with the real
     * reason (not downloaded, not enough free RAM, native load error).
     */
    suspend fun loadModel(modelId: String): Result<Unit> {
        val model = LocalModelCatalog.byId(modelId)
            ?: return Result.failure(AiException("Unknown local model."))
        if (!localAiEnabled.value) {
            return Result.failure(AiException("Local AI is turned off in AI Model Settings."))
        }
        val state = _states.value[modelId]
        if (state?.downloadStatus != LocalDownloadStatus.DOWNLOADED) {
            return Result.failure(
                AiException("Download ${model.displayName} first in AI Model Settings.")
            )
        }
        if (engine.isLoaded && engine.currentModelId == modelId) {
            return Result.success(Unit)
        }
        val file = modelFile(model)
        if (!file.exists()) {
            updateState(modelId) {
                it.copy(downloadStatus = LocalDownloadStatus.NOT_DOWNLOADED, bytesDownloaded = 0L)
            }
            return Result.failure(
                AiException("The model file is missing — download ${model.displayName} again.")
            )
        }
        val info = _deviceInfo.value
        if (info != null && info.availableRamBytes < model.estimatedLoadRamBytes) {
            return Result.failure(
                AiException(
                    "Not enough free RAM to load ${model.displayName} " +
                        "(needs about ${LocalModelCatalog.formatSize(model.estimatedLoadRamBytes)}, " +
                        "${LocalModelCatalog.formatSize(info.availableRamBytes)} free). " +
                        "Close other apps and try again."
                )
            )
        }
        val before = currentAvailMem()
        val result = engine.load(file, modelId)
        val after = currentAvailMem()
        result
            .onSuccess {
                val used = (before - after).takeIf { it > 0 }
                updateState(modelId) {
                    it.copy(isLoaded = true, memoryUsedBytes = used, errorMessage = null)
                }
                _states.value.keys
                    .filter { it != modelId }
                    .forEach { otherId ->
                        updateState(otherId) {
                            it.copy(isLoaded = false, memoryUsedBytes = null)
                        }
                    }
            }
            .onFailure { error ->
                updateState(modelId) {
                    it.copy(
                        isLoaded = false,
                        errorMessage = error.message ?: "Model failed to load."
                    )
                }
            }
        return result
    }

    /** Unloads the currently loaded model, if any. */
    fun unloadModel() {
        engine.unload()
        _states.value.keys.forEach { modelId ->
            updateState(modelId) {
                it.copy(isLoaded = false, memoryUsedBytes = null)
            }
        }
    }

    private fun currentAvailMem(): Long {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        return memoryInfo.availMem
    }

    private fun updateState(modelId: String, transform: (LocalModelState) -> LocalModelState) {
        _states.update { current ->
            val old = current[modelId] ?: return@update current
            current + (modelId to transform(old))
        }
    }

    private suspend fun runDownload(model: LocalModel) {
        val part = partFile(model)
        val final = modelFile(model)
        var downloaded = if (part.exists()) part.length() else 0L
        var lastPersisted = 0L
        var lastUiUpdate = 0L
        try {
            val requestBuilder = Request.Builder().url(model.downloadUrl)
            if (downloaded > 0) {
                requestBuilder.header("Range", "bytes=$downloaded-")
            }
            val response = withContext(Dispatchers.IO) {
                okHttpClient.newCall(requestBuilder.build()).execute()
            }
            response.use { res ->
                if (res.code == 200 && downloaded > 0) {
                    // Server ignored the Range header: restart from zero.
                    runCatching { part.delete() }
                    downloaded = 0L
                }
                if (res.code != 200 && res.code != 206) {
                    throw IOException("Download failed (HTTP ${res.code}). Try again.")
                }
                val body = res.body ?: throw IOException("Empty download response. Try again.")
                val append = res.code == 206 && downloaded > 0
                FileOutputStream(part, append).use { out ->
                    val input = body.byteStream()
                    val buffer = ByteArray(8192)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        out.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastUiUpdate >= PROGRESS_UPDATE_MS) {
                            lastUiUpdate = now
                            updateState(model.id) {
                                it.copy(
                                    downloadStatus = LocalDownloadStatus.DOWNLOADING,
                                    bytesDownloaded = downloaded
                                )
                            }
                        }
                        if (downloaded - lastPersisted >= 5L * 1024L * 1024L) {
                            lastPersisted = downloaded
                            store.saveRecord(
                                LocalDownloadRecord(
                                    model.id,
                                    LocalDownloadStatus.DOWNLOADING,
                                    downloaded
                                )
                            )
                        }
                    }
                    out.flush()
                }
            }
            if (downloaded != model.sizeBytes) {
                throw IOException(
                    "Downloaded file size does not match " +
                        "(${LocalModelCatalog.formatSize(downloaded)} of " +
                        "${LocalModelCatalog.formatSize(model.sizeBytes)}). Try again."
                )
            }
            val renamed = part.renameTo(final)
            if (!renamed) {
                part.copyTo(final, overwrite = true)
                part.delete()
            }
            updateState(model.id) {
                it.copy(
                    downloadStatus = LocalDownloadStatus.DOWNLOADED,
                    bytesDownloaded = model.sizeBytes,
                    errorMessage = null
                )
            }
            store.saveRecord(
                LocalDownloadRecord(model.id, LocalDownloadStatus.DOWNLOADED, model.sizeBytes)
            )
            refreshDeviceInfo()
        } catch (e: CancellationException) {
            if (pauseRequested.remove(model.id)) {
                updateState(model.id) {
                    it.copy(
                        downloadStatus = LocalDownloadStatus.PAUSED,
                        bytesDownloaded = downloaded,
                        errorMessage = null
                    )
                }
                store.saveRecord(
                    LocalDownloadRecord(model.id, LocalDownloadStatus.PAUSED, downloaded)
                )
            } else {
                // Cancelled without pause: the caller (cancelDownload) resets the state.
                runCatching { part.delete() }
            }
            throw e
        } catch (e: Exception) {
            updateState(model.id) {
                it.copy(
                    downloadStatus = LocalDownloadStatus.FAILED,
                    bytesDownloaded = downloaded,
                    errorMessage = e.message ?: "Download failed. Try again."
                )
            }
            store.saveRecord(
                LocalDownloadRecord(model.id, LocalDownloadStatus.FAILED, downloaded)
            )
        } finally {
            downloadJobs.remove(model.id)
        }
    }
}
