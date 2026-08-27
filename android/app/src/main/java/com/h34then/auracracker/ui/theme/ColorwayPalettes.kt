package com.h34then.auracracker.ui.theme

import androidx.compose.ui.graphics.Color

data class AuraPalette(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val primary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onPrimary: Color,
    val error: Color,
    val outline: Color,
    val success: Color,
    val warning: Color,
)

fun paletteFor(colorway: AuraColorway, lowStimulation: Boolean): AuraPalette {
    val base = when (colorway) {
        AuraColorway.CIRCE -> AuraPalette(
            background = Color(0xFF0E0B16),
            surface = Color(0xFF1A1228),
            surfaceVariant = Color(0xFF251B3D),
            primary = Color(0xFFB388FF),
            primaryContainer = Color(0xFF4A148C),
            secondary = Color(0xFF80CBC4),
            onBackground = Color(0xFFE8DEF8),
            onSurface = Color(0xFFE8DEF8),
            onPrimary = Color(0xFF1A0033),
            error = Color(0xFFFF8A80),
            outline = Color(0xFF6B5B8A),
            success = Color(0xFF69F0AE),
            warning = Color(0xFFFFD54F),
        )
        AuraColorway.GHOST -> AuraPalette(
            background = Color(0xFF0A0F14),
            surface = Color(0xFF121A22),
            surfaceVariant = Color(0xFF1C2834),
            primary = Color(0xFF7DD3FC),
            primaryContainer = Color(0xFF0C4A6E),
            secondary = Color(0xFF94A3B8),
            onBackground = Color(0xFFE2E8F0),
            onSurface = Color(0xFFCBD5E1),
            onPrimary = Color(0xFF0F172A),
            error = Color(0xFFF87171),
            outline = Color(0xFF475569),
            success = Color(0xFF4ADE80),
            warning = Color(0xFFFBBF24),
        )
        AuraColorway.TERMINAL_KITTIE -> AuraPalette(
            background = Color(0xFF0D0D0D),
            surface = Color(0xFF141414),
            surfaceVariant = Color(0xFF1F1F1F),
            primary = Color(0xFF00FF41),
            primaryContainer = Color(0xFF003B00),
            secondary = Color(0xFFFF6EC7),
            onBackground = Color(0xFF00FF41),
            onSurface = Color(0xFFB8FFB8),
            onPrimary = Color(0xFF000000),
            error = Color(0xFFFF4444),
            outline = Color(0xFF2E7D32),
            success = Color(0xFF00E676),
            warning = Color(0xFFFFEB3B),
        )
        AuraColorway.NIGHT_CITY -> AuraPalette(
            background = Color(0xFF0B0014),
            surface = Color(0xFF160022),
            surfaceVariant = Color(0xFF240033),
            primary = Color(0xFFFF0080),
            primaryContainer = Color(0xFF660033),
            secondary = Color(0xFF00E5FF),
            onBackground = Color(0xFFFCE4FF),
            onSurface = Color(0xFFE1BEE7),
            onPrimary = Color(0xFF1A0011),
            error = Color(0xFFFF5252),
            outline = Color(0xFF9C27B0),
            success = Color(0xFF18FFFF),
            warning = Color(0xFFFFEA00),
        )
        AuraColorway.EVA_COMMAND -> AuraPalette(
            background = Color(0xFF1A0505),
            surface = Color(0xFF2B0A0A),
            surfaceVariant = Color(0xFF3D1212),
            primary = Color(0xFFFF5722),
            primaryContainer = Color(0xFFBF360C),
            secondary = Color(0xFFFFAB40),
            onBackground = Color(0xFFFFCCBC),
            onSurface = Color(0xFFFFE0B2),
            onPrimary = Color(0xFF1A0505),
            error = Color(0xFFFF1744),
            outline = Color(0xFF8D6E63),
            success = Color(0xFF76FF03),
            warning = Color(0xFFFFD740),
        )
    }
    return if (lowStimulation) desaturatePalette(base) else base
}

private fun desaturatePalette(palette: AuraPalette): AuraPalette = palette.copy(
    primary = blendTowardGray(palette.primary, 0.35f),
    secondary = blendTowardGray(palette.secondary, 0.35f),
    success = blendTowardGray(palette.success, 0.4f),
    warning = blendTowardGray(palette.warning, 0.4f),
    onBackground = blendTowardGray(palette.onBackground, 0.15f),
    onSurface = blendTowardGray(palette.onSurface, 0.15f),
)

private fun blendTowardGray(color: Color, amount: Float): Color {
    val gray = 0.75f
    return Color(
        red = color.red + (gray - color.red) * amount,
        green = color.green + (gray - color.green) * amount,
        blue = color.blue + (gray - color.blue) * amount,
        alpha = color.alpha,
    )
}
