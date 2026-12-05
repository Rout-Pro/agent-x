package com.gyan.agentx.features.agents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader

/** My Agents — Phase 1 shows the real empty state (Room storage lands in Phase 2). */
@Composable
fun AgentsScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened My Agents") }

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
        InfoBanner(
            text = "Agent storage (Room database) arrives in Phase 2. " +
                "You can already design an agent on the next screen."
        )
        Spacer(Modifier.height(16.dp))
        EmptyState(
            icon = Icons.Filled.SmartToy,
            title = "No agents yet",
            body = "Create your first agent — give it a role, instructions and a model.",
            actionLabel = "Create Agent",
            onAction = { navController.navigate(AgentXRoutes.CREATE_AGENT) }
        )
        Spacer(Modifier.weight(1f))
        PrimaryButton(
            text = "Create Agent",
            icon = Icons.Filled.Add,
            onClick = { navController.navigate(AgentXRoutes.CREATE_AGENT) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
