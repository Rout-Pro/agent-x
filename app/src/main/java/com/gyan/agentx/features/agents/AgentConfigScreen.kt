package com.gyan.agentx.features.agents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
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
import androidx.lifecycle.SavedStateHandle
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
import com.gyan.agentx.ui.components.EmptyState
import com.gyan.agentx.ui.components.GlassCard
import com.gyan.agentx.ui.components.InfoBanner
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
import javax.inject.Inject

data class AgentConfigFormState(
    val loading: Boolean = true,
    val noAgentSelected: Boolean = false,
    val notFound: Boolean = false,
    val name: String = "",
    val role: AgentRole = AgentRole.ASSISTANT,
    val instructions: String = "",
    val modelId: String = "gemini-2.0-flash",
    val toolWebSearch: Boolean = false,
    val toolFileAccess: Boolean = false,
    val toolCodeExecution: Boolean = false,
    val toolImageGeneration: Boolean = false,
    val selectedKnowledge: Set<String> = emptySet(),
    val nameError: String? = null,
    val instructionsError: String? = null,
    val saving: Boolean = false,
    val saveMessage: String? = null,
    val saveError: String? = null
)

@HiltViewModel
class AgentConfigViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val agentRepository: AgentRepository,
    private val eventLogger: EventLogger
) : ViewModel() {

    private val agentId: String? = savedStateHandle["agentId"]
    private var currentAgent: Agent? = null
    private var formInitialized = false

    private val _state = MutableStateFlow(AgentConfigFormState())
    val state: StateFlow<AgentConfigFormState> = _state.asStateFlow()

    init {
        if (agentId.isNullOrBlank()) {
            _state.update { it.copy(loading = false, noAgentSelected = true) }
        } else {
            viewModelScope.launch {
                agentRepository.agentById(agentId).collect { agent ->
                    if (agent == null) {
                        _state.update { it.copy(loading = false, notFound = true) }
                    } else if (!formInitialized) {
                        formInitialized = true
                        currentAgent = agent
                        _state.update {
                            it.copy(
                                loading = false,
                                name = agent.name,
                                role = agent.role,
                                instructions = agent.instructions,
                                modelId = agent.modelId,
                                toolWebSearch = AgentTools.WEB_SEARCH in agent.tools,
                                toolFileAccess = AgentTools.FILE_ACCESS in agent.tools,
                                toolCodeExecution = AgentTools.CODE_EXECUTION in agent.tools,
                                toolImageGeneration = AgentTools.IMAGE_GENERATION in agent.tools,
                                selectedKnowledge = agent.knowledgeAccess.toSet()
                            )
                        }
                    }
                }
            }
        }
    }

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

    /** Validates the form, then REALLY saves the changes to Room. */
    fun saveChanges() {
        val current = _state.value
        val agent = currentAgent ?: return
        if (current.saving) return
        val result = AgentValidator.validate(current.name, current.instructions)
        if (!result.isValid) {
            _state.update {
                it.copy(nameError = result.nameError, instructionsError = result.instructionsError)
            }
            return
        }
        _state.update { it.copy(saving = true, saveError = null, saveMessage = null) }
        viewModelScope.launch {
            val updated = agent.copy(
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
                updatedAt = System.currentTimeMillis()
            )
            runCatching { agentRepository.update(updated) }
                .onSuccess {
                    currentAgent = updated
                    eventLogger.log("Agent updated", updated.name)
                    _state.update { it.copy(saving = false, saveMessage = "Changes saved.") }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            saving = false,
                            saveError = "Could not save changes: ${error.message ?: "unknown error"}"
                        )
                    }
                }
        }
    }
}

/**
 * Agent Configuration — edits a real saved agent.
 * With no agent selected (plain route) it shows the honest empty state;
 * with an unknown id it shows a real "not found" error.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AgentConfigScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: AgentConfigViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    val settings by mainViewModel.settings.collectAsState()
    var roleExpanded by mutableStateOf(false)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Agent Configuration") }

    if (state.loading) {
        Column(
            modifier = Modifier.fillMaxSize().background(palette.background).padding(20.dp)
        ) {
            SectionHeader(
                title = "Agent Configuration",
                subtitle = "Fine-tune model, tools and knowledge per agent."
            )
            Spacer(Modifier.height(16.dp))
            Text(text = "Loading agent...", style = AgentXType.body, color = palette.muted)
        }
        return
    }

    if (state.noAgentSelected || state.notFound) {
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
            if (state.notFound) {
                InfoBanner(
                    text = "This agent no longer exists — it may have been deleted. " +
                        "Pick another agent from My Agents."
                )
            } else {
                InfoBanner(
                    text = "Configuration needs a saved agent first. " +
                        "Open an agent from My Agents to change its model, " +
                        "tool permissions and knowledge access."
                )
            }
            Spacer(Modifier.height(16.dp))
            EmptyState(
                icon = Icons.Filled.Tune,
                title = if (state.notFound) "Agent not found" else "No agent to configure",
                body = if (state.notFound) {
                    "The agent you asked for is gone."
                } else {
                    "Create an agent first, then come back to tune it."
                },
                actionLabel = if (state.notFound) "My Agents" else "Create Agent",
                onAction = {
                    if (state.notFound) {
                        navController.navigate(AgentXRoutes.AGENTS) {
                            popUpTo(AgentXRoutes.AGENT_CONFIG) { inclusive = true }
                        }
                    } else {
                        navController.navigate(AgentXRoutes.CREATE_AGENT)
                    }
                }
            )
            Spacer(Modifier.weight(1f))
            OutlineButton(
                text = if (state.notFound) "My Agents" else "Create Agent",
                icon = Icons.Filled.Add,
                onClick = {
                    if (state.notFound) {
                        navController.navigate(AgentXRoutes.AGENTS) {
                            popUpTo(AgentXRoutes.AGENT_CONFIG) { inclusive = true }
                        }
                    } else {
                        navController.navigate(AgentXRoutes.CREATE_AGENT)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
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
                title = "Agent Configuration",
                subtitle = "Fine-tune model, tools and knowledge per agent."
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
                text = if (state.saving) "Saving..." else "Save Changes",
                icon = Icons.Filled.Save,
                enabled = !state.saving,
                onClick = { viewModel.saveChanges() },
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (state.saveMessage != null) {
            item {
                InfoBanner(text = state.saveMessage!!, icon = Icons.Filled.Check)
            }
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
