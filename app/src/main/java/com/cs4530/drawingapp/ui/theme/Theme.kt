package com.cs4530.drawingapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Indigo600,
    onPrimary = Color.White,
    primaryContainer = Indigo100,
    onPrimaryContainer = Indigo900,
    secondary = Coral500,
    onSecondary = Color.White,
    secondaryContainer = Coral100,
    onSecondaryContainer = Color(0xFF5F1414),
    tertiary = Teal500,
    onTertiary = Color.White,
    tertiaryContainer = Teal100,
    onTertiaryContainer = Color(0xFF053B35),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEEF0F6),
    onSurfaceVariant = Slate600,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFBFE),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF1F2F8),
    surfaceContainerHighest = Color(0xFFE8EAF2),
    outline = Slate400,
    outlineVariant = Slate200,
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColors = darkColorScheme(
    primary = Indigo300,
    onPrimary = Indigo900,
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Indigo100,
    secondary = Color(0xFFFF8A8A),
    onSecondary = Color(0xFF5F1414),
    secondaryContainer = Color(0xFF7A2020),
    onSecondaryContainer = Coral100,
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF053B35),
    background = NightBg,
    onBackground = Color(0xFFE5E7EB),
    surface = NightBg,
    onSurface = Color(0xFFE5E7EB),
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = Color(0xFFB4B8CC),
    surfaceContainerLowest = Color(0xFF0B0C18),
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightSurfaceHigh,
    surfaceContainerHighest = Color(0xFF2E3049),
    outline = Color(0xFF6B7090),
    outlineVariant = Color(0xFF34364F)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * App theme. Uses the brand palette instead of the device's dynamic (wallpaper) colors so the
 * app looks the same on every phone. [dynamicColor] is kept for source compatibility and ignored.
 */
@Composable
fun DrawingAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
