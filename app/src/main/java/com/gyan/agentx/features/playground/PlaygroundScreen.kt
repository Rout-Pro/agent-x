package com.gyan.agentx.features.playground

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.ai.AiException
import com.gyan.agentx.ai.AiProviderRegistry
import com.gyan.agentx.ai.AiRequest
import com.gyan.agentx.ai.LocalModelManager
import com.gyan.agentx.ai.ModelCatalog
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.AppSettings
import com.gyan.agentx.domain.model.ChatMessage
import com.gyan.agentx.domain.model.ChatRole
import com.gyan.agentx.domain.model.LocalDownloadStatus
import com.gyan.agentx.domain.model.LocalModelState
import com.gyan.agentx.domain.model.ProviderType
import com.gyan.agentx.domain.repository.AgentRepository
import com.gyan.agentx.domain.repository.ChatMessageRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class PlaygroundViewModel @Inject constructor(
    private val agentRepository: AgentRepository,
    private val chatRepository: ChatMessageRepository,
    val settingsRepository: SettingsRepository,
    val registry: AiProviderRegistry,
    private val localModelManager: LocalModelManager,
    private val eventLogger: EventLogger
) : ViewModel() {

    val agents: StateFlow<List<Agent>> = agentRepository.agents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Live local-model download/load state (Phase 7). */
    val localStates: StateFlow<Map<String, LocalModelState>> = localModelManager.states

    /** Local AI master switch (Phase 7). */
    val localAiEnabled: StateFlow<Boolean> = localModelManager.localAiEnabled

    private val _selectedAgentId = MutableStateFlow<String?>(null)
    val selectedAgentId: StateFlow<String?> = _selectedAgentId

    val selectedAgent: StateFlow<Agent?> = _selectedAgentId
        .flatMapLatest { id -> if (id == null) flowOf(null) else agentRepository.agentById(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val messages: StateFlow<List<ChatMessage>> = _selectedAgentId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else chatRepository.messagesForAgent(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var isStreaming by mutableStateOf(false)
        private set
    var isWaitingFirstToken by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var modelFallbackNote by mutableStateOf<String?>(null)
        private set

    private var streamJob: Job? = null

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val all = agentRepository.agents.first()
            val initial = all.firstOrNull { it.id == settings.lastAgentId }?.id
                ?: all.firstOrNull()?.id
            _selectedAgentId.value = initial
            initial?.let { id -> all.firstOrNull { it.id == id }?.let { applyAgentModel(it) } }
        }
    }

    /** Model chips are real: picking one persists the choice in DataStore. */
    fun selectModel(modelId: String) {
        viewModelScope.launch { settingsRepository.setSelectedModelId(modelId) }
    }

    fun selectAgent(agent: Agent) {
        _selectedAgentId.value = agent.id
        errorMessage = null
        viewModelScope.launch {
            settingsRepository.setLastAgentId(agent.id)
            applyAgentModel(agent)
        }
    }

    /** Uses the agent's configured model when it exists; otherwise falls back
     * to the default model and says so on screen. */
    private suspend fun applyAgentModel(agent: Agent) {
        if (ModelCatalog.byId(agent.modelId) != null &&
            registry.providerForModel(agent.modelId) != null
        ) {
            settingsRepository.setSelectedModelId(agent.modelId)
            modelFallbackNote = null
        } else {
            settingsRepository.setSelectedModelId(ModelCatalog.DEFAULT_MODEL_ID)
            modelFallbackNote = "Agent's model “${agent.modelId}” is not available — " +
                "using Gemini 2.0 Flash instead."
        }
    }

    fun sendMessage(text: String) {
        if (isStreaming) return
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val agentId = _selectedAgentId.value ?: return@launch
            val agent = agentRepository.getAgent(agentId) ?: return@launch
            runGeneration(agent, clean, saveUserMessage = true)
        }
    }

    /** Re-runs the last user prompt: deletes the last assistant reply and
     * generates a fresh one. The user message is not duplicated. */
    fun regenerate() {
        if (isStreaming) return
        val lastUser = messages.value.lastOrNull { it.role == ChatRole.USER } ?: return
        val lastAssistant = messages.value.lastOrNull { it.role == ChatRole.AGENT }
        val agent = selectedAgent.value ?: return
        viewModelScope.launch {
            if (lastAssistant != null) chatRepository.deleteMessage(lastAssistant.id)
            runGeneration(agent, lastUser.content, saveUserMessage = false)
        }
    }

    fun retryLast() = regenerate()

    fun stopGenerating() {
        streamJob?.cancel()
    }

    fun clearChat() {
        val agentId = _selectedAgentId.value ?: return
        viewModelScope.launch {
            chatRepository.deleteMessagesForAgent(agentId)
            errorMessage = null
            eventLogger.log("Playground chat cleared")
        }
    }

    fun clearError() {
        errorMessage = null
    }

    private suspend fun runGeneration(agent: Agent, prompt: String, saveUserMessage: Boolean) {
        val agentId = agent.id
        val current = settingsRepository.settings.first()
        val modelId = current.selectedModelId
        val provider = registry.providerForModel(modelId)
        if (provider == null) {
            errorMessage = "This model is not available. Pick another model."
            return
        }
        if (!registry.isConfigured(provider.providerType, current)) {
            errorMessage = "Add your ${provider.displayName} API key in AI Model Settings " +
                "to start chatting."
            return
        }
        errorMessage = null
        var userMessageId: String? = null
        if (saveUserMessage) {
            val userMessage = ChatMessage(
                id = UUID.randomUUID().toString(),
                agentId = agentId,
                role = ChatRole.USER,
                content = prompt,
                timestamp = System.currentTimeMillis()
            )
            chatRepository.addMessage(userMessage)
            userMessageId = userMessage.id
        } else {
            userMessageId = chatRepository.messagesForAgent(agentId).first()
                .lastOrNull { it.role == ChatRole.USER }?.id
        }
        val assistantMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            agentId = agentId,
            role = ChatRole.AGENT,
            content = "",
            timestamp = System.currentTimeMillis()
        )
        chatRepository.addMessage(assistantMessage)
        // History excludes the current user turn (it is the prompt) and the
        // empty assistant message that is about to be filled.
        val history = chatRepository.messagesForAgent(agentId).first()
            .filter { it.id != assistantMessage.id && it.id != userMessageId }
        val request = AiRequest(
            prompt = prompt,
            modelId = modelId,
            systemPrompt = agent.instructions.ifBlank { null },
            history = history
        )
        val content = StringBuilder()
        isStreaming = true
        isWaitingFirstToken = true
        streamJob = viewModelScope.launch {
            try {
                provider.generateStream(request).collect { chunk ->
                    if (isWaitingFirstToken) isWaitingFirstToken = false
                    content.append(chunk)
                    chatRepository.updateMessage(
                        assistantMessage.copy(content = content.toString())
                    )
                }
                eventLogger.log("Playground reply received", agent.name)
            } catch (e: CancellationException) {
                if (content.isEmpty()) {
                    runCatching { chatRepository.deleteMessage(assistantMessage.id) }
                }
                throw e
            } catch (e: Exception) {
                if (content.isEmpty()) {
                    runCatching { chatRepository.deleteMessage(assistantMessage.id) }
                }
                errorMessage = (e as? AiException)?.message
                    ?: "Something went wrong. Try again."
            } finally {
                isStreaming = false
                isWaitingFirstToken = false
            }
        }
    }
}

