package com.gyan.agentx.features.splash

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.theme.accentBrush
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import kotlinx.coroutines.delay

/** Splash: animated AGENT X logo, then routes by real app state. */
@Composable
fun SplashScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val settings by mainViewModel.settings.collectAsState()
    var started by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.7f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "logoScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "logoAlpha"
    )

    LaunchedEffect(Unit) {
        started = true
        mainViewModel.logEvent("Opened Splash")
        delay(1400)
        val next = when {
            !settings.onboardingDone -> AgentXRoutes.ONBOARDING
            !settings.guestMode -> AgentXRoutes.AUTH
            else -> AgentXRoutes.DASHBOARD
        }
        navController.navigate(next) {
            popUpTo(AgentXRoutes.SPLASH) { inclusive = true }
            launchSingleTop = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .scale(scale)
                    .clip(RoundedCornerShape(32.dp))
                    .background(palette.accentBrush()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "X",
                    color = Color.White,
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Black
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "AGENT X",
                style = AgentXType.display,
                color = palette.text.copy(alpha = alpha)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Build AI agents. Automate anything.",
                style = AgentXType.body,
                color = palette.muted.copy(alpha = alpha)
            )
        }
    }
}
