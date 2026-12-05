package com.gyan.agentx.features.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.with
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.theme.accentBrush
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.PrimaryButton

private data class OnboardingPage(
    val icon: ImageVector,
    val title: String,
    val body: String
)

private val pages = listOf(
    OnboardingPage(
        icon = Icons.Filled.SmartToy,
        title = "Build AI agents",
        body = "Create agents with a role, instructions and tools. Each agent works the way you define it."
    ),
    OnboardingPage(
        icon = Icons.Filled.AccountTree,
        title = "Chain them into workflows",
        body = "Research, analysis and writing — one agent hands off to the next until the job is done."
    ),
    OnboardingPage(
        icon = Icons.Filled.AutoAwesome,
        title = "Chat, automate, integrate",
        body = "Talk to agents in the playground, run tasks, and connect the tools you already use."
    )
)

/** Three-page onboarding. Get Started persists onboarding-done in DataStore. */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun OnboardingScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    var page by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Onboarding") }

    fun finish() {
        mainViewModel.setOnboardingDone(true)
        navController.navigate(AgentXRoutes.AUTH) {
            popUpTo(AgentXRoutes.ONBOARDING) { inclusive = true }
            launchSingleTop = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            androidx.compose.material3.TextButton(onClick = { finish() }) {
                Text(text = "Skip", color = palette.muted, style = AgentXType.body)
            }
        }
        Spacer(Modifier.weight(1f))
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                slideInHorizontally { it } + fadeIn() with slideOutHorizontally { -it } + fadeOut()
            },
            label = "onboardingPage"
        ) { current ->
            val item = pages[current]
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(RoundedCornerShape(36.dp))
                        .background(palette.accentBrush()),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.size(56.dp)
                    )
                }
                Spacer(Modifier.height(32.dp))
                Text(
                    text = item.title,
                    style = AgentXType.display,
                    color = palette.text,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = item.body,
                    style = AgentXType.body,
                    color = palette.muted,
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            pages.indices.forEach { index ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (index == page) 26.dp else 8.dp, 8.dp)
                        .clip(CircleShape)
                        .background(if (index == page) palette.violet else palette.line)
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        if (page < pages.lastIndex) {
            PrimaryButton(
                text = "Next",
                icon = Icons.Filled.ArrowForward,
                onClick = { page += 1 },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            PrimaryButton(
                text = "Get Started",
                icon = Icons.Filled.ArrowForward,
                onClick = { finish() },
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(12.dp))
        OutlineButton(
            text = "I already use AGENT X",
            onClick = { finish() },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
