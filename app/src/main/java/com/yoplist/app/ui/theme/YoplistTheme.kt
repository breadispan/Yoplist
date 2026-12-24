package com.yoplist.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.isSystemInDarkTheme

/**
 * Paleta desaturada de etiquetas (FASE 6). Exclusiva para colores de tags.
 */
val TagPalette = listOf(
    0xFFD8A7A7,
    0xFFC68F82,
    0xFFA8BBCB,
    0xFF899EAD,
    0xFFE8D9A8,
    0xFFE9DFAF,
    0xFFC5B4D8,
    0xFFB69AAA,
    0xFFA3B18A,
    0xFFAFC8B5
)

/** Colores fijos especificados por la UI (no derivan del tema). */
object YoplistColors {
    val InputBarBackground = Color(0xFFDEDEDE)
    val CardSelected = Color(0xFFE8EAF6)
    val CardDoubleTapFlash = Color(0xFFFFEBEE)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B5F66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDEDEDE),
    onPrimaryContainer = Color(0xFF1C1D20),
    secondary = Color(0xFF5C6470),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E4E8),
    onSecondaryContainer = Color(0xFF1F2429),
    background = Color(0xFFF6F7F8),
    onBackground = Color(0xFF1A1C1E),
    surface = Color.White,
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFE4E6E9),
    onSurfaceVariant = Color(0xFF44474C),
    error = Color(0xFFBA1A1A)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC4C6CC),
    onPrimary = Color(0xFF2D2F35),
    primaryContainer = Color(0xFF3A3D43),
    onPrimaryContainer = Color(0xFFE0E2E6),
    secondary = Color(0xFFBAC6D4),
    onSecondary = Color(0xFF23303C),
    background = Color(0xFF121316),
    onBackground = Color(0xFFE2E2E5),
    surface = Color(0xFF1A1C1E),
    onSurface = Color(0xFFE2E2E5),
    surfaceVariant = Color(0xFF2B2E33),
    onSurfaceVariant = Color(0xFFC4C6CC)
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
