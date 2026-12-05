package com.gyan.agentx.features.agents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.ai.ModelCatalog
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.repository.AgentRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class AgentsViewModel @Inject constructor(
    private val agentRepository: AgentRepository,
    private val eventLogger: EventLogger
) : ViewModel() {

    val agents: StateFlow<List<Agent>> = agentRepository.agents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun duplicate(agent: Agent) {
        viewModelScope.launch {
            runCatching { agentRepository.duplicate(agent) }
                .onSuccess { eventLogger.log("Agent duplicated", agent.name) }
        }
    }

    fun delete(agent: Agent) {
        viewModelScope.launch {
            runCatching { agentRepository.deleteById(agent.id) }
                .onSuccess { eventLogger.log("Agent deleted", agent.name) }
        }
    }
}

/** My Agents — the real list from Room. Tap opens configuration; the menu offers Edit / Duplicate / Delete. */
@Composable
fun AgentsScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: AgentsViewModel = hiltViewModel()
    val agents by viewModel.agents.collectAsState()
    var agentToDelete by mutableStateOf<Agent?>(null)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened My Agents") }

    if (agentToDelete != null) {
        val target = agentToDelete!!
        AlertDialog(
            onDismissRequest = { agentToDelete = null },
            title = { Text(text = "Delete agent?", color = palette.text) },
            text = {
                Text(
                    text = "“${target.name}” will be deleted permanently, along with its chat history.",
                    color = palette.text
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target)
                    agentToDelete = null
                }) {
                    Text(text = "Delete", color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { agentToDelete = null }) {
                    Text(text = "Cancel", color = palette.text)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(20.dp)
    ) {
        SectionHeader(
            title = "My Agents",
            subtitle = "Agents you create live here."
        )
        Spacer(Modifier.height(16.dp))
        if (agents.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.SmartToy,
                title = "No agents yet",
                body = "Create your first agent — give it a role, instructions and a model.",
                actionLabel = "Create Agent",
                onAction = { navController.navigate(AgentXRoutes.CREATE_AGENT) }
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(agents, key = { it.id }) { agent ->
                    AgentRow(
                        agent = agent,
                        onOpen = { navController.navigate(AgentXRoutes.agentConfigRoute(agent.id)) },
                        onEdit = { navController.navigate(AgentXRoutes.agentConfigRoute(agent.id)) },
                        onDuplicate = { viewModel.duplicate(agent) },
                        onDelete = { agentToDelete = agent }
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = "Create Agent",
            icon = Icons.Filled.Add,
            onClick = { navController.navigate(AgentXRoutes.CREATE_AGENT) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AgentRow(
    agent: Agent,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalPalette.current
    var menuExpanded by mutableStateOf(false)
    val modelName = ModelCatalog.byId(agent.modelId)?.name ?: agent.modelId
    val updated = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        .format(Date(agent.updatedAt))

    GlassCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Filled.SmartToy,
                contentDescription = null,
                tint = palette.violetSoft,
                modifier = Modifier.size(28.dp).padding(top = 2.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = agent.name, style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${agent.role.displayName}  |  $modelName",
                    style = AgentXType.body,
                    color = palette.muted
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Updated $updated",
                    style = AgentXType.caption,
                    color = palette.muted
                )
                if (agent.tools.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${agent.tools.size} tool${if (agent.tools.size == 1) "" else "s"} enabled",
                        style = AgentXType.caption,
                        color = palette.muted
                    )
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Agent options",
                        tint = palette.text
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(text = "Edit", color = palette.text) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Edit, contentDescription = null, tint = palette.text)
                        },
                        onClick = { menuExpanded = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text(text = "Duplicate", color = palette.text) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.ContentCopy, contentDescription = null, tint = palette.text)
                        },
                        onClick = { menuExpanded = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = { Text(text = "Delete", color = palette.danger) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Delete, contentDescription = null, tint = palette.danger)
                        },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}
