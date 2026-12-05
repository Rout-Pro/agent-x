package com.gyan.agentx.features.models

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.ai.AiConnectionResult
import com.gyan.agentx.ai.AiProviderRegistry
import com.gyan.agentx.ai.LocalModelCatalog
import com.gyan.agentx.ai.ModelCatalog
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.LocalDownloadStatus
import com.gyan.agentx.domain.model.LocalModel
import com.gyan.agentx.domain.model.ProviderType
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader
import com.gyan.agentx.ui.components.StatCard
import com.gyan.agentx.ui.components.ToggleSettingRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Result of a connection test for one provider. */
sealed class TestState {
    data object Idle : TestState()
    data object Testing : TestState()
    data class Result(val message: String, val success: Boolean) : TestState()
}

/** Shows only the last 4 characters of a saved key; the rest is never displayed. */
fun maskKey(key: String): String =
    if (key.length <= 4) "****" else "****" + key.takeLast(4)

@HiltViewModel
class ModelSettingsViewModel @Inject constructor(
    val settingsRepository: SettingsRepository,
    private val registry: AiProviderRegistry,
    private val eventLogger: EventLogger
) : ViewModel() {

    var geminiTest by mutableStateOf<TestState>(TestState.Idle)
        private set
    var openAiTest by mutableStateOf<TestState>(TestState.Idle)
        private set
    var geminiConnected by mutableStateOf(false)
        private set
    var openAiConnected by mutableStateOf(false)
        private set
    var notice by mutableStateOf<String?>(null)
        private set

    fun selectModel(modelId: String) {
        viewModelScope.launch {
            settingsRepository.setSelectedModelId(modelId)
            eventLogger.log("Model selected", modelId)
        }
    }

    fun saveGeminiKey(key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) {
            notice = "Enter your Gemini API key first."
            return
        }
        viewModelScope.launch {
            settingsRepository.setGeminiApiKey(clean)
            geminiConnected = false
            geminiTest = TestState.Idle
            notice = "Gemini key saved on this device."
            eventLogger.log("Gemini key saved")
        }
    }

    fun removeGeminiKey() {
        viewModelScope.launch {
            settingsRepository.setGeminiApiKey("")
            geminiConnected = false
            geminiTest = TestState.Idle
            notice = "Gemini key removed."
            eventLogger.log("Gemini key removed")
        }
    }

    fun saveOpenAi(baseUrl: String, key: String) {
        val cleanKey = key.trim()
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (cleanKey.isEmpty()) {
            notice = "Enter your OpenAI-compatible API key first."
            return
        }
        if (cleanUrl.isEmpty()) {
            notice = "Enter the provider base URL first."
            return
        }
        viewModelScope.launch {
            settingsRepository.setOpenAiBaseUrl(cleanUrl)
            settingsRepository.setOpenAiApiKey(cleanKey)
            openAiConnected = false
            openAiTest = TestState.Idle
            notice = "OpenAI-compatible credentials saved on this device."
            eventLogger.log("OpenAI-compatible credentials saved")
        }
    }

    fun removeOpenAiKey() {
        viewModelScope.launch {
            settingsRepository.setOpenAiApiKey("")
            openAiConnected = false
            openAiTest = TestState.Idle
            notice = "OpenAI-compatible key removed."
            eventLogger.log("OpenAI-compatible key removed")
        }
    }

    fun testGemini() {
        viewModelScope.launch {
            geminiTest = TestState.Testing
            val result = registry.geminiProvider.testConnection()
            geminiTest = when (result) {
                is AiConnectionResult.Success -> {
                    geminiConnected = true
                    TestState.Result(result.message, true)
                }
                is AiConnectionResult.Failure -> {
                    geminiConnected = false
                    TestState.Result(result.message, false)
                }
                is AiConnectionResult.NotConfigured -> {
                    geminiConnected = false
                    TestState.Result(result.message, false)
                }
            }
            eventLogger.log("Gemini connection tested")
        }
    }

    fun testOpenAi() {
        viewModelScope.launch {
            openAiTest = TestState.Testing
            val result = registry.openAiProvider.testConnection()
            openAiTest = when (result) {
                is AiConnectionResult.Success -> {
                    openAiConnected = true
                    TestState.Result(result.message, true)
                }
                is AiConnectionResult.Failure -> {
                    openAiConnected = false
                    TestState.Result(result.message, false)
                }
                is AiConnectionResult.NotConfigured -> {
                    openAiConnected = false
                    TestState.Result(result.message, false)
                }
            }
            eventLogger.log("OpenAI-compatible connection tested")
        }
    }

    fun clearNotice() {
        notice = null
    }
}

