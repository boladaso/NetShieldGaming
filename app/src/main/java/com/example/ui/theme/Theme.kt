package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TacticalDarkColorScheme = darkColorScheme(
    primary = EmeraldShield,
    onPrimary = EmeraldShieldDark,
    primaryContainer = EmeraldShieldContainer,
    onPrimaryContainer = EmeraldShield,
    secondary = TacticalCyan,
    onSecondary = TacticalCyanDark,
    secondaryContainer = TacticalCyanContainer,
    onSecondaryContainer = TacticalCyan,
    tertiary = SignalAmber,
    onTertiary = ObsidianDeep,
    tertiaryContainer = SignalAmberContainer,
    onTertiaryContainer = SignalAmber,
    error = CrimsonLock,
    onError = ObsidianDeep,
    errorContainer = CrimsonLockContainer,
    onErrorContainer = CrimsonLock,
    background = ObsidianDeep,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianDeep,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianContainer,
    surfaceContainerHigh = ObsidianContainerHigh,
    surfaceContainerHighest = ObsidianOutline,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle
)

val TacticalShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun NetShieldTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TacticalDarkColorScheme,
        typography = Typography,
        shapes = TacticalShapes,
        content = content
    )
}
