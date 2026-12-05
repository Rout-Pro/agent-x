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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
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
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.domain.model.NodeType
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader
import com.gyan.agentx.workflows.WorkflowEditor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class WorkflowBuilderViewModel @Inject constructor(
    private val eventLogger: EventLogger
) : ViewModel() {
    private val editor = WorkflowEditor()
    val nodes: StateFlow<List<com.gyan.agentx.domain.model.WorkflowNode>> = editor.nodes

    fun addNode(type: NodeType) {
        editor.addNode(type)
        eventLogger.log("Workflow node added", type.displayName)
    }

    fun removeNode(id: String) {
        editor.removeNode(id)
        eventLogger.log("Workflow node removed")
    }

    fun moveUp(id: String) = editor.moveUp(id)
    fun moveDown(id: String) = editor.moveDown(id)
    fun clear() {
        editor.clear()
        eventLogger.log("Workflow cleared")
    }
}

/**
 * Workflow Builder — visual canvas shell. Adding, removing and reordering
 * nodes works for real in memory. Execution lands in Phase 6.
 */
@Composable
fun WorkflowBuilderScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: WorkflowBuilderViewModel = hiltViewModel()
    val nodes by viewModel.nodes.collectAsState()
    var runMessage by mutableStateOf<String?>(null)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Workflow Builder") }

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
                subtitle = "Chain agents into a pipeline. Execution arrives in Phase 6."
            )
        }
        item {
            Text(text = "Add a step", style = AgentXType.subtitle, color = palette.text)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NodeType.values().forEach { type ->
                    androidx.compose.material3.FilterChip(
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
                        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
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
            items(nodes) { node ->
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
                            }
                            IconButton(onClick = { viewModel.moveUp(node.id) }) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowUpward,
                                    contentDescription = "Move up",
                                    tint = palette.muted
                                )
                            }
                            IconButton(onClick = { viewModel.moveDown(node.id) }) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowDownward,
                                    contentDescription = "Move down",
                                    tint = palette.muted
                                )
                            }
                            IconButton(onClick = { viewModel.removeNode(node.id) }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Remove step",
                                    tint = palette.danger
                                )
                            }
                        }
                    }
                    if (node.id != nodes.lastOrNull()?.id) {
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
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = "Run Workflow",
                        icon = Icons.Filled.PlayArrow,
                        onClick = {
                            runMessage = "Workflow execution arrives in Phase 6. " +
                                "Your ${nodes.size} steps are saved on this canvas for now."
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlineButton(
                        text = "Clear",
                        onClick = { viewModel.clear() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (runMessage != null) {
                item { InfoBanner(text = runMessage!!) }
            }
        }
    }
}
