package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KvestomaniaColorScheme = darkColorScheme(
    primary = LanternGold,
    onPrimary = OnLanternGold,
    primaryContainer = GoldContainer,
    onPrimaryContainer = LanternGold,
    secondary = CoralRose,
    onSecondary = OnCoralRose,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = CoralRose,
    tertiary = StarlightTeal,
    onTertiary = OnStarlightTeal,
    tertiaryContainer = TealContainer,
    onTertiaryContainer = StarlightTeal,
    background = MidnightCanvas,
    onBackground = WarmIvory,
    surface = PlumSurface,
    onSurface = WarmIvory,
    surfaceVariant = PlumSurfaceHigh,
    onSurfaceVariant = MutedLavender,
    surfaceContainerLowest = MidnightCanvas,
    surfaceContainerLow = PlumSurface,
    surfaceContainer = PlumSurfaceHigh,
    surfaceContainerHigh = PlumSurfaceHighest,
    surfaceContainerHighest = PlumSurfaceHighest,
    outline = PlumOutline,
    outlineVariant = PlumOutlineSoft,
    error = DangerRed,
    onError = OnCoralRose
)

private val KvestomaniaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KvestomaniaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KvestomaniaColorScheme,
        typography = AppTypography,
        shapes = KvestomaniaShapes,
        content = content
    )
}
