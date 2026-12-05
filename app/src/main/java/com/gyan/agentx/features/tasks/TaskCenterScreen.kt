package com.gyan.agentx.features.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Task
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.agents.AgentTools
import com.gyan.agentx.agents.orchestration.OrchestrationEngine
import com.gyan.agentx.agents.orchestration.TaskPlanner
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.AppSettings
import com.gyan.agentx.domain.model.FailureAction
import com.gyan.agentx.domain.model.FailureDecision
import com.gyan.agentx.domain.model.RunStatus
import com.gyan.agentx.domain.model.StepStatus
import com.gyan.agentx.domain.model.TaskRun
import com.gyan.agentx.domain.model.TaskStep
import com.gyan.agentx.domain.model.ToolApprovalRequest
import com.gyan.agentx.domain.repository.AgentRepository
import com.gyan.agentx.domain.repository.TaskRunRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class TaskCenterViewModel @Inject constructor(
    private val taskRunRepository: TaskRunRepository,
    private val agentRepository: AgentRepository,
    private val settingsRepository: SettingsRepository,
    private val planner: TaskPlanner,
    private val engine: OrchestrationEngine,
    private val eventLogger: EventLogger
) : ViewModel() {

    val runs: StateFlow<List<TaskRun>> = taskRunRepository.runs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val agents: StateFlow<List<Agent>> = agentRepository.agents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _selectedRunId = MutableStateFlow<String?>(null)
    val selectedRunId: StateFlow<String?> = _selectedRunId.asStateFlow()

    val selectedSteps: StateFlow<List<TaskStep>> = _selectedRunId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else taskRunRepository.stepsForRun(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _dialogOpen = MutableStateFlow(false)
    val dialogOpen: StateFlow<Boolean> = _dialogOpen.asStateFlow()

    private val _chain = MutableStateFlow<List<Agent>>(emptyList())
    val chain: StateFlow<List<Agent>> = _chain.asStateFlow()

    private val _toolApproval = MutableStateFlow<ToolApprovalRequest?>(null)
    val toolApproval: StateFlow<ToolApprovalRequest?> = _toolApproval.asStateFlow()
    private var approvalDeferred: CompletableDeferred<Boolean>? = null

    private val _failureDecision = MutableStateFlow<FailureDecision?>(null)
    val failureDecision: StateFlow<FailureDecision?> = _failureDecision.asStateFlow()
    private var failureDeferred: CompletableDeferred<FailureAction>? = null

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _activeRunId = MutableStateFlow<String?>(null)
    val activeRunId: StateFlow<String?> = _activeRunId.asStateFlow()

    private var runJob: Job? = null

    fun openDialog() {
        _chain.value = emptyList()
        _dialogOpen.value = true
    }

    fun closeDialog() {
        _dialogOpen.value = false
    }

    fun toggleChainAgent(agent: Agent) {
        val current = _chain.value
        _chain.value = if (current.any { it.id == agent.id }) {
            current.filter { it.id != agent.id }
        } else if (current.size >= TaskPlanner.MAX_STEPS) {
            current
        } else {
            current + agent
        }
    }

    fun removeChainAgent(agent: Agent) {
        _chain.value = _chain.value.filter { it.id != agent.id }
    }

    fun suggestChain() {
        _chain.value = planner.suggestChain(agents.value)
    }

    fun selectRun(id: String?) {
        _selectedRunId.value = id
    }

    fun createAndRunTask(goal: String) {
        val error = planner.validate(goal, _chain.value)
        if (error != null) {
            _message.value = error
            return
        }
        viewModelScope.launch {
            val runId = taskRunRepository.createRun(goal.trim(), _chain.value)
            _dialogOpen.value = false
            _chain.value = emptyList()
            _selectedRunId.value = runId
            eventLogger.log("Task run created", goal.trim())
            startEngine(runId)
        }
    }

    fun resumeRun(runId: String) {
        _selectedRunId.value = runId
        startEngine(runId)
    }

    private fun startEngine(runId: String) {
        if (runJob?.isActive == true) return
        _activeRunId.value = runId
        runJob = viewModelScope.launch {
            try {
                engine.runTask(runId, ::requestToolApproval, ::requestFailureDecision)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = "Run failed unexpectedly. Try again."
            } finally {
                _activeRunId.value = null
                _toolApproval.value = null
                _failureDecision.value = null
            }
        }
    }

    fun cancelRun() {
        runJob?.cancel()
    }

    private suspend fun requestToolApproval(request: ToolApprovalRequest): Boolean {
        _toolApproval.value = request
        val deferred = CompletableDeferred<Boolean>()
        approvalDeferred = deferred
        return try {
            deferred.await()
        } finally {
            _toolApproval.value = null
            approvalDeferred = null
        }
    }

    fun answerToolApproval(allowed: Boolean) {
        approvalDeferred?.complete(allowed)
    }

    private suspend fun requestFailureDecision(
        stepLabel: String,
        error: String,
        canRetry: Boolean
    ): FailureAction {
        _failureDecision.value = FailureDecision(stepLabel, error, canRetry)
        val deferred = CompletableDeferred<FailureAction>()
        failureDeferred = deferred
        return try {
            deferred.await()
        } finally {
            _failureDecision.value = null
            failureDeferred = null
        }
    }

    fun answerFailureDecision(action: FailureAction) {
        failureDeferred?.complete(action)
    }

    fun deleteRun(runId: String) {
        viewModelScope.launch {
            if (_selectedRunId.value == runId) _selectedRunId.value = null
            taskRunRepository.deleteRunById(runId)
            eventLogger.log("Task run deleted")
        }
    }

    fun dismissMessage() {
        _message.value = null
    }
}

private fun formatTime(millis: Long): String =
    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(millis))

