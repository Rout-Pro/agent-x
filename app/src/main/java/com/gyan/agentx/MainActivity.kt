package com.gyan.agentx

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gyan.agentx.core.theme.AgentXTheme
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXNavHost
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.navigation.bottomNavItems
import com.gyan.agentx.navigation.detailRoutes
import com.gyan.agentx.navigation.mainTabRoutes
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val mainViewModel: MainViewModel = hiltViewModel()
            val settings by mainViewModel.settings.collectAsState()
            AgentXTheme(themeMode = settings.themeMode) {
                AgentXRoot(mainViewModel = mainViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgentXRoot(mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in mainTabRoutes
    val showTopBar = currentRoute in detailRoutes

    Scaffold(
        topBar = {
            if (showTopBar) {
                TopAppBar(
                    title = { Text(text = topBarTitle(currentRoute), color = palette.text) },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = palette.text
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = palette.background
                    )
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = palette.surface.copy(alpha = 0.9f)) {
                    bottomNavItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(item.route) {
                                        popUpTo(AgentXRoutes.DASHBOARD) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = if (selected) palette.violetSoft else palette.muted
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    color = if (selected) palette.violetSoft else palette.muted
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = palette.violet.copy(alpha = 0.25f),
                                selectedIconColor = palette.violetSoft,
                                unselectedIconColor = palette.muted,
                                selectedTextColor = palette.violetSoft,
                                unselectedTextColor = palette.muted
                            )
                        )
                    }
                }
            }
        },
        containerColor = palette.background
    ) { innerPadding ->
        AgentXNavHost(
            navController = navController,
            mainViewModel = mainViewModel,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

private fun topBarTitle(route: String?): String = when (route) {
    AgentXRoutes.CREATE_AGENT -> "Create Agent"
    AgentXRoutes.AGENT_CONFIG -> "Agent Configuration"
    AgentXRoutes.WORKFLOW -> "Workflow Builder"
    AgentXRoutes.MODELS -> "AI Model Settings"
    AgentXRoutes.KNOWLEDGE -> "Knowledge Base"
    AgentXRoutes.INTEGRATIONS -> "Integrations"
    AgentXRoutes.LOGS -> "Activity Logs"
    else -> "AGENT X"
}
