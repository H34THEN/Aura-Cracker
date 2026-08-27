package com.h34then.auracracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalAuraPalette = staticCompositionLocalOf { paletteFor(AuraColorway.CIRCE, false) }

@Composable
fun AuraCrackerTheme(
    colorway: AuraColorway = AuraColorway.CIRCE,
    lowStimulation: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(colorway, lowStimulation)
    val colorScheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = palette.onPrimary,
        primaryContainer = palette.primaryContainer,
        onPrimaryContainer = palette.onBackground,
        secondary = palette.secondary,
        onSecondary = palette.onPrimary,
        background = palette.background,
        onBackground = palette.onBackground,
        surface = palette.surface,
        onSurface = palette.onSurface,
        surfaceVariant = palette.surfaceVariant,
        onSurfaceVariant = palette.onSurface,
        error = palette.error,
        outline = palette.outline,
    )
    CompositionLocalProvider(LocalAuraPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AuraTypography,
            content = content,
        )
    }
}

object AuraSemanticColors {
    val success: Color
        @Composable get() = LocalAuraPalette.current.success

    val warning: Color
        @Composable get() = LocalAuraPalette.current.warning
}
