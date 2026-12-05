package com.gyan.agentx.features.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.theme.accentBrush
import com.gyan.agentx.core.util.EventLogger
import com.gyan.agentx.data.repository.SettingsRepository
import com.gyan.agentx.features.common.MainViewModel
import com.gyan.agentx.integrations.supabase.SupabaseAuthResult
import com.gyan.agentx.integrations.supabase.SupabaseClient
import com.gyan.agentx.navigation.AgentXRoutes
import com.gyan.agentx.ui.components.AgentXTextField
import com.gyan.agentx.ui.components.InfoBanner
import com.gyan.agentx.ui.components.OutlineButton
import com.gyan.agentx.ui.components.PrimaryButton
import com.gyan.agentx.ui.components.SectionHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Result of a Supabase auth attempt on this screen. */
sealed class AuthState {
    data object Idle : AuthState()
    data object Working : AuthState()
    data class Result(val message: String, val success: Boolean) : AuthState()
}

@HiltViewModel
class SupabaseAuthViewModel @Inject constructor(
    val settingsRepository: SettingsRepository,
    private val supabaseClient: SupabaseClient,
    private val eventLogger: EventLogger
) : ViewModel() {

    var authState by mutableStateOf<AuthState>(AuthState.Idle)
        private set

    /** Set true when a sign-in/sign-up just succeeded — the screen navigates on it. */
    var signInSucceeded by mutableStateOf(false)
        private set

    fun submit(isSignUp: Boolean, email: String, password: String) {
        authState = AuthState.Working
        viewModelScope.launch {
            val result = if (isSignUp) {
                supabaseClient.signUp(email, password)
            } else {
                supabaseClient.signIn(email, password)
            }
            when (result) {
                is SupabaseAuthResult.Success -> {
                    eventLogger.log("Supabase sign-in", result.email)
                    authState = AuthState.Result("Signed in as ${result.email}.", true)
                    signInSucceeded = true
                }
                is SupabaseAuthResult.NeedsEmailConfirmation -> {
                    authState = AuthState.Result(
                        "Account created — check your email to confirm it, then sign in.",
                        true
                    )
                }
                is SupabaseAuthResult.Failure -> {
                    authState = AuthState.Result(result.message, false)
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            supabaseClient.signOut()
            authState = AuthState.Result("Signed out. You are browsing as a guest now.", true)
            signInSucceeded = false
            eventLogger.log("Supabase sign-out")
        }
    }

    fun showNotConfigured() {
        authState = AuthState.Result(
            "Cloud sign-in is not configured. Add your Supabase project in " +
                "Integrations first — or continue as a guest below.",
            false
        )
    }

    fun clearResult() {
        authState = AuthState.Idle
    }

    fun consumeNavigation() {
        signInSucceeded = false
    }
}

/**
 * Authentication screen — Phase 8: real Supabase sign-up / sign-in when a
 * project is configured in Integrations. Without a project the form
 * validates and honestly says cloud sign-in needs one; "Continue as guest"
 * works today and persists guest mode in DataStore. No login is faked.
 */
@Composable
fun AuthScreen(navController: NavHostController, mainViewModel: MainViewModel) {
    val palette = LocalPalette.current
    val viewModel: SupabaseAuthViewModel = hiltViewModel()
    val settings by viewModel.settingsRepository.settings.collectAsState(
        initial = com.gyan.agentx.domain.model.AppSettings()
    )
    val authState = viewModel.authState

    // A Supabase project is configured when a URL + anon key are saved.
    val configured = settings.supabaseUrl.isNotBlank() && settings.supabaseAnonKey.isNotBlank()
    val signedInEmail = if (settings.supabaseAccessToken.isNotBlank()) {
        settings.supabaseEmail
    } else {
        ""
    }

    var isSignUp by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { mainViewModel.logEvent("Opened Authentication") }

    if (viewModel.signInSucceeded) {
        LaunchedEffect(Unit) {
            viewModel.consumeNavigation()
            navController.navigate(AgentXRoutes.DASHBOARD) {
                popUpTo(AgentXRoutes.AUTH) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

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
        if (!configured) {
            viewModel.showNotConfigured()
            mainViewModel.logEvent("Auth attempted", if (isSignUp) "sign-up" else "sign-in")
            return
        }
        viewModel.submit(isSignUp, email.trim(), password)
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
        Spacer(Modifier.height(16.dp))

        if (signedInEmail.isNotBlank()) {
            InfoBanner(
                text = "Signed in as $signedInEmail. Your agents can sync to Supabase.",
                icon = Icons.Filled.CheckCircle
            )
            Spacer(Modifier.height(12.dp))
            OutlineButton(
                text = "Sign out",
                icon = Icons.Filled.Logout,
                onClick = { viewModel.signOut() },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
        }

        if (!configured) {
            InfoBanner(
                text = "Cloud sign-in is not configured — add your Supabase project " +
                    "in Integrations to enable it. Guest mode works fully offline.",
                icon = Icons.Filled.Warning
            )
            Spacer(Modifier.height(16.dp))
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf(false to "Sign in", true to "Sign up").forEach { (mode, label) ->
                val selected = isSignUp == mode
                androidx.compose.material3.Button(
                    onClick = { isSignUp = mode; viewModel.clearResult() },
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
            text = when {
                authState is AuthState.Working -> "Please wait…"
                isSignUp -> "Create account"
                else -> "Sign in"
            },
            icon = Icons.Filled.Login,
            onClick = { submit() },
            enabled = authState !is AuthState.Working,
            modifier = Modifier.fillMaxWidth()
        )
        when (val state = authState) {
            is AuthState.Result -> {
                Spacer(Modifier.height(16.dp))
                InfoBanner(
                    text = state.message,
                    icon = if (state.success) Icons.Filled.CheckCircle else Icons.Filled.Warning
                )
            }
            else -> Unit
        }
        if (!configured) {
            Spacer(Modifier.height(16.dp))
            TextButton(
                onClick = { navController.navigate(AgentXRoutes.INTEGRATIONS) },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Open Integrations to add Supabase",
                    style = AgentXType.body,
                    color = palette.violetSoft
                )
            }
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
            text = "Guest mode works fully offline. Cloud sync needs a Supabase " +
                "project (Integrations) and a signed-in account.",
            style = AgentXType.caption,
            color = palette.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
