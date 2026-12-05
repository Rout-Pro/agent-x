package com.gyan.agentx.features.models

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gyan.agentx.ai.LocalModelCatalog
import com.gyan.agentx.ai.LocalModelManager
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.domain.model.LocalDeviceInfo
import com.gyan.agentx.domain.model.LocalModelState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel for the Local (on-device) section of AI Model Settings.
 * All state comes from [LocalModelManager]; this class only forwards user
 * actions and logs real events. Nothing here downloads without a tap.
 */
@HiltViewModel
class LocalModelsViewModel @Inject constructor(
    val manager: LocalModelManager,
    private val eventLogger: EventLogger
) : ViewModel() {

    val states: StateFlow<Map<String, LocalModelState>> = manager.states

    val deviceInfo: StateFlow<LocalDeviceInfo?> = manager.deviceInfo

    val localAiEnabled: StateFlow<Boolean> = manager.localAiEnabled

    /** True when this device can run at least the smallest local model. */
    val canRunAnyModel: StateFlow<Boolean> = manager.deviceInfo
        .map { info ->
            val smallest = LocalModelCatalog.models.minOf { it.minTotalRamBytes }
            info == null || info.totalRamBytes >= smallest
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun setLocalAiEnabled(enabled: Boolean) {
        manager.setLocalAiEnabled(enabled)
        eventLogger.log(if (enabled) "Local AI enabled" else "Local AI disabled")
    }

    fun download(modelId: String) {
        manager.startDownload(modelId)
        eventLogger.log("Local model download started", modelId)
    }

    fun pause(modelId: String) {
        manager.pauseDownload(modelId)
        eventLogger.log("Local model download paused", modelId)
    }

    fun resume(modelId: String) {
        manager.resumeDownload(modelId)
        eventLogger.log("Local model download resumed", modelId)
    }

    fun cancel(modelId: String) {
        manager.cancelDownload(modelId)
        eventLogger.log("Local model download cancelled", modelId)
    }

    fun delete(modelId: String) {
        manager.deleteModel(modelId)
        eventLogger.log("Local model deleted", modelId)
    }

    fun load(modelId: String) {
        viewModelScope.launch {
            val result = manager.loadModel(modelId)
            result
                .onSuccess { eventLogger.log("Local model loaded", modelId) }
                .onFailure { eventLogger.log("Local model load failed", modelId) }
        }
    }

    fun unload() {
        manager.unloadModel()
        eventLogger.log("Local model unloaded")
    }

    fun refreshDeviceInfo() {
        manager.refreshDeviceInfo()
    }
}