/**
 * Agent Chat Playground — Phase 4: LIVE. Pick an agent and chat with it.
 * Messages persist in Room, replies stream in token by token, and every
 * failure is shown honestly. Nothing is faked: without a provider key the
 * composer stays disabled and says so.
 */
@Composable
fun PlaygroundScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: PlaygroundViewModel = hiltViewModel()
    val settings by viewModel.settingsRepository.settings.collectAsState(initial = AppSettings())
    val agents by viewModel.agents.collectAsState()
    val selectedAgent by viewModel.selectedAgent.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val clipboardManager = LocalClipboardManager.current
    var draft by remember { mutableStateOf("") }
    var agentMenuExpanded by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Chat Playground") }
    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length ?: 0) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.size - 1)
    }

    val provider = viewModel.registry.providerForModel(settings.selectedModelId)
    val keyConfigured = provider != null &&
        viewModel.registry.isConfigured(provider.providerType, settings)
    val localStates by viewModel.localStates.collectAsState()
    val localAiEnabled by viewModel.localAiEnabled.collectAsState()
    val isLocalModel = ModelCatalog.byId(settings.selectedModelId)?.provider == ProviderType.LOCAL
    val localReady = isLocalModel && localAiEnabled &&
        localStates[settings.selectedModelId]?.downloadStatus == LocalDownloadStatus.DOWNLOADED
    val canSend = selectedAgent != null && provider != null &&
        (if (isLocalModel) localReady else keyConfigured) &&
        !viewModel.isStreaming

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(20.dp)
    ) {
        SectionHeader(
            title = "Chat Playground",
            subtitle = "Talk to an agent and test its behaviour."
        )
        Spacer(Modifier.height(12.dp))

        // ---- Agent picker ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                OutlineButton(
                    text = selectedAgent?.name ?: "Choose an agent",
                    icon = Icons.Filled.SmartToy,
                    onClick = { agentMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownMenu(
                    expanded = agentMenuExpanded,
                    onDismissRequest = { agentMenuExpanded = false }
                ) {
                    agents.forEach { agent ->
                        DropdownMenuItem(
                            text = { Text(text = agent.name, color = palette.text) },
                            onClick = {
                                viewModel.selectAgent(agent)
                                agentMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // ---- Model chips (persisted in DataStore) ----
        Text(text = "Model", style = AgentXType.subtitle, color = palette.text)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ModelCatalog.models) { model ->
                FilterChip(
                    selected = settings.selectedModelId == model.id,
                    onClick = { viewModel.selectModel(model.id) },
                    label = { Text(text = model.name, color = palette.text) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.violet,
                        containerColor = palette.surface2,
                        labelColor = palette.text,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        if (viewModel.modelFallbackNote != null) {
            InfoBanner(text = viewModel.modelFallbackNote!!, icon = Icons.Filled.Warning)
            Spacer(Modifier.height(12.dp))
        }

        if (agents.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.ChatBubbleOutline,
                title = "No agents yet",
                body = "Create an agent first — the Playground chats with your agents.",
                actionLabel = "Create an agent",
                onAction = { navController.navigate(AgentXRoutes.CREATE_AGENT) }
            )
        } else if (selectedAgent == null) {
            EmptyState(
                icon = Icons.Filled.ChatBubbleOutline,
                title = "Pick an agent",
                body = "Choose an agent above to start chatting."
            )
        } else {
            // ---- Message list ----
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${messages.size} messages",
                    style = AgentXType.tiny,
                    color = palette.muted
                )
                if (messages.isNotEmpty()) {
                    TextButton(onClick = { showClearDialog = true }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            tint = palette.muted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(text = "Clear chat", style = AgentXType.tiny, color = palette.muted)
                    }
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.ChatBubbleOutline,
                            title = "No conversation yet",
                            body = "Say hello to ${selectedAgent!!.name} — replies stream in live."
                        )
                    }
                }
                items(messages, key = { it.id }) { message ->
                    val isLastAssistant = message.role == ChatRole.AGENT &&
                        message.id == messages.lastOrNull { it.role == ChatRole.AGENT }?.id
                    ChatBubble(
                        message = message,
                        showRegenerate = isLastAssistant && !viewModel.isStreaming,
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(message.content))
                        },
                        onRegenerate = { viewModel.regenerate() }
                    )
                }
                if (viewModel.isStreaming && viewModel.isWaitingFirstToken) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            GlassCard(modifier = Modifier.fillMaxWidth(0.85f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = palette.violetSoft,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Thinking…",
                                        style = AgentXType.body,
                                        color = palette.muted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- Error bubble ----
            if (viewModel.errorMessage != null) {
                Spacer(Modifier.height(8.dp))
                InfoBanner(text = viewModel.errorMessage!!, icon = Icons.Filled.Warning)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineButton(
                        text = "Retry",
                        icon = Icons.Filled.Refresh,
                        onClick = { viewModel.retryLast() },
                        modifier = Modifier.weight(1f)
                    )
                    OutlineButton(
                        text = "Dismiss",
                        onClick = { viewModel.clearError() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // ---- Not-ready state ----
            if (provider == null || !keyConfigured || (isLocalModel && !localReady)) {
                Spacer(Modifier.height(8.dp))
                InfoBanner(
                    text = when {
                        provider == null ->
                            "This model is not available. Pick another model above."
                        isLocalModel && !localAiEnabled ->
                            "Local AI is turned off. Enable it in AI Model Settings."
                        isLocalModel ->
                            "Download ${ModelCatalog.byId(settings.selectedModelId)?.name ?: "this model"} " +
                                "in AI Model Settings to chat on-device — it works offline once downloaded."
                        else ->
                            "Add your ${provider.displayName} API key in AI Model Settings " +
                                "to start chatting — nothing here is simulated."
                    },
                    icon = Icons.Filled.Warning
                )
                Spacer(Modifier.height(8.dp))
                OutlineButton(
                    text = "Go to AI Model Settings",
                    icon = Icons.Filled.Tune,
                    onClick = { navController.navigate(AgentXRoutes.MODELS) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // ---- Composer ----
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AgentXTextField(
                value = draft,
                onValueChange = { draft = it },
                label = when {
                    selectedAgent == null -> "Pick an agent first"
                    isLocalModel && !localReady -> "Download the model to chat"
                    !keyConfigured -> "Add your API key to chat"
                    else -> "Message ${selectedAgent!!.name}"
                },
                singleLine = false,
                maxLines = 4,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            if (viewModel.isStreaming) {
                androidx.compose.material3.IconButton(
                    onClick = { viewModel.stopGenerating() },
                    modifier = Modifier.size(52.dp)
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.Stop,
                        contentDescription = "Stop generating",
                        tint = palette.danger,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                androidx.compose.material3.IconButton(
                    onClick = {
                        viewModel.sendMessage(draft)
                        draft = ""
                    },
                    enabled = canSend && draft.isNotBlank(),
                    modifier = Modifier.size(52.dp)
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.Send,
                        contentDescription = "Send",
                        tint = if (canSend && draft.isNotBlank()) palette.violetSoft else palette.muted,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(text = "Clear this chat?", color = palette.text) },
            text = {
                Text(
                    text = "All messages with ${selectedAgent?.name ?: "this agent"} will be deleted.",
                    color = palette.muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearChat()
                    showClearDialog = false
                }) {
                    Text(text = "Clear", color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(text = "Cancel", color = palette.text)
                }
            }
        )
    }
}

/** One chat bubble: user on the right (violet), agent on the left (glass). */
@Composable
private fun ChatBubble(
    message: ChatMessage,
    showRegenerate: Boolean,
    onCopy: () -> Unit,
    onRegenerate: () -> Unit
) {
    val palette = LocalPalette.current
    val isUser = message.role == ChatRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(modifier = Modifier.fillMaxWidth(0.85f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = if (isUser) palette.violet.copy(alpha = 0.25f)
                        else palette.surface2,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(12.dp)
            ) {
                Text(
                    text = message.content.ifBlank { "…" },
                    style = AgentXType.body,
                    color = palette.text
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
            ) {
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy message",
                        tint = palette.muted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (showRegenerate) {
                    IconButton(
                        onClick = onRegenerate,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Regenerate reply",
                            tint = palette.muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
