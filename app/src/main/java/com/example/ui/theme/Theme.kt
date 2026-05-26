package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = DeepObsidian,
    secondary = NeonIndigo,
    onSecondary = Color.White,
    tertiary = CyberMagenta,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = Color.White,
    surface = DarkSurface,
    onSurface = Color.White,
    surfaceVariant = GrayDark,
    onSurfaceVariant = GrayLight,
    outline = BorderColor
)

private val LightColorScheme = lightColorScheme(
    primary = CyberTeal,
    onPrimary = Color.White,
    secondary = NeonIndigo,
    onSecondary = Color.White,
    tertiary = CyberMagenta,
    onTertiary = Color.White,
    background = SlateBackground,
    onBackground = DeepObsidian,
    surface = SlateSurface,
    onSurface = DeepObsidian,
    surfaceVariant = CyberTealLight,
    onSurfaceVariant = DeepObsidian,
    outline = Color(0xFFD0D7DE)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Default to dark for immersive tech vibe
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