@Composable
private fun runStatusColor(status: RunStatus): Color {
    val palette = LocalPalette.current
    return when (status) {
        RunStatus.DONE -> palette.success
        RunStatus.FAILED -> palette.danger
        RunStatus.RUNNING -> palette.warning
        RunStatus.PARTIAL -> palette.warning
        RunStatus.CANCELLED -> palette.muted
        RunStatus.PENDING -> palette.muted
    }
}

@Composable
private fun stepStatusIcon(status: StepStatus): androidx.compose.ui.graphics.vector.ImageVector =
    when (status) {
        StepStatus.DONE -> Icons.Filled.CheckCircle
        StepStatus.FAILED -> Icons.Filled.Error
        StepStatus.RUNNING -> Icons.Filled.HourglassEmpty
        StepStatus.PENDING -> Icons.Filled.HourglassEmpty
        StepStatus.CANCELLED -> Icons.Filled.Cancel
        StepStatus.SKIPPED -> Icons.Filled.SkipNext
    }

@Composable
private fun stepStatusColor(status: StepStatus): Color {
    val palette = LocalPalette.current
    return when (status) {
        StepStatus.DONE -> palette.success
        StepStatus.FAILED -> palette.danger
        StepStatus.RUNNING -> palette.warning
        StepStatus.PENDING -> palette.muted
        StepStatus.CANCELLED -> palette.muted
        StepStatus.SKIPPED -> palette.warning
    }
}

/**
 * Task Center — Phase 5: LIVE. Tasks run through a real agent chain
 * (Research → Analyst → Writer), each step a real provider call, with
 * timeouts, retries, cancellation and tool-use approval. Runs persist in
 * Room with their real status — nothing is claimed done unless it ran.
 */
