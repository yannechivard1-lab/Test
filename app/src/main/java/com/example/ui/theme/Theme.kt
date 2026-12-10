package com.example.ui.theme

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
    primary = InkIndigo,
    onPrimary = Color.White,
    primaryContainer = InkIndigoSoft,
    onPrimaryContainer = InkIndigoDark,
    secondary = WarmAmber,
    onSecondary = Color.White,
    secondaryContainer = WarmAmberContainer,
    onSecondaryContainer = WarmAmberDark,
    tertiary = SageGreen,
    onTertiary = Color.White,
    tertiaryContainer = SageGreenContainer,
    onTertiaryContainer = Color(0xFF052E16),
    background = CreamBackground,
    onBackground = CharcoalInk,
    surface = PaperWhite,
    onSurface = CharcoalInk,
    surfaceVariant = PaperTonal,
    onSurfaceVariant = MutedSlate,
    outline = RuledLine,
    outlineVariant = Color(0xFFD6CFC2),
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColors = darkColorScheme(
    primary = NightIndigoPrimary,
    onPrimary = InkIndigoDark,
    primaryContainer = NightIndigoContainer,
    onPrimaryContainer = InkIndigoSoft,
    secondary = NightAmber,
    onSecondary = Color(0xFF451A03),
    secondaryContainer = NightAmberContainer,
    onSecondaryContainer = WarmAmberContainer,
    tertiary = Color(0xFF86EFAC),
    onTertiary = Color(0xFF052E16),
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = SageGreenContainer,
    background = NightCanvas,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightMuted,
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = CrimsonContainer
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FicheCahierTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
