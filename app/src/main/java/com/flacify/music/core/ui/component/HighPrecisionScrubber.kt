package com.flacify.music.core.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.designsystem.theme.rememberSmoothPlaybackProgress
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Minimal, flash-free Aura Scrubber.
 *
 * - Pins the displayed fraction to the exact user seek target until ExoPlayer
 *   catches up, eliminating post-release snapback and flashes.
 * - Critically damped, non-bouncy sizing (2.5dp -> 4dp track, 6dp -> 10dp bead).
 * - Full 48dp invisible touch target + clamped thumb bounds + TalkBack semantics.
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

    var isDragging by remember(trackKey) { mutableStateOf(false) }
    var dragProgressFraction by remember(trackKey) { mutableFloatStateOf(0f) }
    var pendingSeekFraction by remember(trackKey) { mutableStateOf<Float?>(null) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    val rawFraction = if (durationMs > 0L) {
        (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    // Clear the pinned target once player position catches up (or after safety timeout)
    LaunchedEffect(pendingSeekFraction, rawFraction) {
        val target = pendingSeekFraction ?: return@LaunchedEffect
        if (abs(rawFraction - target) <= 0.015f) {
            pendingSeekFraction = null
        } else {
            delay(900L)
            pendingSeekFraction = null
        }
    }

    val isManualOverride = isDragging || pendingSeekFraction != null
    val overrideFraction = if (isDragging) dragProgressFraction else (pendingSeekFraction ?: rawFraction)

    // Keep the underlying interpolator locked to the manual position so release never flashes back
    val smoothFraction = rememberSmoothPlaybackProgress(
        targetFraction = if (isManualOverride) overrideFraction else rawFraction,
        resetKey = trackKey,
        snapImmediately = isManualOverride
    )
    val activeFraction = if (isManualOverride) overrideFraction else smoothFraction

    val scrubberHeight by animateDpAsState(
        targetValue = if (isDragging) 4.dp else 2.5.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "scrubberHeight"
    )

    val beadSize by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 6.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "scrubberBeadSize"
    )

    val displayedElapsedMs = if (isManualOverride && durationMs > 0L) {
        (overrideFraction * durationMs).toLong()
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
                                    pendingSeekFraction = null
                                    dragProgressFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                                }

                                if (isSlopPassed) {
                                    change.consume()
                                    dragProgressFraction = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                                }
                            } else {
                                if (isSlopPassed) {
                                    val finalFraction = dragProgressFraction.coerceIn(0f, 1f)
                                    pendingSeekFraction = finalFraction
                                    isDragging = false
                                    change.consume()
                                    onSeek((finalFraction * durationMs).toLong())
                                } else {
                                    change.consume()
                                    val tapFraction = (downX / trackWidthPx).coerceIn(0f, 1f)
                                    pendingSeekFraction = tapFraction
                                    onSeek((tapFraction * durationMs).toLong())
                                }
                                break
                            }
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // Single GPU Canvas draw layer inside a fixed 24.dp visual slot (CLS = 0, zero flash)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            ) {
                val centerY = size.height / 2f
                val totalWidthPx = size.width
                val trackHeightPx = scrubberHeight.toPx()
                val trackTop = centerY - trackHeightPx / 2f
                val corner = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

                drawRoundRect(
                    color = trackColor.copy(alpha = if (isDark) 0.85f else 0.75f),
                    topLeft = Offset(0f, trackTop),
                    size = Size(totalWidthPx, trackHeightPx),
                    cornerRadius = corner
                )

                val clampedFraction = activeFraction.coerceIn(0f, 1f)
                val fillWidth = (totalWidthPx * clampedFraction).coerceAtLeast(0f)
                if (fillWidth > 0.5f) {
                    drawRoundRect(
                        brush = barBrush,
                        topLeft = Offset(0f, trackTop),
                        size = Size(fillWidth, trackHeightPx),
                        cornerRadius = corner
                    )
                }

                val beadRadiusPx = beadSize.toPx() / 2f
                val minCenter = beadRadiusPx
                val maxCenter = (totalWidthPx - beadRadiusPx).coerceAtLeast(minCenter)
                val thumbCenterX = (totalWidthPx * clampedFraction).coerceIn(minCenter, maxCenter)

                if (clampedFraction > 0.001f || isDragging) {
                    drawCircle(
                        color = headColor,
                        radius = beadRadiusPx,
                        center = Offset(thumbCenterX, centerY)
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
