package com.gyan.agentx.features.agents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.navigation.NavHostController
import com.gyan.agentx.agents.AgentValidator
import com.gyan.agentx.ai.ModelCatalog
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.domain.model.AgentRole
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.ui.components.AgentXTextField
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
import javax.inject.Inject

data class CreateAgentFormState(
    val name: String = "",
    val role: AgentRole = AgentRole.ASSISTANT,
    val instructions: String = "",
    val modelId: String = "gemini-2.0-flash",
    val toolWebSearch: Boolean = true,
    val toolFileAccess: Boolean = false,
    val toolCodeExecution: Boolean = false,
    val nameError: String? = null,
    val instructionsError: String? = null,
    val saveMessage: String? = null
)

@HiltViewModel
class CreateAgentViewModel @Inject constructor(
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

    fun clearForm() {
        _state.value = CreateAgentFormState()
        eventLogger.log("Create Agent form cleared")
    }

    /** Validates the form. Saving is honest: persistence lands in Phase 2 (Room). */
    fun saveAgent() {
        val current = _state.value
        val result = AgentValidator.validate(current.name, current.instructions)
        if (!result.isValid) {
            _state.update {
                it.copy(nameError = result.nameError, instructionsError = result.instructionsError)
            }
            return
        }
        _state.update {
            it.copy(
                saveMessage = "Validated — \"${current.name.trim()}\" is ready. " +
                    "Agent saving arrives in Phase 2 (Room database), " +
                    "so this agent was not stored yet."
            )
        }
        eventLogger.log("Agent form validated", current.name.trim())
    }
}

/** Create Agent — full form with real validation. Saving lands in Phase 2. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateAgentScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: CreateAgentViewModel = hiltViewModel()
    val state by viewModel.state.collectAsState()
    var roleExpanded by mutableStateOf(false)

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Create Agent") }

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
                ExposedDropdownMenu(
                    expanded = roleExpanded,
                    onDismissRequest = { roleExpanded = false }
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
            }
        }
        item {
            PrimaryButton(
                text = "Save Agent",
                icon = Icons.Filled.Save,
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
        if (state.saveMessage != null) {
            item {
                InfoBanner(text = state.saveMessage!!, icon = Icons.Filled.Check)
            }
        }
    }
}
