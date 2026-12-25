package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AeroLinkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = InkInverse,
    primaryContainer = NeonCyanDim,
    onPrimaryContainer = InkPrimary,
    secondary = EmeraldSafe,
    onSecondary = InkInverse,
    secondaryContainer = EmeraldGlow,
    onSecondaryContainer = EmeraldBright,
    tertiary = AmberWarn,
    onTertiary = InkInverse,
    error = AlertRed,
    onError = InkPrimary,
    errorContainer = AlertRedDark,
    onErrorContainer = InkPrimary,
    background = ObsidianSlate,
    onBackground = InkPrimary,
    surface = CockpitPanel,
    onSurface = InkPrimary,
    surfaceVariant = CockpitPanelElevated,
    onSurfaceVariant = InkSecondary,
    outline = CockpitBorder,
    outlineVariant = CockpitBorderBright,
)

private val AeroLinkShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

@Composable
fun AeroLinkTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = AeroLinkColorScheme,
        typography = AeroLinkTypography,
        shapes = AeroLinkShapes,
        content = content,
    )
}