@Composable
fun TaskCenterScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: TaskCenterViewModel = hiltViewModel()
    val runs by viewModel.runs.collectAsState()
    val agents by viewModel.agents.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val selectedRunId by viewModel.selectedRunId.collectAsState()
    val selectedSteps by viewModel.selectedSteps.collectAsState()
    val dialogOpen by viewModel.dialogOpen.collectAsState()
    val chain by viewModel.chain.collectAsState()
    val toolApproval by viewModel.toolApproval.collectAsState()
    val failureDecision by viewModel.failureDecision.collectAsState()
    val message by viewModel.message.collectAsState()
    val activeRunId by viewModel.activeRunId.collectAsState()

    var goal by remember { mutableStateOf("") }
    var goalError by remember { mutableStateOf<String?>(null) }
    var chainError by remember { mutableStateOf<String?>(null) }
    var deleteConfirmId by remember { mutableStateOf<String?>(null) }
    var expandedStepIds by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Task Center") }

    val anyKeyConfigured = settings.geminiApiKey.isNotBlank() ||
        settings.openAiApiKey.isNotBlank()
    val activeRun = runs.firstOrNull { it.id == activeRunId }
    val isRunning = activeRunId != null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 20.dp)
    ) {
        item {
            SectionHeader(
                title = "Task Center",
                subtitle = "Tasks your agents run, with live status."
            )
        }
        if (!anyKeyConfigured) {
            item {
                InfoBanner(
                    text = "No provider key saved yet. Add your Gemini or OpenAI-compatible " +
                        "API key to run tasks — nothing here is simulated.",
                    icon = Icons.Filled.Warning
                )
            }
            item {
                OutlineButton(
                    text = "Go to AI Model Settings",
                    icon = Icons.Filled.Tune,
                    onClick = { navController.navigate(AgentXRoutes.MODELS) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (agents.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.Task,
                    title = "No agents yet",
                    body = "Create an agent first — tasks run through your agents.",
                    actionLabel = "Create an agent",
                    onAction = { navController.navigate(AgentXRoutes.CREATE_AGENT) }
                )
            }
        } else {
            if (activeRun != null) {
                item {
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = palette.warning,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeRun.goal,
                                    style = AgentXType.subtitle,
                                    color = palette.text
                                )
                                Text(
                                    text = "Running — " +
                                        "${selectedSteps.count { it.status == StepStatus.DONE }} of " +
                                        "${selectedSteps.size} steps done",
                                    style = AgentXType.caption,
                                    color = palette.muted
                                )
                            }
                            IconButton(onClick = { viewModel.cancelRun() }) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "Cancel run",
                                    tint = palette.danger
                                )
                            }
                        }
                    }
                }
            }
            if (runs.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Task,
                        title = "No tasks yet",
                        body = "Create a task and AGENT X will plan it, pick agents and run it.",
                        actionLabel = "New Task",
                        onAction = { viewModel.openDialog() }
                    )
                }
            } else {
                items(runs, key = { it.id }) { run ->
                    val expanded = selectedRunId == run.id
                    GlassCard(onClick = {
                        viewModel.selectRun(if (expanded) null else run.id)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = run.goal,
                                    style = AgentXType.body,
                                    color = palette.text
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${run.status.displayName} · ${formatTime(run.createdAt)}",
                                    style = AgentXType.caption,
                                    color = runStatusColor(run.status)
                                )
                                if (run.finalResult != null) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = run.finalResult!!.take(160) +
                                            if (run.finalResult!!.length > 160) "…" else "",
                                        style = AgentXType.caption,
                                        color = palette.muted
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (expanded) Icons.Filled.ExpandLess
                                else Icons.Filled.ExpandMore,
                                contentDescription = null,
                                tint = palette.muted
                            )
                        }
                        if (expanded) {
                            Spacer(Modifier.height(12.dp))
                            selectedSteps.forEach { step ->
                                StepRow(
                                    step = step,
                                    expanded = expandedStepIds.contains(step.id),
                                    onToggleExpand = {
                                        expandedStepIds = if (expandedStepIds.contains(step.id)) {
                                            expandedStepIds - step.id
                                        } else {
                                            expandedStepIds + step.id
                                        }
                                    }
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (run.status == RunStatus.FAILED) {
                                    val failedStep = selectedSteps.firstOrNull {
                                        it.status == StepStatus.FAILED
                                    }
                                    if (failedStep != null &&
                                        failedStep.attempts < 3 && !isRunning
                                    ) {
                                        OutlineButton(
                                            text = "Retry failed step",
                                            icon = Icons.Filled.Refresh,
                                            onClick = { viewModel.resumeRun(run.id) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                OutlineButton(
                                    text = "Delete",
                                    icon = Icons.Filled.Delete,
                                    onClick = { deleteConfirmId = run.id },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
            item {
                PrimaryButton(
                    text = "New Task",
                    icon = Icons.Filled.Add,
                    enabled = !isRunning,
                    onClick = { viewModel.openDialog() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (isRunning) {
                item {
                    Text(
                        text = "A task is already running — cancel it before starting another.",
                        style = AgentXType.caption,
                        color = palette.muted
                    )
                }
            }
        }
        if (message != null) {
            item {
                InfoBanner(text = message!!, icon = Icons.Filled.Warning)
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { viewModel.dismissMessage() }) {
                    Text(text = "Dismiss", color = palette.muted)
                }
            }
        }
    }

    // ---- New task dialog ----
    if (dialogOpen) {
        AlertDialog(
            onDismissRequest = { viewModel.closeDialog() },
            title = { Text(text = "New task", color = palette.text, style = AgentXType.subtitle) },
            text = {
                Column {
                    AgentXTextField(
                        value = goal,
                        onValueChange = { goal = it; goalError = null },
                        label = "What should the agents do?",
                        isError = goalError != null,
                        supportingText = goalError
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Agent chain (tap in order, max ${TaskPlanner.MAX_STEPS})",
                            style = AgentXType.subtitle,
                            color = palette.text,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.suggestChain() }) {
                            Text(text = "Suggest chain", color = palette.violetSoft)
                        }
                    }
                    if (chain.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        chain.forEachIndexed { index, agent ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${index + 1}. ${agent.name} (${agent.role.displayName})",
                                    style = AgentXType.body,
                                    color = palette.text,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.removeChainAgent(agent) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = "Remove from chain",
                                        tint = palette.muted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    agents.forEach { agent ->
                        val inChain = chain.any { it.id == agent.id }
                        val chainFull = chain.size >= TaskPlanner.MAX_STEPS && !inChain
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = inChain,
                                enabled = !chainFull,
                                onCheckedChange = { viewModel.toggleChainAgent(agent) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = agent.name,
                                    style = AgentXType.body,
                                    color = palette.text
                                )
                                Text(
                                    text = "${agent.role.displayName} · ${agent.modelId}",
                                    style = AgentXType.caption,
                                    color = palette.muted
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.SmartToy,
                                contentDescription = null,
                                tint = palette.muted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (chainError != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(text = chainError!!, style = AgentXType.caption, color = palette.danger)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        var valid = true
                        if (goal.isBlank()) {
                            goalError = "Describe the task first."
                            valid = false
                        }
                        if (chain.isEmpty()) {
                            chainError = "Pick at least one agent for the chain."
                            valid = false
                        }
                        if (valid) {
                            viewModel.createAndRunTask(goal.trim())
                            goal = ""
                            goalError = null
                            chainError = null
                        }
                    }
                ) {
                    Text(text = "Run task", color = palette.violetSoft)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.closeDialog() }) {
                    Text(text = "Cancel", color = palette.muted)
                }
            },
            containerColor = palette.surface
        )
    }

    // ---- Tool approval dialog ----
    if (toolApproval != null) {
        val request = toolApproval!!
        AlertDialog(
            onDismissRequest = { viewModel.answerToolApproval(false) },
            title = { Text(text = "Allow tool use?", color = palette.text) },
            text = {
                Text(
                    text = "Agent “${request.agentName}” wants to use " +
                        request.tools.joinToString(", ") { AgentTools.displayName(it) } +
                        " for the step “${request.stepLabel}”. " +
                        "Denying runs the step without the tools — nothing will claim they ran.",
                    color = palette.muted
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.answerToolApproval(true) }) {
                    Text(text = "Allow once", color = palette.violetSoft)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.answerToolApproval(false) }) {
                    Text(text = "Deny", color = palette.text)
                }
            },
            containerColor = palette.surface
        )
    }

    // ---- Failure decision dialog ----
    if (failureDecision != null) {
        val decision = failureDecision!!
        AlertDialog(
            onDismissRequest = {},
            title = { Text(text = "Step failed", color = palette.text) },
            text = {
                Text(
                    text = "“${decision.stepLabel}” failed:\n${decision.error}",
                    color = palette.muted
                )
            },
            confirmButton = {
                if (decision.canRetry) {
                    TextButton(
                        onClick = { viewModel.answerFailureDecision(FailureAction.RETRY) }
                    ) {
                        Text(text = "Retry step", color = palette.violetSoft)
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = { viewModel.answerFailureDecision(FailureAction.SKIP) }
                    ) {
                        Text(text = "Skip step", color = palette.text)
                    }
                    TextButton(
                        onClick = { viewModel.answerFailureDecision(FailureAction.STOP) }
                    ) {
                        Text(text = "Stop run", color = palette.danger)
                    }
                }
            },
            containerColor = palette.surface
        )
    }

    // ---- Delete run confirm dialog ----
    if (deleteConfirmId != null) {
        val run = runs.firstOrNull { it.id == deleteConfirmId }
        AlertDialog(
            onDismissRequest = { deleteConfirmId = null },
            title = { Text(text = "Delete this task run?", color = palette.text) },
            text = {
                Text(
                    text = "“${run?.goal ?: ""}” and its step history will be deleted.",
                    color = palette.muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteRun(deleteConfirmId!!)
                    deleteConfirmId = null
                }) {
                    Text(text = "Delete", color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmId = null }) {
                    Text(text = "Cancel", color = palette.text)
                }
            },
            containerColor = palette.surface
        )
    }
}

/** One step row inside an expanded run: live status, output and real error. */
@Composable
private fun StepRow(
    step: TaskStep,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val palette = LocalPalette.current
    GlassCard(onClick = onToggleExpand) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = stepStatusIcon(step.status),
                contentDescription = null,
                tint = stepStatusColor(step.status),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = step.agentName, style = AgentXType.body, color = palette.text)
                Text(
                    text = "${step.status.displayName}" +
                        (if (step.attempts > 0) " · ${step.attempts} attempt(s)" else ""),
                    style = AgentXType.caption,
                    color = stepStatusColor(step.status)
                )
                if (step.toolsDenied) {
                    Text(
                        text = "Tool use denied — ran without tools.",
                        style = AgentXType.caption,
                        color = palette.warning
                    )
                }
                if (step.error != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = step.error!!, style = AgentXType.caption, color = palette.danger)
                }
                if (step.output != null) {
                    Spacer(Modifier.height(4.dp))
                    val text = if (expanded) step.output!!
                    else step.output!!.take(200) + if (step.output!!.length > 200) "…" else ""
                    Text(text = text, style = AgentXType.caption, color = palette.muted)
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = palette.muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
