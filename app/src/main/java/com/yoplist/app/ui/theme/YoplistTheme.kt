package com.yoplist.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme

private val LightColors = lightColorScheme(
    primary = Color(0xFF006D5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2F0E1),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFF3F6374),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFC2E8FC),
    onSecondaryContainer = Color(0xFF001F2A),
    background = Color(0xFFF6F8F7),
    onBackground = Color(0xFF171D1B),
    surface = Color.White,
    onSurface = Color(0xFF171D1B),
    surfaceVariant = Color(0xFFE7ECEA),
    onSurfaceVariant = Color(0xFF404946),
    error = Color(0xFFBA1A1A)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6ADAC2),
    onPrimary = Color(0xFF00382E),
    primaryContainer = Color(0xFF005143),
    onPrimaryContainer = Color(0xFFB2F0E1),
    secondary = Color(0xFFA7CCE0),
    onSecondary = Color(0xFF0A3444),
    background = Color(0xFF101513),
    onBackground = Color(0xFFE0E4E2),
    surface = Color(0xFF171D1B),
    onSurface = Color(0xFFE0E4E2),
    surfaceVariant = Color(0xFF28312E),
    onSurfaceVariant = Color(0xFFBEC9C4)
)

@Composable
fun YoplistTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