/**
 * AI Model Settings — Phase 3: real provider credentials + connection tests.
 * Keys are entered by the user, stored in DataStore on this device only,
 * shown masked, and never logged. Usage numbers are real, from provider
 * usageMetadata — zeros until the first real call.
 */
@Composable
fun ModelSettingsScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: ModelSettingsViewModel = hiltViewModel()
    val localViewModel: LocalModelsViewModel = hiltViewModel()
    val localStates by localViewModel.states.collectAsState()
    val anyLocalDownloaded = localStates.values.any {
        it.downloadStatus == LocalDownloadStatus.DOWNLOADED
    }
    val settings by viewModel.settingsRepository.settings.collectAsState(
        initial = com.gyan.agentx.domain.model.AppSettings()
    )
    val clipboardManager = LocalClipboardManager.current

    var geminiDraft by remember { mutableStateOf("") }
    var showGeminiKey by remember { mutableStateOf(false) }
    var openAiDraft by remember { mutableStateOf("") }
    var showOpenAiKey by remember { mutableStateOf(false) }
    var openAiUrlDraft by remember(settings.openAiBaseUrl) {
        mutableStateOf(settings.openAiBaseUrl)
    }

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened AI Model Settings") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 20.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Model Settings",
                subtitle = "Add your own provider keys. Keys stay on this phone only — they are never uploaded or logged."
            )
        }

        // ---- Usage (real numbers) ----
        item {
            GlassCard {
                Text(text = "Usage today", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(4.dp))
                val totalTokens = settings.usagePromptTokensToday + settings.usageCompletionTokensToday
                Text(
                    text = if (settings.usageDate.isBlank()) {
                        "No AI calls yet — 0 requests, 0 tokens."
                    } else {
                        "${settings.usageDate}: ${settings.usageRequestsToday} requests, " +
                            "$totalTokens tokens " +
                            "(${settings.usagePromptTokensToday} prompt + " +
                            "${settings.usageCompletionTokensToday} completion)."
                    },
                    style = AgentXType.body,
                    color = palette.muted
                )
            }
        }

        // ---- Gemini ----
        item {
            GlassCard {
                Text(text = "Gemini (Google)", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Free key from Google AI Studio (aistudio.google.com). " +
                        "Paste it below — it is stored on this device only.",
                    style = AgentXType.caption,
                    color = palette.muted
                )
                Spacer(Modifier.height(12.dp))
                if (settings.geminiApiKey.isNotBlank()) {
                    Text(
                        text = "Saved key: ${maskKey(settings.geminiApiKey)}",
                        style = AgentXType.body,
                        color = palette.success
                    )
                    Spacer(Modifier.height(8.dp))
                }
                AgentXTextField(
                    value = geminiDraft,
                    onValueChange = { geminiDraft = it; viewModel.clearNotice() },
                    label = if (settings.geminiApiKey.isBlank()) "Gemini API key" else "New Gemini API key (replaces saved key)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                                Icon(
                                    imageVector = if (showGeminiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showGeminiKey) "Hide key" else "Show key",
                                    tint = palette.muted
                                )
                            }
                            IconButton(onClick = {
                                clipboardManager.getText()?.text?.let { geminiDraft = it }
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = "Paste key",
                                    tint = palette.muted
                                )
                            }
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = "Save key",
                        icon = Icons.Filled.Key,
                        onClick = {
                            viewModel.saveGeminiKey(geminiDraft)
                            geminiDraft = ""
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (settings.geminiApiKey.isNotBlank()) {
                        OutlineButton(
                            text = "Remove",
                            icon = Icons.Filled.Delete,
                            onClick = { viewModel.removeGeminiKey() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlineButton(
                    text = if (viewModel.geminiTest is TestState.Testing) "Testing…" else "Test connection",
                    icon = Icons.Filled.Refresh,
                    onClick = { viewModel.testGemini() },
                    enabled = viewModel.geminiTest !is TestState.Testing,
                    modifier = Modifier.fillMaxWidth()
                )
                when (val test = viewModel.geminiTest) {
                    is TestState.Result -> {
                        Spacer(Modifier.height(10.dp))
                        InfoBanner(
                            text = test.message,
                            icon = if (test.success) Icons.Filled.CheckCircle else Icons.Filled.Warning
                        )
                    }
                    else -> Unit
                }
                Spacer(Modifier.height(12.dp))
                ModelCatalog.modelsFor(ProviderType.GEMINI).forEach { model ->
                    ModelRow(
                        modelName = model.name,
                        description = model.description,
                        statusLine = "Context: ${model.contextWindow} | " +
                            (if (model.isFreeTier) "Free tier available" else "Paid model") +
                            " | " + when {
                                viewModel.geminiConnected -> "Connected"
                                settings.geminiApiKey.isNotBlank() -> "Key saved — not tested yet"
                                else -> "Not connected"
                            },
                        statusOk = viewModel.geminiConnected,
                        selected = settings.selectedModelId == model.id,
                        onSelect = { viewModel.selectModel(model.id) }
                    )
                }
            }
        }

        // ---- OpenAI-compatible ----
        item {
            GlassCard {
                Text(text = "OpenAI-compatible", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Any server speaking the OpenAI chat API (OpenAI, Groq, Together, " +
                        "OpenRouter, local Ollama/LM Studio). Your key and URL stay on this device.",
                    style = AgentXType.caption,
                    color = palette.muted
                )
                Spacer(Modifier.height(12.dp))
                if (settings.openAiApiKey.isNotBlank()) {
                    Text(
                        text = "Saved key: ${maskKey(settings.openAiApiKey)}",
                        style = AgentXType.body,
                        color = palette.success
                    )
                    Spacer(Modifier.height(8.dp))
                }
                AgentXTextField(
                    value = openAiUrlDraft,
                    onValueChange = { openAiUrlDraft = it; viewModel.clearNotice() },
                    label = "Base URL (e.g. https://api.openai.com/v1)"
                )
                Spacer(Modifier.height(10.dp))
                AgentXTextField(
                    value = openAiDraft,
                    onValueChange = { openAiDraft = it; viewModel.clearNotice() },
                    label = if (settings.openAiApiKey.isBlank()) "API key" else "New API key (replaces saved key)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (showOpenAiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showOpenAiKey = !showOpenAiKey }) {
                                Icon(
                                    imageVector = if (showOpenAiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showOpenAiKey) "Hide key" else "Show key",
                                    tint = palette.muted
                                )
                            }
                            IconButton(onClick = {
                                clipboardManager.getText()?.text?.let { openAiDraft = it }
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = "Paste key",
                                    tint = palette.muted
                                )
                            }
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = "Save",
                        icon = Icons.Filled.Key,
                        onClick = {
                            viewModel.saveOpenAi(openAiUrlDraft, openAiDraft)
                            openAiDraft = ""
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (settings.openAiApiKey.isNotBlank()) {
                        OutlineButton(
                            text = "Remove",
                            icon = Icons.Filled.Delete,
                            onClick = { viewModel.removeOpenAiKey() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlineButton(
                    text = if (viewModel.openAiTest is TestState.Testing) "Testing…" else "Test connection",
                    icon = Icons.Filled.Refresh,
                    onClick = { viewModel.testOpenAi() },
                    enabled = viewModel.openAiTest !is TestState.Testing,
                    modifier = Modifier.fillMaxWidth()
                )
                when (val test = viewModel.openAiTest) {
                    is TestState.Result -> {
                        Spacer(Modifier.height(10.dp))
                        InfoBanner(
                            text = test.message,
                            icon = if (test.success) Icons.Filled.CheckCircle else Icons.Filled.Warning
                        )
                    }
                    else -> Unit
                }
                Spacer(Modifier.height(12.dp))
                ModelCatalog.modelsFor(ProviderType.OPENAI_COMPATIBLE).forEach { model ->
                    ModelRow(
                        modelName = model.name,
                        description = model.description,
                        statusLine = "Context: ${model.contextWindow} | " +
                            (if (model.isFreeTier) "Free tier available" else "Paid model") +
                            " | " + when {
                                viewModel.openAiConnected -> "Connected"
                                settings.openAiApiKey.isNotBlank() -> "Key saved — not tested yet"
                                else -> "Not connected"
                            },
                        statusOk = viewModel.openAiConnected,
                        selected = settings.selectedModelId == model.id,
                        onSelect = { viewModel.selectModel(model.id) }
                    )
                }
            }
        }

        // ---- Local (Phase 7: real on-device inference) ----
        item {
            LocalModelsSection(
                localViewModel = localViewModel,
                selectedModelId = settings.selectedModelId,
                onSelectModel = { viewModel.selectModel(it) }
            )
        }

        if (viewModel.notice != null) {
            item {
                InfoBanner(
                    text = viewModel.notice!!,
                    icon = Icons.Filled.CheckCircle
                )
            }
        }

        item {
            GlassCard {
                Icon(
                    imageVector = Icons.Filled.ModelTraining,
                    contentDescription = null,
                    tint = palette.violetSoft,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Selected model: ${ModelCatalog.byId(settings.selectedModelId)?.name ?: settings.selectedModelId}",
                    style = AgentXType.body,
                    color = palette.text
                )
                Text(
                    text = "Your choice is saved on this device and used by the Chat Playground.",
                    style = AgentXType.caption,
                    color = palette.muted
                )
                if (settings.geminiApiKey.isBlank() && settings.openAiApiKey.isBlank() &&
                    !anyLocalDownloaded
                ) {
                    Spacer(Modifier.height(8.dp))
                    InfoBanner(
                        text = "No provider key is saved yet and no local model is downloaded, " +
                            "so the Chat Playground cannot reply. Add a free Gemini key above " +
                            "or download a local model below to start chatting.",
                        icon = Icons.Filled.CloudOff
                    )
                }
            }
        }
    }
}

/** One model row: radio button + name + description + honest status line. */
@Composable
private fun ModelRow(
    modelName: String,
    description: String,
    statusLine: String,
    statusOk: Boolean,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(
                selectedColor = palette.violet,
                unselectedColor = palette.muted
            )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = modelName, style = AgentXType.body, color = palette.text)
            Text(text = description, style = AgentXType.caption, color = palette.muted)
            Text(
                text = statusLine,
                style = AgentXType.tiny,
                color = if (statusOk) palette.success else palette.warning
            )
        }
    }
}

/**
 * Local (on-device) section — Phase 7, LIVE. Real device numbers, a real
 * master switch, and per-model download / load controls. Downloads start
 * only when the user taps Download; loading runs the model on this phone.
 */
@Composable
private fun LocalModelsSection(
    localViewModel: LocalModelsViewModel,
    selectedModelId: String,
    onSelectModel: (String) -> Unit
) {
    val palette = LocalPalette.current
    val states by localViewModel.states.collectAsState()
    val deviceInfo by localViewModel.deviceInfo.collectAsState()
    val enabled by localViewModel.localAiEnabled.collectAsState()
    val canRunAny by localViewModel.canRunAnyModel.collectAsState()

    LaunchedEffect(Unit) { localViewModel.refreshDeviceInfo() }

    GlassCard {
        Text(text = "Local (on-device)", style = AgentXType.subtitle, color = palette.text)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "On-device inference with llama.cpp. Models download only when you tap " +
                "Download — nothing downloads automatically. A loaded local model chats " +
                "fully offline, with no key and no usage limits.",
            style = AgentXType.caption,
            color = palette.muted
        )
        Spacer(Modifier.height(12.dp))

        if (deviceInfo != null) {
            val info = deviceInfo!!
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(
                    value = LocalModelCatalog.formatRam(info.totalRamBytes),
                    label = "Device RAM",
                    icon = Icons.Filled.Memory,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    value = LocalModelCatalog.formatSize(info.freeSpaceBytes),
                    label = "Free space",
                    icon = Icons.Filled.Storage,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    value = LocalModelCatalog.formatSize(info.modelsUsedBytes),
                    label = "Models on disk",
                    icon = Icons.Filled.SmartToy,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "${LocalModelCatalog.formatSize(info.availableRamBytes)} RAM free right now · " +
                    "${info.cpuCores} CPU cores",
                style = AgentXType.caption,
                color = palette.muted
            )
            Spacer(Modifier.height(8.dp))
        }

        ToggleSettingRow(
            icon = Icons.Filled.SmartToy,
            title = "Local AI",
            subtitle = "Enable on-device inference. Turning it off unloads the model.",
            checked = enabled,
            onCheckedChange = { localViewModel.setLocalAiEnabled(it) }
        )

        if (!canRunAny) {
            Spacer(Modifier.height(8.dp))
            InfoBanner(
                text = "This device has " +
                    "${deviceInfo?.let { LocalModelCatalog.formatRam(it.totalRamBytes) } ?: "?"} RAM — " +
                    "the smallest local model needs 3 GB. Local AI stays off on this device.",
                icon = Icons.Filled.Warning
            )
        }

        Spacer(Modifier.height(12.dp))
        LocalModelCatalog.models.forEach { localModel ->
            val state = states[localModel.id]
            val blockReason = localViewModel.manager.downloadBlockReason(localModel)
            LocalModelCard(
                localModel = localModel,
                state = state,
                blockReason = blockReason,
                selected = selectedModelId == localModel.id,
                onSelect = { onSelectModel(localModel.id) },
                onDownload = { localViewModel.download(localModel.id) },
                onPause = { localViewModel.pause(localModel.id) },
                onResume = { localViewModel.resume(localModel.id) },
                onCancel = { localViewModel.cancel(localModel.id) },
                onDelete = { localViewModel.delete(localModel.id) },
                onLoad = { localViewModel.load(localModel.id) },
                onUnload = { localViewModel.unload() }
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

/** One local model: radio button, real size/license/RAM facts, live status, real actions. */
@Composable
private fun LocalModelCard(
    localModel: LocalModel,
    state: com.gyan.agentx.domain.model.LocalModelState?,
    blockReason: String?,
    selected: Boolean,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onLoad: () -> Unit,
    onUnload: () -> Unit
) {
    val palette = LocalPalette.current
    val status = state?.downloadStatus ?: LocalDownloadStatus.NOT_DOWNLOADED
    val statusLine = when (status) {
        LocalDownloadStatus.NOT_DOWNLOADED -> "Not downloaded"
        LocalDownloadStatus.DOWNLOADING -> "Downloading ${"%.0f".format((state?.progress ?: 0f) * 100)}% — " +
            "${LocalModelCatalog.formatSize(state?.bytesDownloaded ?: 0)} of " +
            LocalModelCatalog.formatSize(localModel.sizeBytes)
        LocalDownloadStatus.PAUSED -> "Paused at ${"%.0f".format((state?.progress ?: 0f) * 100)}% — " +
            "${LocalModelCatalog.formatSize(state?.bytesDownloaded ?: 0)} of " +
            LocalModelCatalog.formatSize(localModel.sizeBytes)
        LocalDownloadStatus.DOWNLOADED -> if (state?.isLoaded == true) {
            "Loaded" + (state.memoryUsedBytes?.let {
                " — using about ${LocalModelCatalog.formatSize(it)} memory"
            } ?: "")
        } else {
            "Downloaded — ready to load"
        }
        LocalDownloadStatus.FAILED -> "Download failed: ${state?.errorMessage ?: "try again"}"
    }
    Row(modifier = Modifier.fillMaxWidth()) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(
                selectedColor = palette.violet,
                unselectedColor = palette.muted
            )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = localModel.displayName, style = AgentXType.body, color = palette.text)
            Text(text = localModel.description, style = AgentXType.caption, color = palette.muted)
            Text(
                text = "${LocalModelCatalog.formatSize(localModel.sizeBytes)} · ${localModel.license} · " +
                    "Context: ${localModel.contextWindow} · Needs " +
                    "${LocalModelCatalog.formatRam(localModel.minTotalRamBytes)} RAM",
                style = AgentXType.tiny,
                color = palette.muted
            )
            Text(
                text = statusLine,
                style = AgentXType.tiny,
                color = if (state?.isLoaded == true) palette.success else palette.warning
            )
            if (status == LocalDownloadStatus.DOWNLOADING ||
                status == LocalDownloadStatus.PAUSED
            ) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { state?.progress ?: 0f },
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.violet,
                    trackColor = palette.surface2
                )
            }
            if (blockReason != null && status == LocalDownloadStatus.NOT_DOWNLOADED) {
                Spacer(Modifier.height(4.dp))
                Text(text = blockReason, style = AgentXType.tiny, color = palette.danger)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (status) {
                    LocalDownloadStatus.NOT_DOWNLOADED -> {
                        OutlineButton(
                            text = "Download",
                            icon = Icons.Filled.Download,
                            onClick = onDownload,
                            enabled = blockReason == null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LocalDownloadStatus.DOWNLOADING -> {
                        OutlineButton(
                            text = "Pause",
                            icon = Icons.Filled.Pause,
                            onClick = onPause,
                            modifier = Modifier.weight(1f)
                        )
                        OutlineButton(
                            text = "Cancel",
                            icon = Icons.Filled.Cancel,
                            onClick = onCancel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LocalDownloadStatus.PAUSED -> {
                        OutlineButton(
                            text = "Resume",
                            icon = Icons.Filled.PlayArrow,
                            onClick = onResume,
                            modifier = Modifier.weight(1f)
                        )
                        OutlineButton(
                            text = "Cancel",
                            icon = Icons.Filled.Cancel,
                            onClick = onCancel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LocalDownloadStatus.DOWNLOADED -> {
                        if (state?.isLoaded == true) {
                            OutlineButton(
                                text = "Unload",
                                icon = Icons.Filled.Close,
                                onClick = onUnload,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            PrimaryButton(
                                text = "Load",
                                icon = Icons.Filled.PlayArrow,
                                onClick = onLoad,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlineButton(
                            text = "Delete",
                            icon = Icons.Filled.Delete,
                            onClick = onDelete,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LocalDownloadStatus.FAILED -> {
                        OutlineButton(
                            text = "Retry",
                            icon = Icons.Filled.Refresh,
                            onClick = onDownload,
                            modifier = Modifier.weight(1f)
                        )
                        OutlineButton(
                            text = "Cancel",
                            icon = Icons.Filled.Cancel,
                            onClick = onCancel,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
