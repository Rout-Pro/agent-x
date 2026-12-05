package com.gyan.agentx.features.logs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ReceiptLong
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
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.data.repository.EventLogRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class LogsViewModel @Inject constructor(
    val eventLogRepository: EventLogRepository
) : ViewModel() {
    fun clearLogs() {
        viewModelScope.launch { eventLogRepository.clear() }
    }
}

/** Activity Logs — REAL events recorded as the user moves through the app. */
@Composable
fun ActivityLogsScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: LogsViewModel = hiltViewModel()
    val events by viewModel.eventLogRepository.events.collectAsState(initial = emptyList())
    var clearedMessage by mutableStateOf<String?>(null)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Activity Logs") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(20.dp)
    ) {
        SectionHeader(
            title = "Activity Logs",
            subtitle = "Everything AGENT X did on this device."
        )
        Spacer(Modifier.height(16.dp))
        if (events.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.ReceiptLong,
                title = "No activity yet",
                body = "Events appear here as you use the app."
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(events) { event ->
                    GlassCard {
                        Text(text = event.action, style = AgentXType.body, color = palette.text)
                        if (event.detail.isNotBlank()) {
                            Text(text = event.detail, style = AgentXType.caption, color = palette.muted)
                        }
                        Text(
                            text = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault())
                                .format(Date(event.timestamp)),
                            style = AgentXType.tiny,
                            color = palette.muted
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlineButton(
                text = "Clear logs",
                icon = Icons.Filled.DeleteForever,
                onClick = {
                    viewModel.clearLogs()
                    clearedMessage = "Logs cleared."
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (clearedMessage != null) {
            Spacer(Modifier.height(12.dp))
            Text(text = clearedMessage!!, style = AgentXType.body, color = palette.success)
        }
    }
}
