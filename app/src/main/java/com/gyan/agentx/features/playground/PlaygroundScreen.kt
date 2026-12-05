package com.gyan.agentx.features.playground

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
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
import com.gyan.agentx.ai.ModelCatalog
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaygroundViewModel @Inject constructor(
    val settingsRepository: SettingsRepository
) : ViewModel() {
    /** Model chips are real: picking one persists the choice in DataStore. */
    fun selectModel(modelId: String) {
        viewModelScope.launch { settingsRepository.setSelectedModelId(modelId) }
    }
}

/**
 * Agent Chat Playground — HONEST Phase 1 state: no provider is connected,
 * so the composer is disabled and no reply is faked. Real chat lands in Phase 4.
 */
@Composable
fun PlaygroundScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: PlaygroundViewModel = hiltViewModel()
    val settings by viewModel.settingsRepository.settings.collectAsState(initial = com.gyan.agentx.domain.model.AppSettings())
    var draft by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Chat Playground") }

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
        Spacer(Modifier.height(16.dp))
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
        Spacer(Modifier.height(16.dp))
        InfoBanner(
            text = "No AI provider is connected yet. Connect Gemini in Phase 3 " +
                "to start chatting — nothing here is simulated."
        )
        Spacer(Modifier.height(16.dp))
        EmptyState(
            icon = Icons.Filled.ChatBubbleOutline,
            title = "No conversation yet",
            body = "Once a provider is connected, your chat with the selected model will appear here."
        )
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AgentXTextField(
                value = draft,
                onValueChange = { draft = it },
                label = "Message (disabled until Phase 3)",
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            androidx.compose.material3.IconButton(
                onClick = { },
                enabled = false,
                modifier = Modifier.size(52.dp)
            ) {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.Send,
                    contentDescription = "Send (disabled)",
                    tint = palette.muted
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlineButton(
            text = "Go to AI Model Settings",
            icon = Icons.Filled.Tune,
            onClick = { navController.navigate(AgentXRoutes.MODELS) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
