package com.gyan.agentx.features.integrations

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import com.gyan.agentx.integrations.supabase.SupabaseClient
import com.gyan.agentx.integrations.supabase.SupabaseSetupSql
import com.gyan.agentx.integrations.supabase.SupabaseTestResult
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader
import com.gyan.agentx.ui.components.ToggleSettingRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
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

/** Result of a connection test or a sync run on this screen. */
sealed class SupabaseOpState {
    data object Idle : SupabaseOpState()
    data object Working : SupabaseOpState()
    data class Result(val message: String, val success: Boolean) : SupabaseOpState()
}

@HiltViewModel
class SupabaseViewModel @Inject constructor(
    val settingsRepository: SettingsRepository,
    private val supabaseClient: SupabaseClient,
    private val eventLogger: EventLogger
) : ViewModel() {

    var testState by mutableStateOf<SupabaseOpState>(SupabaseOpState.Idle)
        private set
    var syncState by mutableStateOf<SupabaseOpState>(SupabaseOpState.Idle)
        private set
    var notice by mutableStateOf<String?>(null)
        private set

    fun saveProject(url: String, anonKey: String) {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanKey = anonKey.trim()
        if (cleanUrl.isBlank() || cleanKey.isBlank()) {
            notice = "Enter the project URL and the anon key first."
            return
        }
        if (!cleanUrl.startsWith("https://")) {
            notice = "The project URL must start with https:// (for example https://xyz.supabase.co)."
            return
        }
        viewModelScope.launch {
            settingsRepository.setSupabaseProject(cleanUrl, cleanKey)
            testState = SupabaseOpState.Idle
            syncState = SupabaseOpState.Idle
            notice = "Supabase project saved on this device."
            eventLogger.log("Supabase project saved")
        }
    }

    fun removeProject() {
        viewModelScope.launch {
            settingsRepository.removeSupabaseProject()
            testState = SupabaseOpState.Idle
            syncState = SupabaseOpState.Idle
            notice = "Supabase project removed. Cloud sign-in and sync are off."
            eventLogger.log("Supabase project removed")
        }
    }

    fun testConnection() {
        viewModelScope.launch {
            testState = SupabaseOpState.Working
            val result = supabaseClient.testConnection()
            testState = when (result) {
                is SupabaseTestResult.Success -> SupabaseOpState.Result(result.message, true)
                is SupabaseTestResult.Failure -> SupabaseOpState.Result(result.message, false)
            }
            eventLogger.log("Supabase connection tested")
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            syncState = SupabaseOpState.Working
            try {
                val result = supabaseClient.syncAgents()
                syncState = SupabaseOpState.Result(
                    "Synced: ${result.uploaded} uploaded, ${result.downloaded} downloaded, " +
                        "${result.updatedLocal} updated on this device, " +
                        "${result.updatedRemote} updated in the cloud.",
                    true
                )
                eventLogger.log("Supabase sync completed", "${result.totalChanged} changes")
            } catch (e: Exception) {
                syncState = SupabaseOpState.Result(
                    e.message ?: "Sync failed. Try again.",
                    false
                )
            }
        }
    }

    fun clearNotice() {
        notice = null
    }
}

/** "12 Dec 2025, 4:30 PM" style label for the last-sync time. */
fun formatSyncTime(millis: Long): String {
    if (millis <= 0L) return "Never synced yet."
    val formatter = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.getDefault())
        .withZone(ZoneId.systemDefault())
    return formatter.format(Instant.ofEpochMilli(millis))
}

/**
 * Integrations — Phase 8: the Supabase card is LIVE. The project URL and
 * anon key come from the user, are stored on this device only, are shown
 * masked, and are never logged. Other integrations are still toggles only.
 */
