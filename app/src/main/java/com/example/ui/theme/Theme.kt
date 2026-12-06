package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val StrikeZoneColorScheme = darkColorScheme(
    primary = TacticalAmber,
    onPrimary = ObsidianVoid,
    primaryContainer = TacticalAmberContainer,
    onPrimaryContainer = TacticalAmberLight,
    secondary = RadarEmerald,
    onSecondary = ObsidianVoid,
    secondaryContainer = RadarEmeraldContainer,
    onSecondaryContainer = TitaniumWhite,
    tertiary = TacticalSilver,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TitaniumWhite,
    surface = TacticalSlate,
    onSurface = TitaniumWhite,
    surfaceVariant = ElevatedBunker,
    onSurfaceVariant = TacticalSilver,
    outline = SteelBorder,
    error = CrimsonAlert,
    onError = TitaniumWhite,
    errorContainer = CrimsonAlertContainer,
    onErrorContainer = TitaniumWhite
)

private val StrikeZoneShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun StrikeZoneTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StrikeZoneColorScheme,
        typography = StrikeZoneTypography,
        shapes = StrikeZoneShapes,
        content = content
    )
}
