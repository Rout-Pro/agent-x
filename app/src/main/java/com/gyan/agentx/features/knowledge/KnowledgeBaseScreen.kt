package com.gyan.agentx.features.knowledge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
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
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class KnowledgeBaseViewModel @Inject constructor(
    val settingsRepository: SettingsRepository,
    private val eventLogger: EventLogger
) : ViewModel() {
    fun addDoc(name: String) {
        viewModelScope.launch {
            settingsRepository.addKnowledgeDoc(name)
            eventLogger.log("Knowledge document added", name)
        }
    }

    fun removeDoc(name: String) {
        viewModelScope.launch {
            settingsRepository.removeKnowledgeDoc(name)
            eventLogger.log("Knowledge document removed", name)
        }
    }
}

/**
 * Knowledge Base — document names are stored for real in DataStore.
 * Content indexing / embeddings arrive in a later phase; no fake claims.
 */
@Composable
fun KnowledgeBaseScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: KnowledgeBaseViewModel = hiltViewModel()
    val settings by viewModel.settingsRepository.settings.collectAsState(
        initial = com.gyan.agentx.domain.model.AppSettings()
    )
    var docName by mutableStateOf("")
    var docError by mutableStateOf<String?>(null)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Knowledge Base") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(20.dp)
    ) {
        SectionHeader(
            title = "Knowledge Base",
            subtitle = "Documents your agents can learn from."
        )
        Spacer(Modifier.height(16.dp))
        InfoBanner(
            text = "Document names are stored on this device. " +
                "Content indexing and embeddings arrive in a later phase."
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Top) {
            AgentXTextField(
                value = docName,
                onValueChange = { docName = it; docError = null },
                label = "Document name (e.g. Pricing guide.pdf)",
                isError = docError != null,
                supportingText = docError,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            androidx.compose.material3.IconButton(
                onClick = {
                    if (docName.isBlank()) {
                        docError = "Enter a document name."
                    } else {
                        viewModel.addDoc(docName.trim())
                        docName = ""
                    }
                },
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add document",
                    tint = palette.violetSoft,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (settings.knowledgeDocs.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Folder,
                title = "Knowledge base is empty",
                body = "Add a document name above. Agents will be able to use these documents once indexing lands."
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(settings.knowledgeDocs) { name ->
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = palette.violetSoft,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = name,
                                style = AgentXType.body,
                                color = palette.text,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.removeDoc(name) }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Remove document",
                                    tint = palette.danger
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        PrimaryButton(
            text = "Add Document",
            icon = Icons.Filled.Add,
            onClick = {
                if (docName.isBlank()) {
                    docError = "Enter a document name."
                } else {
                    viewModel.addDoc(docName.trim())
                    docName = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
