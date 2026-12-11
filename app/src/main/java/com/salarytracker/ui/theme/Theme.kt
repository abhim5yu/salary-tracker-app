package com.salarytracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = NeonLimeDim,
    onPrimary = Color.White,
    secondary = InkSecondary,
    background = BentoBackground,
    surface = BentoCardSurface,
    onBackground = InkPrimary,
    onSurface = InkPrimary,
    outline = BentoBorder
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4CD9C8),
    onPrimary = Color(0xFF003731),
    secondary = InkSecondaryDark,
    background = BentoBackgroundDark,
    surface = BentoCardSurfaceDark,
    onBackground = InkPrimaryDark,
    onSurface = InkPrimaryDark,
    outline = BentoBorderDark
)

@Composable
fun SalaryTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
