package com.justab17.vibeplayer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Vibe theme: violet primary, teal accent — original to Vibe Player.
private val VibeViolet = Color(0xFF7C4DFF)
private val VibeVioletDark = Color(0xFF5E35B1)
private val VibeTeal = Color(0xFF00BFA5)
private val VibeBackgroundLight = Color(0xFFF7F5FF)
private val VibeBackgroundDark = Color(0xFF14101F)
private val VibeSurfaceDark = Color(0xFF1E1830)

private val LightColors = lightColorScheme(
    primary = VibeViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE7FF),
    secondary = VibeTeal,
    background = VibeBackgroundLight,
    surface = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB388FF),
    onPrimary = Color(0xFF2A0A5E),
    primaryContainer = VibeVioletDark,
    secondary = VibeTeal,
    background = VibeBackgroundDark,
    surface = VibeSurfaceDark,
)

@Composable
fun VibePlayerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
