package com.flacify.music.core.designsystem.theme

import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/**
 * FLACify Unified Motion & Physics Token System
 *
 * Centralizes one consistent physical world across the entire app:
 * - Exponential ease-out (0.22, 1, 0.36, 1) for crisp, velvety interactive responses.
 * - Asymmetric enter/exit timing (exits clear 25–30% faster than entrances).
 * - Critically damped snappy/spatial springs with zero cartoonish bounce.
 * - System Reduce Motion awareness via [LocalReducedMotion].
 */
@Immutable
data class FlacifyMotion(
    val durationMicro: Int = 150,
    val durationMicroExit: Int = 110,
    val durationFast: Int = 160,
    val durationNormal: Int = 240,
    val durationPanel: Int = 240,
    val durationPanelExit: Int = 175,
    val durationOverlay: Int = 280,
    val durationOverlayExit: Int = 200,
    val durationSlow: Int = 380,

    val easeOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),

    val fastTween: AnimationSpec<Float> = tween(
        durationMillis = 150,
        easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    ),
    val normalTween: AnimationSpec<Float> = tween(
        durationMillis = 240,
        easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    ),
    val slowTween: AnimationSpec<Float> = tween(
        durationMillis = 380,
        easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    ),

    /** Snappy UI spring for buttons, indicators, and press releases (no bounce). */
    val snappySpring: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    ),
    /** Fluid spatial spring for sheets, drawers, and gesture settle momentum. */
    val spatialSpring: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    ),
    val springGentle: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    ),
    val springResponsive: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
)

val DefaultFlacifyMotion = FlacifyMotion()

/** CompositionLocal exposing Android system Reduce Motion (animator scale == 0). */
val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberIsReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}
