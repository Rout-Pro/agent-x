package com.gyan.agentx.features.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Task
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class TaskCenterViewModel @Inject constructor(
    private val eventLogger: EventLogger
) : ViewModel() {
    private val _dialogOpen = MutableStateFlow(false)
    val dialogOpen: StateFlow<Boolean> = _dialogOpen.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun openDialog() = _dialogOpen.update { true }
    fun closeDialog() = _dialogOpen.update { false }

    /** Validates the title. Execution lands in Phase 5 — nothing is queued yet. */
    fun createTask(title: String) {
        if (title.isBlank()) return
        _dialogOpen.update { false }
        _message.update {
            "Task \"$title\" is valid, but task execution arrives in Phase 5 " +
                "(orchestration engine). Nothing was queued yet."
        }
        eventLogger.log("Task draft created", title.trim())
    }

    fun dismissMessage() = _message.update { null }
}

/**
 * Task Center — empty state + task model UI. Task execution lands in Phase 5.
 * The "New task" dialog validates input for real and explains the honest state.
 */
@Composable
fun TaskCenterScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: TaskCenterViewModel = hiltViewModel()
    val dialogOpen by viewModel.dialogOpen.collectAsState()
    val message by viewModel.message.collectAsState()
    var title by mutableStateOf("")
    var titleError by mutableStateOf<String?>(null)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Task Center") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(20.dp)
    ) {
        SectionHeader(
            title = "Task Center",
            subtitle = "Tasks your agents run, with live status."
        )
        Spacer(Modifier.height(16.dp))
        GlassCard {
            Text(text = "How tasks work", style = AgentXType.subtitle, color = palette.text)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "A task goes through four states: Pending, Running, Done or Failed. " +
                    "In Phase 5 the orchestration engine will run tasks through " +
                    "Research, Analyst and Writer agents in sequence.",
                style = AgentXType.body,
                color = palette.muted
            )
        }
        Spacer(Modifier.height(16.dp))
        EmptyState(
            icon = Icons.Filled.Task,
            title = "No tasks yet",
            body = "Create a task and AGENT X will plan it, pick agents and run it — from Phase 5.",
            actionLabel = "New Task",
            onAction = { viewModel.openDialog() }
        )
        if (message != null) {
            Spacer(Modifier.height(8.dp))
            InfoBanner(text = message!!, icon = Icons.Filled.Check)
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton(
            text = "New Task",
            icon = Icons.Filled.Add,
            onClick = { viewModel.openDialog() },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (dialogOpen) {
        AlertDialog(
            onDismissRequest = { viewModel.closeDialog() },
            title = { Text(text = "New task", color = palette.text, style = AgentXType.subtitle) },
            text = {
                Column {
                    AgentXTextField(
                        value = title,
                        onValueChange = { title = it; titleError = null },
                        label = "What should the agents do?",
                        isError = titleError != null,
                        supportingText = titleError
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (title.isBlank()) {
                            titleError = "Describe the task first."
                        } else {
                            viewModel.createTask(title.trim())
                            title = ""
                        }
                    }
                ) {
                    Text(text = "Create", color = palette.violetSoft)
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
}
