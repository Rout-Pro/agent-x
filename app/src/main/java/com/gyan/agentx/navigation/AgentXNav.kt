package com.gyan.agentx.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Task
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.gyan.agentx.features.agents.AgentConfigScreen
import com.gyan.agentx.features.agents.AgentsScreen
import com.gyan.agentx.features.agents.CreateAgentScreen
import com.gyan.agentx.features.auth.AuthScreen
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.features.dashboard.DashboardScreen
import com.gyan.agentx.features.integrations.IntegrationsScreen
import com.gyan.agentx.features.knowledge.KnowledgeBaseScreen
import com.gyan.agentx.features.logs.ActivityLogsScreen
import com.gyan.agentx.features.models.ModelSettingsScreen
import com.gyan.agentx.features.onboarding.OnboardingScreen
import com.gyan.agentx.features.playground.PlaygroundScreen
import com.gyan.agentx.features.settings.AppSettingsScreen
import com.gyan.agentx.features.splash.SplashScreen
import com.gyan.agentx.features.tasks.TaskCenterScreen
import com.gyan.agentx.features.workflows.WorkflowBuilderScreen
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.navArgument

/** All 15 Phase 1 routes. */
object AgentXRoutes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val AUTH = "auth"
    const val DASHBOARD = "dashboard"
    const val AGENTS = "agents"
    const val CREATE_AGENT = "create_agent"
    const val AGENT_CONFIG = "agent_config"
    const val PLAYGROUND = "playground"
    const val TASKS = "tasks"
    const val WORKFLOW = "workflow"
    const val MODELS = "models"
    const val KNOWLEDGE = "knowledge"
    const val INTEGRATIONS = "integrations"
    const val LOGS = "logs"
    const val SETTINGS = "settings"

    /** Agent Configuration for one saved agent (Phase 2). */
    const val AGENT_CONFIG_WITH_ID = "agent_config/{agentId}"

    fun agentConfigRoute(agentId: String) = "agent_config/$agentId"
}

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

/** The five main tabs shown in the bottom navigation bar. */
val bottomNavItems = listOf(
    BottomNavItem(AgentXRoutes.DASHBOARD, "Home", Icons.Filled.Dashboard),
    BottomNavItem(AgentXRoutes.AGENTS, "Agents", Icons.Filled.SmartToy),
    BottomNavItem(AgentXRoutes.PLAYGROUND, "Chat", Icons.Filled.PlayArrow),
    BottomNavItem(AgentXRoutes.TASKS, "Tasks", Icons.Filled.Task),
    BottomNavItem(AgentXRoutes.SETTINGS, "Settings", Icons.Filled.Settings)
)

/** Routes that show the bottom navigation bar. */
val mainTabRoutes = setOf(
    AgentXRoutes.DASHBOARD,
    AgentXRoutes.AGENTS,
    AgentXRoutes.PLAYGROUND,
    AgentXRoutes.TASKS,
    AgentXRoutes.SETTINGS
)

/** Routes that show a top bar with a back button. */
val detailRoutes = setOf(
    AgentXRoutes.CREATE_AGENT,
    AgentXRoutes.AGENT_CONFIG,
    AgentXRoutes.WORKFLOW,
    AgentXRoutes.MODELS,
    AgentXRoutes.KNOWLEDGE,
    AgentXRoutes.INTEGRATIONS,
    AgentXRoutes.LOGS
)

@Composable
fun AgentXNavHost(
    navController: NavHostController,
    mainViewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = AgentXRoutes.SPLASH,
        modifier = modifier
    ) {
        composable(AgentXRoutes.SPLASH) {
            SplashScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.ONBOARDING) {
            OnboardingScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.AUTH) {
            AuthScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.DASHBOARD) {
            DashboardScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.AGENTS) {
            AgentsScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.CREATE_AGENT) {
            CreateAgentScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.AGENT_CONFIG) {
            AgentConfigScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(
            route = AgentXRoutes.AGENT_CONFIG_WITH_ID,
            arguments = listOf(navArgument("agentId") { type = NavType.StringType })
        ) {
            AgentConfigScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.PLAYGROUND) {
            PlaygroundScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.TASKS) {
            TaskCenterScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.WORKFLOW) {
            WorkflowBuilderScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.MODELS) {
            ModelSettingsScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.KNOWLEDGE) {
            KnowledgeBaseScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.INTEGRATIONS) {
            IntegrationsScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.LOGS) {
            ActivityLogsScreen(navController = navController, mainViewModel = mainViewModel)
        }
        composable(AgentXRoutes.SETTINGS) {
            AppSettingsScreen(navController = navController, mainViewModel = mainViewModel)
        }
    }
}