@Composable
fun IntegrationsScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: IntegrationsViewModel = hiltViewModel()
    val supabaseViewModel: SupabaseViewModel = hiltViewModel()
    val settings by viewModel.settingsRepository.settings.collectAsState(
        initial = com.gyan.agentx.domain.model.AppSettings()
    )
    val clipboardManager = LocalClipboardManager.current

    val configured = settings.supabaseUrl.isNotBlank() && settings.supabaseAnonKey.isNotBlank()
    val signedIn = settings.supabaseAccessToken.isNotBlank() && settings.supabaseEmail.isNotBlank()

    var urlDraft by remember(settings.supabaseUrl) { mutableStateOf(settings.supabaseUrl) }
    var anonKeyDraft by remember { mutableStateOf("") }
    var showAnonKey by remember { mutableStateOf(false) }
    var sqlCopied by remember { mutableStateOf(false) }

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
                text = "Supabase is live: add your own project below to sign in and sync " +
                    "agents. Toggling other integrations saves your preference on this " +
                    "device; their connection flows arrive in later phases."
            )
        }

        // ---- Supabase (Phase 8: live) ----
        item {
            GlassCard {
                Text(text = "Supabase", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Auth, Postgres and Edge Functions for cloud sync. " +
                        "Your project URL and anon key stay on this device only.",
                    style = AgentXType.caption,
                    color = palette.muted
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = when {
                        !configured -> "Not configured — add your Supabase project below."
                        signedIn -> "Signed in as ${settings.supabaseEmail}."
                        else -> "Project saved: ${settings.supabaseUrl} — not signed in yet."
                    },
                    style = AgentXType.body,
                    color = if (configured) palette.success else palette.warning
                )
                if (configured && settings.supabaseAnonKey.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    val key = settings.supabaseAnonKey
                    Text(
                        text = "Saved anon key: ${if (key.length <= 4) "****" else "****" + key.takeLast(4)}",
                        style = AgentXType.body,
                        color = palette.muted
                    )
                }
                Spacer(Modifier.height(12.dp))
                AgentXTextField(
                    value = urlDraft,
                    onValueChange = { urlDraft = it; supabaseViewModel.clearNotice() },
                    label = "Project URL (https://xyz.supabase.co)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    trailingIcon = {
                        IconButton(onClick = {
                            clipboardManager.getText()?.text?.let { urlDraft = it }
                        }) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = "Paste project URL",
                                tint = palette.muted
                            )
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                AgentXTextField(
                    value = anonKeyDraft,
                    onValueChange = { anonKeyDraft = it; supabaseViewModel.clearNotice() },
                    label = if (configured) "New anon key (replaces saved key)" else "Anon key (public key from API settings)",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = if (showAnonKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showAnonKey = !showAnonKey }) {
                                Icon(
                                    imageVector = if (showAnonKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showAnonKey) "Hide key" else "Show key",
                                    tint = palette.muted
                                )
                            }
                            IconButton(onClick = {
                                clipboardManager.getText()?.text?.let { anonKeyDraft = it }
                            }) {
                                Icon(
                                    imageVector = Icons.Filled.ContentPaste,
                                    contentDescription = "Paste anon key",
                                    tint = palette.muted
                                )
                            }
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton(
                        text = "Save project",
                        icon = Icons.Filled.Key,
                        onClick = {
                            supabaseViewModel.saveProject(urlDraft, anonKeyDraft)
                            anonKeyDraft = ""
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (configured) {
                        OutlineButton(
                            text = "Remove",
                            icon = Icons.Filled.Delete,
                            onClick = { supabaseViewModel.removeProject() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlineButton(
                    text = if (supabaseViewModel.testState is SupabaseOpState.Working) "Testing…" else "Test connection",
                    icon = Icons.Filled.Refresh,
                    onClick = { supabaseViewModel.testConnection() },
                    enabled = supabaseViewModel.testState !is SupabaseOpState.Working,
                    modifier = Modifier.fillMaxWidth()
                )
                when (val state = supabaseViewModel.testState) {
                    is SupabaseOpState.Result -> {
                        Spacer(Modifier.height(10.dp))
                        InfoBanner(
                            text = state.message,
                            icon = if (state.success) Icons.Filled.CheckCircle else Icons.Filled.Warning
                        )
                    }
                    else -> Unit
                }
                if (supabaseViewModel.notice != null) {
                    Spacer(Modifier.height(10.dp))
                    InfoBanner(
                        text = supabaseViewModel.notice!!,
                        icon = Icons.Filled.CheckCircle
                    )
                }
            }
        }

        // ---- Setup SQL (Phase 8) ----
        item {
            GlassCard {
                Text(text = "Supabase setup — one-time SQL", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "The app cannot create the agents table for you. Run this SQL once " +
                        "in your Supabase project's SQL Editor — it creates the table and " +
                        "turns on Row Level Security so each user only sees their own agents.",
                    style = AgentXType.caption,
                    color = palette.muted
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = SupabaseSetupSql.SQL,
                    style = AgentXType.tiny,
                    color = palette.text
                )
                Spacer(Modifier.height(12.dp))
                OutlineButton(
                    text = if (sqlCopied) "SQL copied" else "Copy SQL",
                    icon = Icons.Filled.ContentCopy,
                    onClick = {
                        clipboardManager.setText(AnnotatedString(SupabaseSetupSql.SQL))
                        sqlCopied = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // ---- Sync (Phase 8) ----
        item {
            GlassCard {
                Text(text = "Agent sync", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Last synced: ${formatSyncTime(settings.supabaseLastSyncMillis)}",
                    style = AgentXType.body,
                    color = palette.muted
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Sync uploads agents that are new or newer on this device and " +
                        "downloads agents that are new or newer in the cloud. It never " +
                        "deletes anything, and everything keeps working offline without it.",
                    style = AgentXType.caption,
                    color = palette.muted
                )
                Spacer(Modifier.height(12.dp))
                if (!configured) {
                    InfoBanner(
                        text = "Add your Supabase project above to enable sync.",
                        icon = Icons.Filled.Warning
                    )
                } else if (!signedIn) {
                    InfoBanner(
                        text = "Sign in from the Authentication screen to enable sync.",
                        icon = Icons.Filled.Warning
                    )
                } else {
                    PrimaryButton(
                        text = if (supabaseViewModel.syncState is SupabaseOpState.Working) "Syncing…" else "Sync now",
                        icon = Icons.Filled.Sync,
                        onClick = { supabaseViewModel.syncNow() },
                        enabled = supabaseViewModel.syncState !is SupabaseOpState.Working,
                        modifier = Modifier.fillMaxWidth()
                    )
                    when (val state = supabaseViewModel.syncState) {
                        is SupabaseOpState.Result -> {
                            Spacer(Modifier.height(10.dp))
                            InfoBanner(
                                text = state.message,
                                icon = if (state.success) Icons.Filled.CheckCircle else Icons.Filled.Warning
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }

        // ---- Other integrations (toggles only, later phases) ----
        items(IntegrationCatalog.integrations.filter { it.id != "supabase" }) { integration ->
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
