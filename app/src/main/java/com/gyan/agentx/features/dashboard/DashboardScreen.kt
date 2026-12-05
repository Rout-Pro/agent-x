package com.gyan.agentx.features.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.data.repository.EventLogRepository
import com.gyan.agentx.domain.model.DashboardStats
import com.gyan.agentx.domain.usecase.GetDashboardStatsUseCase
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.SectionHeader
import com.gyan.agentx.ui.components.StatCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    getStats: GetDashboardStatsUseCase,
    eventLogRepository: EventLogRepository
) : ViewModel() {
    val stats: StateFlow<DashboardStats> = getStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardStats())

    val recentEvents: Flow<List<com.gyan.agentx.domain.model.LogEvent>> =
        eventLogRepository.events.map { it.take(3) }
}

/** Main Dashboard: greeting, real counts, quick actions, recent activity. */
@Composable
fun DashboardScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: DashboardViewModel = hiltViewModel()
    val stats by viewModel.stats.collectAsState()
    val settings by mainViewModel.settings.collectAsState()
    val recentEvents by viewModel.recentEvents.collectAsState(initial = emptyList())

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Dashboard") }

    val actions = listOf(
        Triple("My Agents", Icons.Filled.SmartToy, AgentXRoutes.AGENTS),
        Triple("Create Agent", Icons.Filled.Add, AgentXRoutes.CREATE_AGENT),
        Triple("Agent Config", Icons.Filled.Tune, AgentXRoutes.AGENT_CONFIG),
        Triple("Chat Playground", Icons.Filled.PlayArrow, AgentXRoutes.PLAYGROUND),
        Triple("Task Center", Icons.Filled.Task, AgentXRoutes.TASKS),
        Triple("Workflows", Icons.Filled.AccountTree, AgentXRoutes.WORKFLOW),
        Triple("AI Models", Icons.Filled.ModelTraining, AgentXRoutes.MODELS),
        Triple("Knowledge Base", Icons.Filled.Folder, AgentXRoutes.KNOWLEDGE),
        Triple("Integrations", Icons.Filled.Extension, AgentXRoutes.INTEGRATIONS),
        Triple("Activity Logs", Icons.Filled.ReceiptLong, AgentXRoutes.LOGS),
        Triple("App Settings", Icons.Filled.Settings, AgentXRoutes.SETTINGS)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 20.dp)
    ) {
        item {
            val name = settings.userName.ifBlank { "Guest" }
            Text(text = "Namaste, $name", style = AgentXType.display, color = palette.text)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Your agents are ready when you are.",
                style = AgentXType.body,
                color = palette.muted
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    value = stats.agentCount.toString(),
                    label = "Agents",
                    icon = Icons.Filled.SmartToy,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    value = stats.taskCount.toString(),
                    label = "Tasks",
                    icon = Icons.Filled.Task,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    value = stats.workflowCount.toString(),
                    label = "Workflows",
                    icon = Icons.Filled.AccountTree,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            SectionHeader(title = "Quick actions", subtitle = "Everything in AGENT X, one tap away.")
        }
        item {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.height(400.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                userScrollEnabled = false
            ) {
                items(actions) { (label, icon, route) ->
                    QuickActionTile(label = label, icon = icon) {
                        navController.navigate(route)
                    }
                }
            }
        }
        item {
            SectionHeader(title = "Recent activity", subtitle = "Real events from this device.")
        }
        if (recentEvents.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.ReceiptLong,
                    title = "No activity yet",
                    body = "Open screens and change settings — events will show up here."
                )
            }
        } else {
            items(recentEvents) { event ->
                GlassCard {
                    Text(text = event.action, style = AgentXType.body, color = palette.text)
                    if (event.detail.isNotBlank()) {
                        Text(text = event.detail, style = AgentXType.caption, color = palette.muted)
                    }
                    Text(
                        text = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                            .format(Date(event.timestamp)),
                        style = AgentXType.tiny,
                        color = palette.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(label: String, icon: ImageVector, onClick: () -> Unit) {
    val palette = LocalPalette.current
    GlassCard(onClick = onClick, modifier = Modifier.height(92.dp)) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = palette.violetSoft, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                style = AgentXType.tiny,
                color = palette.text,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
