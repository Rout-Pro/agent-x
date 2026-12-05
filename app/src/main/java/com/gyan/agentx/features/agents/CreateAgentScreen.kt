package com.gyan.agentx.features.agents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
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
import com.gyan.agentx.agents.AgentTools
import com.gyan.agentx.agents.AgentValidator
import com.gyan.agentx.ai.ModelCatalog
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.domain.model.Agent
import com.gyan.agentx.domain.model.AgentRole
import com.gyan.agentx.domain.repository.AgentRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader
import com.gyan.agentx.ui.components.ToggleSettingRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class CreateAgentFormState(
    val name: String = "",
    val role: AgentRole = AgentRole.ASSISTANT,
    val instructions: String = "",
    val modelId: String = "gemini-2.0-flash",
    val toolWebSearch: Boolean = true,
    val toolFileAccess: Boolean = false,
    val toolCodeExecution: Boolean = false,
    val toolImageGeneration: Boolean = false,
    val selectedKnowledge: Set<String> = emptySet(),
    val nameError: String? = null,
    val instructionsError: String? = null,
    val saving: Boolean = false,
    val saveError: String? = null,
    val savedAgentId: String? = null
)

@HiltViewModel
class CreateAgentViewModel @Inject constructor(
    private val agentRepository: AgentRepository,
    private val eventLogger: EventLogger
) : ViewModel() {
    private val _state = MutableStateFlow(CreateAgentFormState())
    val state: StateFlow<CreateAgentFormState> = _state.asStateFlow()

    fun setName(value: String) = _state.update { it.copy(name = value, nameError = null) }
    fun setRole(role: AgentRole) = _state.update { it.copy(role = role) }
    fun setInstructions(value: String) = _state.update { it.copy(instructions = value, instructionsError = null) }
    fun setModelId(id: String) = _state.update { it.copy(modelId = id) }
    fun setToolWebSearch(enabled: Boolean) = _state.update { it.copy(toolWebSearch = enabled) }
    fun setToolFileAccess(enabled: Boolean) = _state.update { it.copy(toolFileAccess = enabled) }
    fun setToolCodeExecution(enabled: Boolean) = _state.update { it.copy(toolCodeExecution = enabled) }
    fun setToolImageGeneration(enabled: Boolean) = _state.update { it.copy(toolImageGeneration = enabled) }

    fun toggleKnowledge(doc: String) = _state.update {
        val next = if (doc in it.selectedKnowledge) it.selectedKnowledge - doc else it.selectedKnowledge + doc
        it.copy(selectedKnowledge = next)
    }

    fun clearForm() {
        _state.value = CreateAgentFormState()
        eventLogger.log("Create Agent form cleared")
    }

    /** Validates the form, then REALLY saves the agent to Room. */
    fun saveAgent() {
        val current = _state.value
        if (current.saving) return
        val result = AgentValidator.validate(current.name, current.instructions)
        if (!result.isValid) {
            _state.update {
                it.copy(nameError = result.nameError, instructionsError = result.instructionsError)
            }
            return
        }
        _state.update { it.copy(saving = true, saveError = null) }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val agent = Agent(
                id = UUID.randomUUID().toString(),
                name = current.name.trim(),
                role = current.role,
                instructions = current.instructions.trim(),
                modelId = current.modelId,
                tools = AgentTools.fromToggles(
                    current.toolWebSearch,
                    current.toolFileAccess,
                    current.toolCodeExecution,
                    current.toolImageGeneration
                ),
                knowledgeAccess = current.selectedKnowledge.toList().sorted(),
                createdAt = now,
                updatedAt = now
            )
            runCatching { agentRepository.create(agent) }
                .onSuccess { id ->
                    eventLogger.log("Agent created", agent.name)
                    _state.update { it.copy(saving = false, savedAgentId = id) }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            saving = false,
                            saveError = "Could not save agent: ${error.message ?: "unknown error"}"
                        )
                    }
                }
        }
    }
}

