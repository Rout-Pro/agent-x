package com.gyan.agentx.features.workflows

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.agents.AgentTools
import com.gyan.agentx.agents.orchestration.OrchestrationEngine
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.AppSettings
import com.gyan.agentx.domain.model.FailureAction
import com.gyan.agentx.domain.model.FailureDecision
import com.gyan.agentx.domain.model.NodeType
import com.gyan.agentx.domain.model.RunStatus
import com.gyan.agentx.domain.model.SavedWorkflow
import com.gyan.agentx.domain.model.SavedWorkflowNode
import com.gyan.agentx.domain.model.StepStatus
import com.gyan.agentx.domain.model.ToolApprovalRequest
import com.gyan.agentx.domain.model.WorkflowRun
import com.gyan.agentx.domain.model.WorkflowStep
import com.gyan.agentx.domain.repository.AgentRepository
import com.gyan.agentx.domain.repository.WorkflowRepository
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
class WorkflowBuilderViewModel @Inject constructor(
    private val workflowRepository: WorkflowRepository,
    private val agentRepository: AgentRepository,
    private val settingsRepository: SettingsRepository,
    private val engine: OrchestrationEngine,
    private val eventLogger: EventLogger
) : ViewModel() {

    val workflows: StateFlow<List<SavedWorkflow>> = workflowRepository.workflows
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val agents: StateFlow<List<Agent>> = agentRepository.agents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _selectedWorkflowId = MutableStateFlow<String?>(null)
    val selectedWorkflowId: StateFlow<String?> = _selectedWorkflowId.asStateFlow()

    val nodes: StateFlow<List<SavedWorkflowNode>> = _selectedWorkflowId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else workflowRepository.nodesForWorkflow(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val workflowRuns: StateFlow<List<WorkflowRun>> = _selectedWorkflowId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else workflowRepository.runsForWorkflow(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedRunId = MutableStateFlow<String?>(null)
    val selectedRunId: StateFlow<String?> = _selectedRunId.asStateFlow()

    val selectedSteps: StateFlow<List<WorkflowStep>> = _selectedRunId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else workflowRepository.stepsForRun(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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

    fun selectWorkflow(id: String?) {
        _selectedWorkflowId.value = id
        _selectedRunId.value = null
    }

    fun selectRun(id: String?) {
        _selectedRunId.value = id
    }

    fun createWorkflow(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = workflowRepository.createWorkflow(name.trim())
            _selectedWorkflowId.value = id
            eventLogger.log("Workflow created", name.trim())
        }
    }

    fun renameWorkflow(id: String, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            workflowRepository.renameWorkflow(id, name.trim())
            eventLogger.log("Workflow renamed", name.trim())
        }
    }

    fun deleteWorkflow(id: String) {
        viewModelScope.launch {
            if (_selectedWorkflowId.value == id) _selectedWorkflowId.value = null
            workflowRepository.deleteWorkflowById(id)
            eventLogger.log("Workflow deleted")
        }
    }

    fun addNode(type: NodeType) {
        val workflowId = _selectedWorkflowId.value ?: return
        viewModelScope.launch {
            workflowRepository.addNode(workflowId, type)
            eventLogger.log("Workflow node added", type.displayName)
        }
    }

    fun removeNode(id: String) {
        viewModelScope.launch {
            workflowRepository.deleteNodeById(id)
            eventLogger.log("Workflow node removed")
        }
    }

    fun moveNodeUp(node: SavedWorkflowNode) {
        viewModelScope.launch {
            val list = workflowRepository.getNodesOnce(node.workflowId)
            val index = list.indexOfFirst { it.id == node.id }
            if (index > 0) {
                val above = list[index - 1]
                workflowRepository.updateNode(node.copy(order = above.order))
                workflowRepository.updateNode(above.copy(order = node.order))
            }
        }
    }

    fun moveNodeDown(node: SavedWorkflowNode) {
        viewModelScope.launch {
            val list = workflowRepository.getNodesOnce(node.workflowId)
            val index = list.indexOfFirst { it.id == node.id }
            if (index >= 0 && index < list.size - 1) {
                val below = list[index + 1]
                workflowRepository.updateNode(node.copy(order = below.order))
                workflowRepository.updateNode(below.copy(order = node.order))
            }
        }
    }

    fun setNodeAgent(node: SavedWorkflowNode, agentId: String?) {
        viewModelScope.launch {
            workflowRepository.updateNode(node.copy(agentId = agentId))
        }
    }

    fun runWorkflow(goal: String) {
        val workflowId = _selectedWorkflowId.value ?: return
        if (goal.isBlank()) {
            _message.value = "Describe what the workflow should do first."
            return
        }
        if (nodes.value.isEmpty()) {
            _message.value = "Add at least one step first."
            return
        }
        if (runJob?.isActive == true) return
        viewModelScope.launch {
            val workflow = workflows.value.firstOrNull { it.id == workflowId } ?: return@launch
            val nodeList = workflowRepository.getNodesOnce(workflowId)
            val runId = workflowRepository.createRun(workflow, nodeList, goal.trim())
            _selectedRunId.value = runId
            _activeRunId.value = runId
            eventLogger.log("Workflow run started", workflow.name)
            runJob = viewModelScope.launch {
                try {
                    engine.runWorkflow(
                        runId, goal.trim(), ::requestToolApproval, ::requestFailureDecision
                    )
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
    }

    fun resumeRun(run: WorkflowRun) {
        _selectedRunId.value = run.id
        if (runJob?.isActive == true) return
        _activeRunId.value = run.id
        runJob = viewModelScope.launch {
            try {
                engine.resumeWorkflow(
                    run.id, run.goal, ::requestToolApproval, ::requestFailureDecision
                )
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
 * Workflow Builder — Phase 6: LIVE. Workflows persist in Room; the canvas
 * edits the saved graph directly. Run executes nodes in order — Trigger
 * starts it, agent nodes run real provider calls, Output presents the
 * accumulated result. Live per-node status, Cancel, retry and run history.
 */
@Composable
fun WorkflowBuilderScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: WorkflowBuilderViewModel = hiltViewModel()
    val workflows by viewModel.workflows.collectAsState()
    val agents by viewModel.agents.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val selectedWorkflowId by viewModel.selectedWorkflowId.collectAsState()
    val nodes by viewModel.nodes.collectAsState()
    val workflowRuns by viewModel.workflowRuns.collectAsState()
    val selectedRunId by viewModel.selectedRunId.collectAsState()
    val selectedSteps by viewModel.selectedSteps.collectAsState()
    val toolApproval by viewModel.toolApproval.collectAsState()
    val failureDecision by viewModel.failureDecision.collectAsState()
    val message by viewModel.message.collectAsState()
    val activeRunId by viewModel.activeRunId.collectAsState()

    var goal by remember { mutableStateOf("") }
    var goalError by remember { mutableStateOf<String?>(null) }
    var newWorkflowDialog by remember { mutableStateOf(false) }
    var newWorkflowName by remember { mutableStateOf("") }
    var renameDialog by remember { mutableStateOf(false) }
    var renameName by remember { mutableStateOf("") }
    var deleteWorkflowConfirm by remember { mutableStateOf(false) }
    var expandedStepIds by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Workflow Builder") }

    val anyKeyConfigured = settings.geminiApiKey.isNotBlank() ||
        settings.openAiApiKey.isNotBlank()
    val selectedWorkflow = workflows.firstOrNull { it.id == selectedWorkflowId }
    val activeRun = workflowRuns.firstOrNull { it.id == activeRunId }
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
                title = "Workflow Builder",
                subtitle = "Chain agents into a pipeline. Changes save automatically."
            )
        }
        if (!anyKeyConfigured) {
            item {
                InfoBanner(
                    text = "No provider key saved yet. Add your Gemini or OpenAI-compatible " +
                        "API key to run workflows — nothing here is simulated.",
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
        // ---- Workflow picker ----
        item {
            Text(text = "Your workflows", style = AgentXType.subtitle, color = palette.text)
        }
        if (workflows.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.AccountTree,
                    title = "No workflows yet",
                    body = "Create a workflow, add steps, assign agents and run it.",
                    actionLabel = "New Workflow",
                    onAction = { newWorkflowDialog = true }
                )
            }
        } else {
            items(workflows, key = { it.id }) { workflow ->
                val selected = workflow.id == selectedWorkflowId
                GlassCard(
                    onClick = {
                        viewModel.selectWorkflow(if (selected) null else workflow.id)
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = workflow.name,
                                style = AgentXType.body,
                                color = palette.text
                            )
                            Text(
                                text = "Updated ${formatTime(workflow.updatedAt)}",
                                style = AgentXType.caption,
                                color = palette.muted
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = palette.violetSoft,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            item {
                OutlineButton(
                    text = "New Workflow",
                    icon = Icons.Filled.Add,
                    onClick = { newWorkflowDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        // ---- Builder for the selected workflow ----
        if (selectedWorkflow != null) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = selectedWorkflow.name,
                        style = AgentXType.title,
                        color = palette.text,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        renameName = selectedWorkflow.name
                        renameDialog = true
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Rename workflow",
                            tint = palette.muted
                        )
                    }
                    IconButton(onClick = { deleteWorkflowConfirm = true }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete workflow",
                            tint = palette.danger
                        )
                    }
                }
            }
            item {
                Text(text = "Add a step", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NodeType.values().forEach { type ->
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.addNode(type) },
                            label = { Text(text = type.displayName, color = palette.text) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = palette.violetSoft,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = palette.surface2,
                                labelColor = palette.text
                            )
                        )
                    }
                }
            }
            if (nodes.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.AccountTree,
                        title = "Empty canvas",
                        body = "Tap a step above to start building. Steps run top to bottom."
                    )
                }
            } else {
                items(nodes, key = { it.id }) { node ->
                    NodeCard(
                        node = node,
                        agents = agents,
                        isLast = node.id == nodes.lastOrNull()?.id,
                        onMoveUp = { viewModel.moveNodeUp(node) },
                        onMoveDown = { viewModel.moveNodeDown(node) },
                        onRemove = { viewModel.removeNode(node.id) },
                        onAssignAgent = { agentId -> viewModel.setNodeAgent(node, agentId) }
                    )
                }
                item {
                    AgentXTextField(
                        value = goal,
                        onValueChange = { goal = it; goalError = null },
                        label = "What should this workflow do?",
                        isError = goalError != null,
                        supportingText = goalError,
                        singleLine = false,
                        maxLines = 3
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isRunning) {
                            OutlineButton(
                                text = "Cancel Run",
                                icon = Icons.Filled.Stop,
                                onClick = { viewModel.cancelRun() },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            PrimaryButton(
                                text = "Run Workflow",
                                icon = Icons.Filled.PlayArrow,
                                onClick = {
                                    if (goal.isBlank()) {
                                        goalError = "Describe what the workflow should do first."
                                    } else {
                                        viewModel.runWorkflow(goal.trim())
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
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
                                    text = activeRun.workflowName,
                                    style = AgentXType.subtitle,
                                    color = palette.text
                                )
                                Text(
                                    text = "Running — " +
                                        "${selectedSteps.count { it.status == StepStatus.DONE }} of " +
                                        "${selectedSteps.size} nodes done",
                                    style = AgentXType.caption,
                                    color = palette.muted
                                )
                            }
                        }
                    }
                }
            }
            // ---- Run history ----
            if (workflowRuns.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(text = "Run history", style = AgentXType.subtitle, color = palette.text)
                }
                items(workflowRuns, key = { it.id }) { run ->
                    val expanded = selectedRunId == run.id
                    GlassCard {
                        RunHistoryCard(
                            run = run,
                            expanded = expanded,
                            steps = if (expanded) selectedSteps else emptyList(),
                            expandedStepIds = expandedStepIds,
                            isRunning = isRunning,
                            onToggleExpand = {
                                viewModel.selectRun(if (expanded) null else run.id)
                            },
                            onToggleStepExpand = { stepId ->
                                expandedStepIds = if (expandedStepIds.contains(stepId)) {
                                    expandedStepIds - stepId
                                } else {
                                    expandedStepIds + stepId
                                }
                            },
                            onRetry = { viewModel.resumeRun(run) }
                        )
                    }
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

    // ---- New workflow dialog ----
    if (newWorkflowDialog) {
        AlertDialog(
            onDismissRequest = { newWorkflowDialog = false },
            title = { Text(text = "New workflow", color = palette.text, style = AgentXType.subtitle) },
            text = {
                AgentXTextField(
                    value = newWorkflowName,
                    onValueChange = { newWorkflowName = it },
                    label = "Workflow name"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newWorkflowName.isNotBlank()) {
                        viewModel.createWorkflow(newWorkflowName.trim())
                        newWorkflowName = ""
                        newWorkflowDialog = false
                    }
                }) {
                    Text(text = "Create", color = palette.violetSoft)
                }
            },
            dismissButton = {
                TextButton(onClick = { newWorkflowDialog = false }) {
                    Text(text = "Cancel", color = palette.muted)
                }
            },
            containerColor = palette.surface
        )
    }

    // ---- Rename workflow dialog ----
    if (renameDialog && selectedWorkflow != null) {
        AlertDialog(
            onDismissRequest = { renameDialog = false },
            title = { Text(text = "Rename workflow", color = palette.text, style = AgentXType.subtitle) },
            text = {
                AgentXTextField(
                    value = renameName,
                    onValueChange = { renameName = it },
                    label = "Workflow name"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameName.isNotBlank()) {
                        viewModel.renameWorkflow(selectedWorkflow.id, renameName.trim())
                        renameDialog = false
                    }
                }) {
                    Text(text = "Save", color = palette.violetSoft)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameDialog = false }) {
                    Text(text = "Cancel", color = palette.muted)
                }
            },
            containerColor = palette.surface
        )
    }

    // ---- Delete workflow confirm dialog ----
    if (deleteWorkflowConfirm && selectedWorkflow != null) {
        AlertDialog(
            onDismissRequest = { deleteWorkflowConfirm = false },
            title = { Text(text = "Delete this workflow?", color = palette.text) },
            text = {
                Text(
                    text = "“${selectedWorkflow.name}” and its steps will be deleted. " +
                        "Past runs are kept in history.",
                    color = palette.muted
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteWorkflow(selectedWorkflow.id)
                    deleteWorkflowConfirm = false
                }) {
                    Text(text = "Delete", color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteWorkflowConfirm = false }) {
                    Text(text = "Cancel", color = palette.text)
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
}

/** One node card on the canvas, with an agent picker for agent nodes. */
@Composable
private fun NodeCard(
    node: SavedWorkflowNode,
    agents: List<Agent>,
    isLast: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onAssignAgent: (String?) -> Unit
) {
    val palette = LocalPalette.current
    var agentMenuExpanded by remember { mutableStateOf(false) }
    val isAgentNode = node.type == NodeType.RESEARCH ||
        node.type == NodeType.ANALYST ||
        node.type == NodeType.WRITER
    val assignedAgent = agents.firstOrNull { it.id == node.agentId }

    Column {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = node.label, style = AgentXType.body, color = palette.text)
                    Text(
                        text = node.type.displayName,
                        style = AgentXType.caption,
                        color = palette.muted
                    )
                    if (isAgentNode) {
                        Spacer(Modifier.height(8.dp))
                        Box {
                            OutlineButton(
                                text = assignedAgent?.name ?: "Assign agent",
                                icon = Icons.Filled.SmartToy,
                                onClick = { agentMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                            DropdownMenu(
                                expanded = agentMenuExpanded,
                                onDismissRequest = { agentMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(text = "No agent", color = palette.text) },
                                    onClick = {
                                        onAssignAgent(null)
                                        agentMenuExpanded = false
                                    }
                                )
                                agents.forEach { agent ->
                                    DropdownMenuItem(
                                        text = { Text(text = agent.name, color = palette.text) },
                                        onClick = {
                                            onAssignAgent(agent.id)
                                            agentMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (assignedAgent == null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "No agent assigned — this step will fail until one is picked.",
                                style = AgentXType.caption,
                                color = palette.warning
                            )
                        }
                    }
                }
                Column {
                    IconButton(onClick = onMoveUp) {
                        Icon(
                            imageVector = Icons.Filled.ArrowUpward,
                            contentDescription = "Move up",
                            tint = palette.muted
                        )
                    }
                    IconButton(onClick = onMoveDown) {
                        Icon(
                            imageVector = Icons.Filled.ArrowDownward,
                            contentDescription = "Move down",
                            tint = palette.muted
                        )
                    }
                    IconButton(onClick = onRemove) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Remove step",
                            tint = palette.danger
                        )
                    }
                }
            }
        }
        if (!isLast) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowDownward,
                    contentDescription = null,
                    tint = palette.violetSoft,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/** One past run in the history list, expandable to its node steps. */
@Composable
private fun RunHistoryCard(
    run: WorkflowRun,
    expanded: Boolean,
    steps: List<WorkflowStep>,
    expandedStepIds: Set<String>,
    isRunning: Boolean,
    onToggleExpand: () -> Unit,
    onToggleStepExpand: (String) -> Unit,
    onRetry: () -> Unit
) {
    val palette = LocalPalette.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = run.goal, style = AgentXType.body, color = palette.text)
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
            IconButton(onClick = onToggleExpand) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = palette.muted
                )
            }
        }
        if (expanded) {
            Spacer(Modifier.height(12.dp))
            steps.forEach { step ->
                WorkflowStepRow(
                    step = step,
                    expanded = expandedStepIds.contains(step.id),
                    onToggleExpand = { onToggleStepExpand(step.id) }
                )
                Spacer(Modifier.height(8.dp))
            }
            if (run.status == RunStatus.FAILED && !isRunning) {
                val failedStep = steps.firstOrNull { it.status == StepStatus.FAILED }
                if (failedStep != null && failedStep.attempts < 3) {
                    OutlineButton(
                        text = "Retry failed step",
                        icon = Icons.Filled.Refresh,
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/** One node step row inside an expanded run. */
@Composable
private fun WorkflowStepRow(
    step: WorkflowStep,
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
                Text(text = step.nodeLabel, style = AgentXType.body, color = palette.text)
                Text(
                    text = "${step.nodeType.displayName} · ${step.status.displayName}" +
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
