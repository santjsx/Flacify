package com.flacify.music.core.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.designsystem.theme.rememberSmoothPlaybackProgress
import kotlin.math.abs

/**
 * Audiophile High-Precision Aura Scrubber.
 *
 * Features:
 * - Smooth 60–120 FPS linear glide between playback updates (instant snap on seek/track change)
 * - Rounded cobalt -> azure -> ice-cyan gradient fill (3dp resting -> 6dp dragging)
 * - Crisp playhead bead that expands with a subtle translucent halo while scrubbing
 * - Full 48dp invisible touch target + clamped thumb bounds + TalkBack semantics
 */
@Composable
fun HighPrecisionScrubber(
    currentPositionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    trackKey: Any = durationMs,
    trackColor: Color = FlacifyTheme.colors.divider,
    @Suppress("UNUSED_PARAMETER") progressColor: Color = FlacifyTheme.colors.primaryText,
    textColor: Color = FlacifyTheme.colors.tertiaryText
) {
    val isDark = FlacifyTheme.colors.isDark
    val barBrush = FlacifyAura.barBrush(isDark)
    val headColor = FlacifyAura.headColor(isDark)
    val haloColor = FlacifyAura.haloColor(isDark)

    var isDragging by remember { mutableStateOf(false) }
    var dragProgressFraction by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val rawFraction = if (durationMs > 0L) {
        (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val smoothFraction = rememberSmoothPlaybackProgress(
        targetFraction = rawFraction,
        resetKey = trackKey
    )
    val activeFraction = if (isDragging) dragProgressFraction else smoothFraction

    val scrubberHeight by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 3.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "scrubberHeight"
    )

    val beadSize by animateDpAsState(
        targetValue = if (isDragging) 12.dp else 6.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "scrubberBeadSize"
    )

    val haloAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.28f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "scrubberHaloAlpha"
    )

    val displayedElapsedMs = if (isDragging) {
        (dragProgressFraction * durationMs).toLong()
    } else {
        currentPositionMs
    }
    val remainingMs = (durationMs - displayedElapsedMs).coerceAtLeast(0L)

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .semantics {
                    contentDescription = "Playback progress"
                    progressBarRangeInfo = ProgressBarRangeInfo(activeFraction, 0f..1f)
                }
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(durationMs, trackKey) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downX = down.position.x
                        var isSlopPassed = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break

                            if (change.pressed) {
                                val dx = abs(change.position.x - downX)
                                if (!isSlopPassed && dx > viewConfiguration.touchSlop) {
                                    isSlopPassed = true
                                    isDragging = true
                                    dragProgressFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                                }

                                if (isSlopPassed) {
                                    change.consume()
                                    dragProgressFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                                }
                            } else {
                                if (isSlopPassed) {
                                    isDragging = false
                                    change.consume()
                                    val seekTarget = (dragProgressFraction * durationMs).toLong()
                                    onSeek(seekTarget)
                                } else {
                                    change.consume()
                                    val tapFraction = (downX / trackWidthPx).coerceIn(0f, 1f)
                                    val seekTarget = (tapFraction * durationMs).toLong()
                                    onSeek(seekTarget)
                                }
                                break
                            }
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
        // Single GPU Canvas draw layer inside a fixed 24.dp visual slot (zero measure/layout per frame)
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
        ) {
            val centerY = size.height / 2f
            val totalWidthPx = size.width
            val trackHeightPx = scrubberHeight.toPx()
            val trackTop = centerY - trackHeightPx / 2f
            val corner = androidx.compose.ui.geometry.CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

            // Track background
            drawRoundRect(
                color = trackColor.copy(alpha = if (isDark) 0.85f else 0.75f),
                topLeft = androidx.compose.ui.geometry.Offset(0f, trackTop),
                size = androidx.compose.ui.geometry.Size(totalWidthPx, trackHeightPx),
                cornerRadius = corner
            )

            // Smooth gradient progress fill
            val fillWidth = (totalWidthPx * activeFraction.coerceIn(0f, 1f)).coerceAtLeast(0f)
            if (fillWidth > 0.5f) {
                drawRoundRect(
                    brush = barBrush,
                    topLeft = androidx.compose.ui.geometry.Offset(0f, trackTop),
                    size = androidx.compose.ui.geometry.Size(fillWidth, trackHeightPx),
                    cornerRadius = corner
                )
            }

            val beadRadiusPx = beadSize.toPx() / 2f
            val minCenter = beadRadiusPx
            val maxCenter = (totalWidthPx - beadRadiusPx).coerceAtLeast(minCenter)
            val thumbCenterX = (totalWidthPx * activeFraction.coerceIn(0f, 1f)).coerceIn(minCenter, maxCenter)

            // Soft translucent halo ring when scrubbing
            if (haloAlpha > 0.01f) {
                drawCircle(
                    color = haloColor.copy(alpha = haloAlpha),
                    radius = 12.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(thumbCenterX, centerY)
                )
            }

            // Crisp playhead bead
            if (activeFraction > 0.001f || isDragging) {
                drawCircle(
                    color = headColor,
                    radius = beadRadiusPx,
                    center = androidx.compose.ui.geometry.Offset(thumbCenterX, centerY)
                )
            }
        }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatDuration(displayedElapsedMs),
                style = FlacifyTheme.typography.playbackTimer,
                color = if (isDragging) FlacifyTheme.colors.primaryText else textColor
            )
            Text(
                text = "-${formatDuration(remainingMs)}",
                style = FlacifyTheme.typography.playbackTimer,
                color = if (isDragging) FlacifyTheme.colors.primaryText else textColor
            )
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}