/** Create Agent — full form with real validation and real Room saving. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateAgentScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: CreateAgentViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val settings by mainViewModel.settings.collectAsState()
    var roleExpanded by mutableStateOf(false)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Create Agent") }

    LaunchedEffect(state.savedAgentId) {
        if (state.savedAgentId != null) {
            navController.navigate(AgentXRoutes.AGENTS) {
                popUpTo(AgentXRoutes.CREATE_AGENT) { inclusive = true }
            }
        }
    }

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
                title = "Create Agent",
                subtitle = "Define what your agent does and how it behaves."
            )
        }
        item {
            AgentXTextField(
                value = state.name,
                onValueChange = { viewModel.setName(it) },
                label = "Agent name",
                isError = state.nameError != null,
                supportingText = state.nameError
            )
        }
        item {
            ExposedDropdownMenuBox(
                expanded = roleExpanded,
                onExpandedChange = { roleExpanded = !roleExpanded }
            ) {
                AgentXTextField(
                    value = state.role.displayName,
                    onValueChange = {},
                    label = "Role",
                    modifier = Modifier.menuAnchor(),
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded)
                    }
                )
                DropdownMenu(
                    expanded = roleExpanded,
                    onDismissRequest = { roleExpanded = false },
                    modifier = Modifier.exposedDropdownSize(true)
                ) {
                    AgentRole.values().forEach { role ->
                        DropdownMenuItem(
                            text = { Text(text = role.displayName, color = palette.text) },
                            onClick = { viewModel.setRole(role); roleExpanded = false }
                        )
                    }
                }
            }
        }
        item {
            AgentXTextField(
                value = state.instructions,
                onValueChange = { viewModel.setInstructions(it) },
                label = "Instructions — what should this agent do?",
                singleLine = false,
                maxLines = 5,
                isError = state.instructionsError != null,
                supportingText = state.instructionsError
            )
        }
        item {
            GlassCard {
                Text(text = "Model", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(10.dp))
                ModelCatalog.models.forEach { model ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        androidx.compose.material3.RadioButton(
                            selected = state.modelId == model.id,
                            onClick = { viewModel.setModelId(model.id) },
                            colors = androidx.compose.material3.RadioButtonDefaults.colors(
                                selectedColor = palette.violet,
                                unselectedColor = palette.muted
                            )
                        )
                        Column {
                            Text(text = model.name, style = AgentXType.body, color = palette.text)
                            Text(
                                text = model.description,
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
                Text(text = "Tool permissions", style = AgentXType.subtitle, color = palette.text)
                ToggleSettingRow(
                    icon = Icons.Filled.Search,
                    title = "Web search",
                    subtitle = "Let the agent search the web.",
                    checked = state.toolWebSearch,
                    onCheckedChange = { viewModel.setToolWebSearch(it) }
                )
                ToggleSettingRow(
                    icon = Icons.Filled.Folder,
                    title = "File access",
                    subtitle = "Let the agent read local files.",
                    checked = state.toolFileAccess,
                    onCheckedChange = { viewModel.setToolFileAccess(it) }
                )
                ToggleSettingRow(
                    icon = Icons.Filled.Code,
                    title = "Code execution",
                    subtitle = "Let the agent run code.",
                    checked = state.toolCodeExecution,
                    onCheckedChange = { viewModel.setToolCodeExecution(it) }
                )
                ToggleSettingRow(
                    icon = Icons.Filled.Image,
                    title = "Image generation",
                    subtitle = "Let the agent create images.",
                    checked = state.toolImageGeneration,
                    onCheckedChange = { viewModel.setToolImageGeneration(it) }
                )
            }
        }
        item {
            GlassCard {
                Text(text = "Knowledge access", style = AgentXType.subtitle, color = palette.text)
                Spacer(Modifier.height(6.dp))
                if (settings.knowledgeDocs.isEmpty()) {
                    Text(
                        text = "No documents yet — add some in Knowledge Base first, then pick them here.",
                        style = AgentXType.caption,
                        color = palette.muted
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        settings.knowledgeDocs.forEach { doc ->
                            val selected = doc in state.selectedKnowledge
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.toggleKnowledge(doc) },
                                label = { Text(text = doc, color = palette.text) },
                                leadingIcon = if (selected) {
                                    {
                                        androidx.compose.material3.Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                }
            }
        }
        item {
            PrimaryButton(
                text = if (state.saving) "Saving..." else "Save Agent",
                icon = Icons.Filled.Save,
                enabled = !state.saving,
                onClick = { viewModel.saveAgent() },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlineButton(
                text = "Clear form",
                icon = Icons.Filled.Clear,
                onClick = { viewModel.clearForm() },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (state.saveError != null) {
            item {
                Text(
                    text = state.saveError!!,
                    style = AgentXType.body,
                    color = palette.danger
                )
            }
        }
    }
}
