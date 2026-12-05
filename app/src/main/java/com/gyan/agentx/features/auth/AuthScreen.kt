package com.gyan.agentx.features.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.theme.accentBrush
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader

/**
 * Authentication screen.
 * HONEST state: cloud sign-in connects in Phase 8 (Supabase), so sign-in/sign-up
 * validate the form and explain that. "Continue as guest" works today and
 * persists guest mode in DataStore. No login is faked.
 */
@Composable
fun AuthScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    var isSignUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Authentication") }

    fun submit() {
        emailError = if ("@" !in email || "." !in email.substringAfter("@", "")) {
            "Enter a valid email address."
        } else {
            null
        }
        passwordError = if (password.length < 6) {
            "Password must be at least 6 characters."
        } else {
            null
        }
        if (emailError != null || passwordError != null) return
        message = if (isSignUp) {
            "Account sign-up arrives in Phase 8 with Supabase Authentication. " +
                "Continue as guest to explore AGENT X now."
        } else {
            "Cloud sign-in arrives in Phase 8 with Supabase Authentication. " +
                "Continue as guest to explore AGENT X now."
        }
        mainViewModel.logEvent("Auth attempted", if (isSignUp) "sign-up" else "sign-in")
    }

    fun continueAsGuest() {
        mainViewModel.continueAsGuest()
        navController.navigate(AgentXRoutes.DASHBOARD) {
            popUpTo(AgentXRoutes.AUTH) { inclusive = true }
            launchSingleTop = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(24.dp)
    ) {
        Spacer(Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.accentBrush()),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "X", color = Color.White, style = AgentXType.display)
        }
        Spacer(Modifier.height(20.dp))
        SectionHeader(
            title = if (isSignUp) "Create your account" else "Welcome back",
            subtitle = "Sign in to sync agents across devices, or explore as a guest."
        )
        Spacer(Modifier.height(24.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf(false to "Sign in", true to "Sign up").forEach { (mode, label) ->
                val selected = isSignUp == mode
                androidx.compose.material3.Button(
                    onClick = { isSignUp = mode; message = null },
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = if (selected) palette.violet else palette.surface2,
                        contentColor = Color.White
                    )
                ) {
                    Text(text = label, style = AgentXType.body)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        AgentXTextField(
            value = email,
            onValueChange = { email = it; emailError = null },
            label = "Email",
            isError = emailError != null,
            supportingText = emailError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        Spacer(Modifier.height(12.dp))
        AgentXTextField(
            value = password,
            onValueChange = { password = it; passwordError = null },
            label = "Password",
            isError = passwordError != null,
            supportingText = passwordError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        tint = palette.muted
                    )
                }
            }
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(
            text = if (isSignUp) "Create account" else "Sign in",
            icon = Icons.Filled.Login,
            onClick = { submit() },
            modifier = Modifier.fillMaxWidth()
        )
        if (message != null) {
            Spacer(Modifier.height(16.dp))
            InfoBanner(text = message!!)
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.weight(1f).height(1.dp).background(palette.line)
            )
            Text(
                text = "  or  ",
                style = AgentXType.caption,
                color = palette.muted
            )
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.weight(1f).height(1.dp).background(palette.line)
            )
        }
        Spacer(Modifier.height(16.dp))
        OutlineButton(
            text = "Continue as guest",
            icon = Icons.Filled.Person,
            onClick = { continueAsGuest() },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "Guest mode works fully offline. Cloud sync arrives in Phase 8.",
            style = AgentXType.caption,
            color = palette.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
