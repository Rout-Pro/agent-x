package com.gyan.agentx.features.models

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ModelTraining
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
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
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.ai.ModelCatalog
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.domain.model.ProviderType
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ModelSettingsViewModel @Inject constructor(
    val settingsRepository: SettingsRepository,
    private val eventLogger: EventLogger
) : ViewModel() {

    fun selectModel(modelId: String) {
        viewModelScope.launch {
            settingsRepository.setSelectedModelId(modelId)
            eventLogger.log("Model selected", modelId)
        }
    }
}

/**
 * AI Model Settings — provider list with honest "Not connected — Phase 3" states.
 * Model choice persists in DataStore. Connection test reports the honest state.
 */
@Composable
fun ModelSettingsScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: ModelSettingsViewModel = hiltViewModel()
    val settings by viewModel.settingsRepository.settings.collectAsState(
        initial = com.gyan.agentx.domain.model.AppSettings()
    )
    var testMessage by mutableStateOf<String?>(null)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened AI Model Settings") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 20.dp)
    ) {
        item {
            SectionHeader(
                title = "AI Model Settings",
                subtitle = "Pick the model your agents use. Providers connect in Phase 3."
            )
        }
        item {
            InfoBanner(
                text = "No provider is connected yet. Models are listed with their real " +
                    "free-tier status — paid models are never shown as free.",
                icon = Icons.Filled.CloudOff
            )
        }
        ProviderType.values().forEach { provider ->
            val models = ModelCatalog.modelsFor(provider)
            item {
                GlassCard {
                    Text(
                        text = when (provider) {
                            ProviderType.GEMINI -> "Gemini (Google)"
                            ProviderType.OPENAI_COMPATIBLE -> "OpenAI-compatible"
                            ProviderType.LOCAL -> "Local (on-device)"
                        },
                        style = AgentXType.subtitle,
                        color = palette.text
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when (provider) {
                            ProviderType.GEMINI -> "Cloud models via a secure backend proxy (Phase 3). No API keys in the app."
                            ProviderType.OPENAI_COMPATIBLE -> "Any OpenAI-compatible endpoint. Your key stays on the backend (Phase 3)."
                            ProviderType.LOCAL -> "On-device inference with llama.cpp (Phase 7). Models download on demand."
                        },
                        style = AgentXType.caption,
                        color = palette.muted
                    )
                    Spacer(Modifier.height(10.dp))
                    models.forEach { model ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            RadioButton(
                                selected = settings.selectedModelId == model.id,
                                onClick = { viewModel.selectModel(model.id) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = palette.violet,
                                    unselectedColor = palette.muted
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = model.name, style = AgentXType.body, color = palette.text)
                                Text(
                                    text = model.description,
                                    style = AgentXType.caption,
                                    color = palette.muted
                                )
                                Text(
                                    text = "Context: ${model.contextWindow} | " +
                                        (if (model.isFreeTier) "Free tier available" else "Paid model") +
                                        " | Not connected",
                                    style = AgentXType.tiny,
                                    color = palette.warning
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlineButton(
                        text = "Test connection",
                        icon = Icons.Filled.Refresh,
                        onClick = {
                            testMessage = "This provider is not configured yet — " +
                                "provider setup arrives in Phase 3. No request was sent."
                            mainViewModel.logEvent("Connection test attempted", provider.name)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        if (testMessage != null) {
            item { InfoBanner(text = testMessage!!, icon = Icons.Filled.Check) }
        }
        item {
            GlassCard {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Filled.ModelTraining,
                    contentDescription = null,
                    tint = palette.violetSoft,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Selected model: ${ModelCatalog.byId(settings.selectedModelId)?.name ?: settings.selectedModelId}",
                    style = AgentXType.body,
                    color = palette.text
                )
                Text(
                    text = "Your choice is saved on this device and will be used once the provider connects.",
                    style = AgentXType.caption,
                    color = palette.muted
                )
            }
        }
    }
}
