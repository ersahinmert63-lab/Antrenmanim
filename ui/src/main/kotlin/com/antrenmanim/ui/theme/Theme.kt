package com.antrenmanim.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val GymDarkColorScheme = darkColorScheme(
    primary = GymColors.NeonLime,
    onPrimary = GymColors.OnNeon,
    primaryContainer = GymColors.NeonLimeContainer,
    onPrimaryContainer = GymColors.NeonLime,
    secondary = GymColors.ElectricCyan,
    onSecondary = GymColors.OnNeon,
    secondaryContainer = GymColors.ElectricCyanContainer,
    onSecondaryContainer = GymColors.ElectricCyan,
    tertiary = GymColors.AmberWarning,
    onTertiary = GymColors.OnNeon,
    tertiaryContainer = GymColors.AmberContainer,
    onTertiaryContainer = GymColors.AmberWarning,
    error = GymColors.NeonRed,
    onError = GymColors.TextPrimary,
    errorContainer = GymColors.NeonRedContainer,
    onErrorContainer = GymColors.NeonRed,
    background = GymColors.Background,
    onBackground = GymColors.TextPrimary,
    surface = GymColors.Surface,
    onSurface = GymColors.TextPrimary,
    surfaceVariant = GymColors.SurfaceElevated,
    onSurfaceVariant = GymColors.TextSecondary,
    outline = GymColors.Outline
)

@Composable
fun AntrenmanimTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GymDarkColorScheme,
        typography = GymTypography,
        shapes = GymShapes,
        content = content
    )
}
