package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = CadCyan,
    onPrimary = MidnightObsidian,
    primaryContainer = Color(0xFF0E3A4C),
    onPrimaryContainer = Color(0xFFBFF4FC),
    secondary = CinemaAmber,
    onSecondary = MidnightObsidian,
    secondaryContainer = Color(0xFF452B06),
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = AnimeViolet,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF3A1A5E),
    onTertiaryContainer = Color(0xFFF3E8FF),
    background = MidnightObsidian,
    onBackground = InkLight,
    surface = SlateStudio,
    onSurface = InkLight,
    surfaceVariant = BlueprintSurface,
    onSurfaceVariant = MutedSlate,
    surfaceContainerLow = SlateStudio,
    surfaceContainer = BlueprintSurface,
    surfaceContainerHigh = ElevatedPanel,
    outline = BlueprintGridLine,
    error = CoralError,
    onError = MidnightObsidian
)

private val LightColorScheme = lightColorScheme(
    primary = CadCyanDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = CinemaAmberDark,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = AnimeViolet,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF3E8FF),
    onTertiaryContainer = Color(0xFF3B0764),
    background = VellumBackground,
    onBackground = InkDark,
    surface = VellumSurface,
    onSurface = InkDark,
    surfaceVariant = VellumContainer,
    onSurfaceVariant = SlateMutedDark,
    surfaceContainerLow = VellumSurface,
    surfaceContainer = VellumContainer,
    surfaceContainerHigh = Color(0xFFD8E5F7),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFE11D48),
    onError = Color.White
)

@Composable
fun CineCadTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
