package com.gyan.agentx.features.agents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Tune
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
import com.gyan.agentx.ui.components.SectionHeader

/**
 * Agent Configuration — with no agents stored yet (Phase 2), this honestly
 * shows the empty state and explains what configuration will offer.
 */
@Composable
fun AgentConfigScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Agent Configuration") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(20.dp)
    ) {
        SectionHeader(
            title = "Agent Configuration",
            subtitle = "Fine-tune model, tools and knowledge per agent."
        )
        Spacer(Modifier.height(16.dp))
        InfoBanner(
            text = "Configuration needs a saved agent first. " +
                "Agent storage arrives in Phase 2 (Room database). " +
                "You will be able to change the model, tool permissions and " +
                "knowledge access for each agent here."
        )
        Spacer(Modifier.height(16.dp))
        EmptyState(
            icon = Icons.Filled.Tune,
            title = "No agent to configure",
            body = "Create an agent first, then come back to tune it.",
            actionLabel = "Create Agent",
            onAction = { navController.navigate(AgentXRoutes.CREATE_AGENT) }
        )
        Spacer(Modifier.weight(1f))
        androidx.compose.material3.OutlinedButton(
            onClick = { navController.navigate(AgentXRoutes.CREATE_AGENT) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = palette.text
            )
            Spacer(Modifier.width(8.dp))
            androidx.compose.material3.Text(text = "Create Agent", color = palette.text)
        }
    }
}
