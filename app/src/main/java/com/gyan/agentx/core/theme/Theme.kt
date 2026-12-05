package com.gyan.agentx.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// --- AGENT X palette: pure dark + neon violet / electric blue ---
val AxBlack = Color(0xFF000000)
val AxMidnight = Color(0xFF0A0A12)
val AxSurface = Color(0xFF101018)
val AxSurface2 = Color(0xFF181824)
val AxLine = Color(0xFF2A2A3A)
val AxText = Color(0xFFF5F5FA)
val AxMuted = Color(0xFF9A9AB0)
val AxViolet = Color(0xFF8B5CF6)
val AxVioletSoft = Color(0xFFC4B5FD)
val AxBlue = Color(0xFF38BDF8)
val AxBlueSoft = Color(0xFFBAE6FD)
val AxDanger = Color(0xFFF87171)
val AxSuccess = Color(0xFF34D399)
val AxWarning = Color(0xFFFBBF24)

/** One full palette per theme mode, so every screen reads colours from here. */
data class AgentXPalette(
    val background: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val violet: Color,
    val violetSoft: Color,
    val blue: Color,
    val blueSoft: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    val isLight: Boolean
)

/** Theme modes stored in DataStore: "black" (pure dark, default) or "dark" (midnight). */
fun agentXPalette(themeMode: String): AgentXPalette = when (themeMode) {
    "dark" -> AgentXPalette(
        background = AxMidnight,
        surface = Color(0xFF14141F),
        surface2 = Color(0xFF1D1D2C),
        line = Color(0xFF2E2E42),
        text = AxText,
        muted = AxMuted,
        violet = AxViolet,
        violetSoft = AxVioletSoft,
        blue = AxBlue,
        blueSoft = AxBlueSoft,
        danger = AxDanger,
        success = AxSuccess,
        warning = AxWarning,
        isLight = false
    )
    else -> AgentXPalette(
        background = AxBlack,
        surface = AxSurface,
        surface2 = AxSurface2,
        line = AxLine,
        text = AxText,
        muted = AxMuted,
        violet = AxViolet,
        violetSoft = AxVioletSoft,
        blue = AxBlue,
        blueSoft = AxBlueSoft,
        danger = AxDanger,
        success = AxSuccess,
        warning = AxWarning,
        isLight = false
    )
}

val LocalPalette = staticCompositionLocalOf { agentXPalette("black") }

/** Signature violet-to-blue gradient used for glows, borders and accent text. */
fun AgentXPalette.accentBrush(): Brush = Brush.linearGradient(
    listOf(violet, blue)
)

fun AgentXPalette.glowBorderBrush(alpha: Float = 0.55f): Brush = Brush.linearGradient(
    listOf(violet.copy(alpha = alpha), blue.copy(alpha = alpha))
)

/** Professional typography scale for the app. */
object AgentXType {
    val display = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp)
    val title = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
    val subtitle = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
    val body = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp)
    val caption = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp)
    val tiny = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 15.sp)
}

@Composable
fun AgentXTheme(themeMode: String, content: @Composable () -> Unit) {
    val palette = agentXPalette(themeMode)
    val scheme = darkColorScheme(
        primary = palette.violet,
        secondary = palette.blue,
        tertiary = palette.violetSoft,
        background = palette.background,
        surface = palette.surface,
        onPrimary = Color.White,
        onSecondary = Color.White,
        onBackground = palette.text,
        onSurface = palette.text,
        error = palette.danger
    )
    androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
