package com.floating.multitasking.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Graphite = Color(0xFF111318)
private val Charcoal = Color(0xFF20232B)
private val SoftWhite = Color(0xFFF0F0F2)
private val MutedViolet = Color(0xFFA99AE8)
private val SteelBlue = Color(0xFF83A6C9)

private val DarkColors = darkColorScheme(
    primary = MutedViolet,
    secondary = SteelBlue,
    background = Graphite,
    surface = Charcoal,
    onBackground = SoftWhite,
    onSurface = SoftWhite,
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF6955A8),
    secondary = Color(0xFF426A8A),
    background = Color(0xFFF5F4F8),
    surface = Color.White,
    onBackground = Color(0xFF1A1A20),
    onSurface = Color(0xFF1A1A20),
)

@Composable
fun FloatTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
