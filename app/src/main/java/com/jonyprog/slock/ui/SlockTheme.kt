package com.jonyprog.slock.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SlockColors {
    val OledBlack = Color(0xFF000000)
    val ObsidianBg = Color(0xFF0A0C12)
    val SurfaceCard = Color(0xFF131722)
    val SurfaceElevated = Color(0xFF1B2030)
    val HairlineBorder = Color(0xFF1E2433)
    val ActiveBorder = Color(0xFF38BDF8)
    val TextPrimary = Color(0xFFEDF2FA)
    val TextSecondary = Color(0xFF8C96A8)
    val AccentCyan = Color(0xFF38BDF8)
    val AccentIndigo = Color(0xFF6366F1)
    val DangerRed = Color(0xFFEF4444)
    val DangerSurface = Color(0xFF28151A)
    val SuccessMint = Color(0xFF34D399)
}

private val SlockDarkColorScheme = darkColorScheme(
    primary = SlockColors.AccentCyan,
    onPrimary = SlockColors.ObsidianBg,
    secondary = SlockColors.AccentIndigo,
    onSecondary = SlockColors.TextPrimary,
    background = SlockColors.ObsidianBg,
    onBackground = SlockColors.TextPrimary,
    surface = SlockColors.SurfaceCard,
    onSurface = SlockColors.TextPrimary,
    surfaceVariant = SlockColors.SurfaceElevated,
    onSurfaceVariant = SlockColors.TextSecondary,
    outline = SlockColors.HairlineBorder,
    error = SlockColors.DangerRed
)

@Composable
fun SlockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SlockDarkColorScheme,
        content = content
    )
}
