package com.gyan.agentx.features.integrations

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.integrations.IntegrationCatalog
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.SectionHeader
import com.gyan.agentx.ui.components.ToggleSettingRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class IntegrationsViewModel @Inject constructor(
    val settingsRepository: SettingsRepository,
    private val eventLogger: EventLogger
) : ViewModel() {
    fun setEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setIntegrationEnabled(id, enabled)
            eventLogger.log("Integration toggled", "$id=${if (enabled) "on" else "off"}")
        }
    }
}

/**
 * Integrations — toggles persist in DataStore for real.
 * Connection flows land in Phase 8 (Supabase) and later phases.
 */
@Composable
fun IntegrationsScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: IntegrationsViewModel = hiltViewModel()
    val settings by viewModel.settingsRepository.settings.collectAsState(
        initial = com.gyan.agentx.domain.model.AppSettings()
    )

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Integrations") }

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
                title = "Integrations",
                subtitle = "Connect the tools your agents work with."
            )
        }
        item {
            InfoBanner(
                text = "Toggling an integration saves your preference on this device. " +
                    "The actual connection flow arrives with its phase — Supabase in Phase 8."
            )
        }
        items(IntegrationCatalog.integrations) { integration ->
            GlassCard {
                ToggleSettingRow(
                    icon = Icons.Filled.Extension,
                    title = integration.name,
                    subtitle = "${integration.description} Connect in ${integration.connectPhase}.",
                    checked = settings.integrationToggles[integration.id] ?: false,
                    onCheckedChange = { viewModel.setEnabled(integration.id, it) }
                )
                androidx.compose.material3.Text(
                    text = integration.category,
                    style = AgentXType.tiny,
                    color = palette.violetSoft,
                    modifier = Modifier.padding(start = 38.dp, top = 2.dp)
                )
            }
        }
    }
}
