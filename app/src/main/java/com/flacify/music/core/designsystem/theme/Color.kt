package com.flacify.music.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Semantic Dark Palette — True OLED pure black with crisp elevation steps
val DarkBackground = Color(0xFF000000)
val DarkSurface = Color(0xFF0A0A0B)
val DarkSurfaceVariant = Color(0xFF141416)
val DarkSurfaceElevated = Color(0xFF1C1C1F)
val DarkPrimaryText = Color(0xFFF2F1EC)
val DarkSecondaryText = Color(0xFFABA99F)
val DarkTertiaryText = Color(0xFF848278)
val DarkDivider = Color(0xFF1E1E21)
val DarkAccent = Color(0xFFF2F1EC)
val DarkActiveState = Color(0xFFF2F1EC)
val DarkDisabledState = Color(0xFF2C2C2E)
val DarkPlaybackProgress = Color(0xFFF2F1EC)
val DarkError = Color(0xFFD9534F)
val DarkWarning = Color(0xFFD49A3A)

// Semantic Light Palette — Tacto / Katie Hunter warm editorial paper
val LightBackground = Color(0xFFECEBE6)
val LightSurface = Color(0xFFF4F3EF)
val LightSurfaceVariant = Color(0xFFE1DFD7)
val LightSurfaceElevated = Color(0xFFFFFFFF)
val LightPrimaryText = Color(0xFF111110)
val LightSecondaryText = Color(0xFF4B4942)
val LightTertiaryText = Color(0xFF65625A)
val LightDivider = Color(0xFFD0CDC3)
val LightAccent = Color(0xFF111110)
val LightActiveState = Color(0xFF111110)
val LightDisabledState = Color(0xFFC5C2B8)
val LightPlaybackProgress = Color(0xFF111110)
val LightError = Color(0xFFB33A3A)
val LightWarning = Color(0xFF9E6B1E)

// Editorial Aura Gradient — Cobalt -> Azure -> Ice Cyan (derived from reference posters)
val DarkAuraStart = Color(0xFF6A7BFF)       // Luminous cobalt (5.52:1 on #0B0B0A)
val DarkAuraMid = Color(0xFF3BB4FF)         // Electric azure (8.59:1 on #0B0B0A)
val DarkAuraEnd = Color(0xFF8EE6FF)         // Ice cyan (13.98:1 on #0B0B0A)

val LightAuraTextStart = Color(0xFF1F2EB8)  // Rich cobalt (8.22:1 on #ECEBE6)
val LightAuraTextMid = Color(0xFF0D5EC9)    // Deep azure (5.08:1 on #ECEBE6)
val LightAuraTextEnd = Color(0xFF0575A1)    // Deep cerulean cyan (4.33–4.65:1)

val LightAuraBarStart = Color(0xFF2D3ED4)   // Crisp royal cobalt
val LightAuraBarMid = Color(0xFF2095F2)     // Vivid sky azure
val LightAuraBarEnd = Color(0xFF3ECBFF)     // Bright cyan sheen

val LightAuraBloomCobalt = Color(0xFF3D4FE0)
val LightAuraBloomAzure = Color(0xFF38B2FF)
val LightAuraBloomCyan = Color(0xFF6DD8FF)

@Immutable
data class FlacifyColors(
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceElevated: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val divider: Color,
    val accent: Color,
    val activeState: Color,
    val disabledState: Color,
    val playbackProgress: Color,
    val error: Color,
    val warning: Color,
    val isDark: Boolean
) {
    // Semantic surface aliases
    val primarySurface: Color get() = surface
    val secondarySurface: Color get() = surfaceVariant
    val elevatedSurface: Color get() = surfaceElevated
    /** High-contrast ink rendered directly atop [accent] fills. */
    val onAccent: Color get() = if (isDark) Color(0xFF000000) else Color(0xFFF4F3EF)
    val accentGradientEnd: Color get() = accent
}
