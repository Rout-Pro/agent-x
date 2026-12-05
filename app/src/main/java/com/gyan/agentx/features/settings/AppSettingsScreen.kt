package com.gyan.agentx.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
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
import com.gyan.agentx.BuildConfig
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.EventLogRepository
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.integrations.supabase.SupabaseClient
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.SectionHeader
import com.gyan.agentx.ui.components.ToggleSettingRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    val settingsRepository: SettingsRepository,
    private val eventLogRepository: EventLogRepository,
    private val eventLogger: EventLogger,
    private val supabaseClient: SupabaseClient
) : ViewModel() {

    var signOutMessage by mutableStateOf<String?>(null)
        private set

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
            eventLogger.log("Theme changed", mode)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setNotificationsEnabled(enabled)
            eventLogger.log("Notifications toggled", if (enabled) "on" else "off")
        }
    }

    /** Really clears DataStore preferences and the activity log. */
    fun clearAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.clearAll()
            eventLogRepository.clear()
            onDone()
        }
    }

    /** Real Supabase sign-out: clears the session and returns to guest mode. */
    fun signOut() {
        viewModelScope.launch {
            supabaseClient.signOut()
            signOutMessage = "Signed out. You are browsing as a guest now."
            eventLogger.log("Supabase sign-out")
        }
    }
}

/** App Settings — theme, notifications, clear data (real), About. */
@Composable
fun AppSettingsScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: SettingsViewModel = hiltViewModel()
    val settings by viewModel.settingsRepository.settings.collectAsState(
        initial = com.gyan.agentx.domain.model.AppSettings()
    )
    var clearArmed by mutableStateOf(false)
    var clearMessage by mutableStateOf<String?>(null)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened App Settings") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 20.dp)
    ) {
        item {
            SectionHeader(title = "App Settings", subtitle = "Appearance, notifications and data.")
        }
        item {
            GlassCard {
                Text(text = "Account", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(8.dp))
                val signedIn = settings.supabaseAccessToken.isNotBlank() &&
                    settings.supabaseEmail.isNotBlank()
                if (signedIn) {
                    Text(
                        text = "Signed in as ${settings.supabaseEmail}",
                        style = AgentXType.body,
                        color = palette.text
                    )
                    Text(
                        text = "Supabase cloud sync is on. Agents sync from Integrations.",
                        style = AgentXType.caption,
                        color = palette.muted
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlineButton(
                        text = "Sign out",
                        icon = Icons.Filled.Logout,
                        onClick = { viewModel.signOut() },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = "Guest mode — your data stays on this device.",
                        style = AgentXType.body,
                        color = palette.text
                    )
                    Text(
                        text = "Add a Supabase project in Integrations to sign in and sync agents.",
                        style = AgentXType.caption,
                        color = palette.muted
                    )
                }
                if (viewModel.signOutMessage != null) {
                    Spacer(Modifier.height(12.dp))
                    InfoBanner(text = viewModel.signOutMessage!!, icon = Icons.Filled.Info)
                }
            }
        }
        item {
            GlassCard {
                Text(text = "Appearance", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(8.dp))
                listOf("black" to "Pure Black", "dark" to "Midnight Dark").forEach { (mode, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = palette.violet,
                                unselectedColor = palette.muted
                            )
                        )
                        Column {
                            Text(text = label, style = AgentXType.body, color = palette.text)
                            Text(
                                text = if (mode == "black") "True black background" else "Dark navy background",
                                style = AgentXType.caption,
                                color = palette.muted
                            )
                        }
                    }
                }
            }
        }
        item {
            GlassCard {
                ToggleSettingRow(
                    icon = Icons.Filled.Notifications,
                    title = "Notifications",
                    subtitle = "Agent updates and task results.",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { viewModel.setNotificationsEnabled(it) }
                )
            }
        }
        item {
            GlassCard {
                Text(text = "Data", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Clears all preferences, knowledge documents, integration choices and activity logs on this device.",
                    style = AgentXType.body,
                    color = palette.muted
                )
                Spacer(Modifier.height(12.dp))
                OutlineButton(
                    text = if (clearArmed) "Tap again to confirm clear" else "Clear all data",
                    icon = Icons.Filled.DeleteForever,
                    onClick = {
                        if (clearArmed) {
                            clearArmed = false
                            viewModel.clearAllData {
                                clearMessage = "All local data cleared. " +
                                    "Onboarding will show again on the next launch."
                            }
                        } else {
                            clearArmed = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (clearMessage != null) {
                    Spacer(Modifier.height(12.dp))
                    InfoBanner(text = clearMessage!!, icon = Icons.Filled.Info)
                }
            }
        }
        item {
            GlassCard {
                Text(text = "About AGENT X", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(8.dp))
                Text(text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = AgentXType.body, color = palette.text)
                Text(text = "Package ${BuildConfig.APPLICATION_ID}", style = AgentXType.caption, color = palette.muted)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Your own AI agent platform. Phases 1–9 complete: native foundation " +
                        "and 15 screens; Room agent storage with a full Agent Builder; " +
                        "Gemini + OpenAI-compatible cloud providers with streaming chat; " +
                        "a live Chat Playground; sequential multi-agent orchestration; a " +
                        "Workflow Builder that really runs; on-device local AI (llama.cpp, " +
                        "4 GGUF models); Supabase sign-in and agent sync with Row Level " +
                        "Security; and unit tests + release preparation. Your provider keys " +
                        "and Supabase project stay on this device only.",
                    style = AgentXType.body,
                    color = palette.muted
                )
            }
        }
    }
}
