package com.flacify.music.core.designsystem.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * Flat matte editorial surface tokens for sheets, dialogs, cards, and chips.
 * Hairline borders replace glossy glass gradients across both themes.
 */
@Immutable
data class FlacifyGlass(
    val sheetBackground: Brush,
    val dialogBackground: Brush,
    val cardBackground: Brush,
    val chipBackground: Brush,
    val borderLight: BorderStroke,
    val borderSubtle: BorderStroke,
    val topRimHighlight: Brush
)

val DarkGlass = FlacifyGlass(
    sheetBackground = Brush.verticalGradient(
        colors = listOf(DarkSurface, DarkSurface)
    ),
    dialogBackground = Brush.verticalGradient(
        colors = listOf(DarkSurface, DarkSurface)
    ),
    cardBackground = Brush.verticalGradient(
        colors = listOf(DarkSurface, DarkSurface)
    ),
    chipBackground = Brush.verticalGradient(
        colors = listOf(DarkSurfaceVariant, DarkSurfaceVariant)
    ),
    borderLight = BorderStroke(0.75.dp, Color(0xFF26262A)),
    borderSubtle = BorderStroke(0.5.dp, DarkDivider),
    topRimHighlight = Brush.horizontalGradient(
        colors = listOf(DarkDivider, DarkDivider)
    )
)

val LightGlass = FlacifyGlass(
    sheetBackground = Brush.verticalGradient(
        colors = listOf(LightSurface, LightSurface)
    ),
    dialogBackground = Brush.verticalGradient(
        colors = listOf(LightSurface, LightSurface)
    ),
    cardBackground = Brush.verticalGradient(
        colors = listOf(LightSurface, LightSurface)
    ),
    chipBackground = Brush.verticalGradient(
        colors = listOf(LightSurfaceVariant, LightSurfaceVariant)
    ),
    borderLight = BorderStroke(0.75.dp, Color(0xFFC7C4BA)),
    borderSubtle = BorderStroke(0.5.dp, LightDivider),
    topRimHighlight = Brush.horizontalGradient(
        colors = listOf(LightDivider, LightDivider)
    )
)

/**
 * Subtle tactile press scale animation (no haptics).
 */
fun Modifier.bounceClick(
    scaleDown: Float = 0.97f,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null
): Modifier = composed {
    var isPressed by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) scaleDown else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pressScale"
    )

    val scaledModifier = this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val clickablePressed by interactionSource.collectIsPressedAsState()
        LaunchedEffect(clickablePressed) {
            isPressed = clickablePressed
        }
        scaledModifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
    } else {
        scaledModifier.pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                isPressed = true
                waitForUpOrCancellation()
                isPressed = false
            }
        }
    }
}
