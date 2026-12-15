package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MitubeDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = OnNeonCyan,
    primaryContainer = NeonCyanContainer,
    onPrimaryContainer = NeonCyan,
    secondary = StudioAmber,
    onSecondary = OnStudioAmber,
    secondaryContainer = StudioAmberContainer,
    onSecondaryContainer = StudioAmberBright,
    tertiary = VerifiedEmerald,
    onTertiary = OnVerifiedEmerald,
    tertiaryContainer = VerifiedEmeraldContainer,
    onTertiaryContainer = VerifiedEmerald,
    error = AlertCrimson,
    onError = OnAlertCrimson,
    errorContainer = AlertCrimsonContainer,
    onErrorContainer = AlertCrimson,
    background = StudioObsidian,
    onBackground = InkPrimary,
    surface = StudioSurface,
    onSurface = InkPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioDeepSlate,
    surfaceContainer = StudioSurface,
    surfaceContainerHigh = StudioSurfaceElevated,
    surfaceContainerHighest = StudioSurfaceBright,
    outline = StudioOutline,
    outlineVariant = StudioOutlineBright
)

val MitubeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MitubeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MitubeDarkColorScheme,
        typography = MitubeTypography,
        shapes = MitubeShapes,
        content = content
    )
}
