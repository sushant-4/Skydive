package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.AccentPreset

val JarvisShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun buildJarvisColorScheme(accent: AccentPreset): ColorScheme {
    val (primary, primaryContainer, secondary, secondaryContainer) = when (accent) {
        AccentPreset.CYAN_VIOLET -> Quad(ElectricCyan, CyanContainer, NeuralViolet, VioletContainer)
        AccentPreset.AMBER_SLATE -> Quad(AmberTactical, AmberContainer, ElectricCyan, CyanContainer)
        AccentPreset.EMERALD_CYAN -> Quad(EmeraldTelemetry, EmeraldContainer, ElectricCyan, CyanContainer)
        AccentPreset.VIOLET_ROSE -> Quad(NeuralViolet, VioletContainer, RosePulse, RoseContainer)
    }

    return darkColorScheme(
        primary = primary,
        onPrimary = ObsidianVoid,
        primaryContainer = primaryContainer,
        onPrimaryContainer = IceWhite,
        secondary = secondary,
        onSecondary = ObsidianVoid,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = IceWhite,
        tertiary = StatusSpeaking,
        onTertiary = ObsidianVoid,
        background = ObsidianVoid,
        onBackground = IceWhite,
        surface = ObsidianSurface,
        onSurface = IceWhite,
        surfaceVariant = ObsidianElevated,
        onSurfaceVariant = SteelMuted,
        surfaceContainerLowest = ObsidianVoid,
        surfaceContainerLow = ObsidianDeep,
        surfaceContainer = ObsidianSurface,
        surfaceContainerHigh = ObsidianElevated,
        surfaceContainerHighest = Color(0xFF1A273D),
        outline = ObsidianBorder,
        outlineVariant = Color(0xFF1A2538),
        error = StatusError,
        onError = ObsidianVoid,
        errorContainer = Color(0xFF3D0D1A),
        onErrorContainer = Color(0xFFFFD8DF)
    )
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun JarvisXTheme(
    accentPreset: AccentPreset = AccentPreset.CYAN_VIOLET,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = buildJarvisColorScheme(accentPreset),
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content
    )
}
