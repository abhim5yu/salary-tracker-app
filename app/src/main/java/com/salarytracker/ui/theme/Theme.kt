package com.salarytracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
    primary = NeonLimeDim,
    background = BentoBackground,
    surface = BentoCardSurface,
    onBackground = InkPrimary,
    onSurface = InkPrimary,
    secondary = InkSecondary,
    outline = BentoBorder
)

private val DarkColors = darkColorScheme(
    primary = NeonLime,
    background = BentoBackgroundDark,
    surface = BentoCardSurfaceDark,
    onBackground = InkPrimaryDark,
    onSurface = InkPrimaryDark,
    secondary = InkSecondaryDark,
    outline = BentoBorderDark
)

@Composable
fun SalaryTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        content = content
    )
}
