package com.flacify.music.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * FLACify Swiss Editorial Typography
 * High-contrast scale inspired by Tacto, Fabrica, and Katie Hunter:
 * oversized tight-tracked display headlines paired with whisper-quiet metadata.
 */
@Immutable
data class FlacifyTypography(
    val displayHero: TextStyle,
    val heading1: TextStyle,
    val heading2: TextStyle,
    val bodyLarge: TextStyle,
    val bodyMedium: TextStyle,
    val caption: TextStyle,
    val button: TextStyle,

    val display: TextStyle = displayHero,
    val appScreenTitle: TextStyle = displayHero,
    val albumTitle: TextStyle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.5.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.25).sp
    ),
    val playlistTitle: TextStyle = heading2,
    val songTitle: TextStyle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 15.5.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.3).sp
    ),
    val artistName: TextStyle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        letterSpacing = (-0.05).sp
    ),
    val albumMetadata: TextStyle = caption,
    val sectionHeading: TextStyle = heading2,
    val playerSongTitle: TextStyle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.7).sp
    ),
    val playerArtistName: TextStyle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.2).sp
    ),
    val playbackTimestamp: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    ),
    val trackDuration: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = "tnum"
    ),
    val microLabel: TextStyle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    ),
    val primaryButton: TextStyle = button,
    val settingsDescription: TextStyle = bodyMedium,
    val navigationLabel: TextStyle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = (-0.15).sp
    ),

    // Aliases
    val screenTitle: TextStyle = heading1,
    val sectionTitle: TextStyle = heading2,
    val primaryContent: TextStyle = bodyLarge,
    val primaryContentBold: TextStyle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.3).sp
    ),
    val secondaryContent: TextStyle = bodyMedium,
    val metadata: TextStyle = caption,
    val playbackTimer: TextStyle = playbackTimestamp
)

val DefaultFlacifyTypography = FlacifyTypography(
    displayHero = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        lineHeight = 48.sp,
        letterSpacing = (-2.0).sp
    ),
    heading1 = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-1.1).sp
    ),
    heading2 = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.5).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.25).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.1).sp
    ),
    caption = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.sp
    ),
    button = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.15).sp
    )
)

val MaterialTypographyBridge = Typography(
    headlineLarge = DefaultFlacifyTypography.displayHero,
    headlineMedium = DefaultFlacifyTypography.heading1,
    titleLarge = DefaultFlacifyTypography.heading2,
    bodyLarge = DefaultFlacifyTypography.bodyLarge,
    bodyMedium = DefaultFlacifyTypography.bodyMedium,
    labelLarge = DefaultFlacifyTypography.button,
    labelSmall = DefaultFlacifyTypography.caption
)
