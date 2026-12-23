package com.dualwave.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BackgroundDark = Color(0xFF0B0E14)
val SurfaceDark = Color(0xFF141922)
val SurfaceElevated = Color(0xFF1D2430)
val AccentBlue = Color(0xFF3B82F6)
val AccentBlueSoft = Color(0xFF93C5FD)
val TextPrimary = Color(0xFFE6EBF2)
val TextSecondary = Color(0xFF94A3B8)
val DangerRed = Color(0xFFEF4444)
val SuccessGreen = Color(0xFF22C55E)
val WarningAmber = Color(0xFFF59E0B)

private val DualWaveColorScheme = darkColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    secondary = AccentBlueSoft,
    background = BackgroundDark,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = DangerRed
)

@Composable
fun DualWaveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DualWaveColorScheme,
        content = content
    )
}
