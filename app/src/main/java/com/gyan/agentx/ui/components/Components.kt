package com.gyan.agentx.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gyan.agentx.core.theme.AgentXType
import com.gyan.agentx.core.theme.LocalPalette
import com.gyan.agentx.core.theme.accentBrush
import com.gyan.agentx.core.theme.glowBorderBrush

/** Liquid-glass card: translucent surface, subtle glowing gradient border, rounded corners. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalPalette.current
    val cardModifier = modifier
        .clip(RoundedCornerShape(20.dp))
        .background(palette.surface.copy(alpha = 0.72f))
        .border(1.dp, palette.glowBorderBrush(alpha = 0.35f), RoundedCornerShape(20.dp))
        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
        .padding(16.dp)
    Column(modifier = cardModifier, content = content)
}

/** Primary gradient button (violet -> blue). */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val palette = LocalPalette.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = palette.surface2,
            disabledContentColor = palette.muted
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (enabled) palette.accentBrush() else Brush.linearGradient(
                        listOf(palette.surface2, palette.surface2)
                    ),
                    RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(text = text, style = AgentXType.subtitle, color = Color.White)
            }
        }
    }
}

/** Secondary outline button. */
@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val palette = LocalPalette.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(16.dp),
        border = ButtonDefaults.outlinedButtonBorder.copy(
            brush = palette.glowBorderBrush(alpha = 0.6f)
        ),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.text)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = AgentXType.subtitle)
    }
}

/** Section title + optional subtitle. */
@Composable
fun SectionHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    Column(modifier = modifier) {
        Text(text = title, style = AgentXType.title, color = palette.text)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(text = subtitle, style = AgentXType.body, color = palette.muted)
        }
    }
}

/** Empty state with a real Material icon, message and one action button. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surface2)
                .border(1.dp, palette.glowBorderBrush(alpha = 0.3f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.violetSoft,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(text = title, style = AgentXType.subtitle, color = palette.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(text = body, style = AgentXType.body, color = palette.muted, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            PrimaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.fillMaxWidth(0.7f))
        }
    }
}

/** A settings row with a real icon, title, subtitle and a switch. */
@Composable
fun ToggleSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPalette.current
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = palette.violetSoft, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = AgentXType.body.copy(fontWeight = FontWeight.SemiBold), color = palette.text)
            Text(text = subtitle, style = AgentXType.caption, color = palette.muted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.violet,
                uncheckedThumbColor = palette.muted,
                uncheckedTrackColor = palette.surface2
            )
        )
    }
}

/** Honest-state banner: explains what is NOT available yet and why. */
@Composable
fun InfoBanner(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Filled.Info
) {
    val palette = LocalPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.blue.copy(alpha = 0.12f))
            .border(1.dp, palette.blue.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = palette.blueSoft, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text = text, style = AgentXType.body, color = palette.text)
    }
}

/** Text field styled for the dark glass theme. */
@Composable
fun AgentXTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = 1,
    isError: Boolean = false,
    supportingText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    val palette = LocalPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(text = label, color = palette.muted) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        maxLines = maxLines,
        isError = isError,
        supportingText = supportingText?.let { { Text(text = it) } },
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.text,
            unfocusedTextColor = palette.text,
            focusedBorderColor = palette.violet,
            unfocusedBorderColor = palette.line,
            errorBorderColor = palette.danger,
            cursorColor = palette.violet,
            focusedContainerColor = palette.surface.copy(alpha = 0.6f),
            unfocusedContainerColor = palette.surface.copy(alpha = 0.6f),
            errorContainerColor = palette.surface.copy(alpha = 0.6f)
        )
    )
}

/** Small statistic card for the dashboard. */
@Composable
fun StatCard(value: String, label: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    GlassCard(modifier = modifier) {
        Icon(imageVector = icon, contentDescription = null, tint = palette.violetSoft, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(10.dp))
        Text(text = value, style = AgentXType.title.copy(fontSize = 24.sp), color = palette.text)
        Text(text = label, style = AgentXType.caption, color = palette.muted)
    }
}
