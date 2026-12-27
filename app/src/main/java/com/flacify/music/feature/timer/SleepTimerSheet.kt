package com.flacify.music.feature.timer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.core.audio.timer.SleepTimerManager
import com.flacify.music.core.audio.timer.SleepTimerState
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.ui.component.FlacifyAuraPanel
import com.flacify.music.core.ui.component.FlacifyGlassDialog
import com.flacify.music.core.ui.component.FlacifyGlassTextField
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private const val RULER_MIN_MINUTES = 5
private const val RULER_MAX_MINUTES = 120
private const val RULER_STEP_MINUTES = 5
private const val RULER_TOTAL_TICKS = (RULER_MAX_MINUTES - RULER_MIN_MINUTES) / RULER_STEP_MINUTES // 23

/**
 * Rare precision-instrument Sleep Timer panel:
 * full-canvas aura backdrop, giant tabular readout, mathematically locked calibrated
 * tick ruler (labels aligned dead-center under every major tick), smooth depleting
 * active aura bar, and an uncrowded thumb-arc anchor rail safely above system insets.
 */
@Composable
fun SleepTimerSheet(
    timerManager: SleepTimerManager,
    onDismiss: () -> Unit
) {
    val timerState by timerManager.timerState.collectAsStateWithLifecycle()
    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val auraBarBrush = FlacifyAura.barBrush(colors.isDark)

    var selectedMinutes by remember { mutableIntStateOf(30) }
    var showCustomDurationDialog by remember { mutableStateOf(false) }
    var customMinutesInput by remember { mutableStateOf("") }

    FlacifyAuraPanel(
        indexLabel = "04 / TIMER",
        onDismiss = onDismiss
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val minBodyHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minBodyHeight)
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sleep timer",
                        style = FlacifyTheme.typography.displayHero.copy(
                            fontSize = 40.sp,
                            lineHeight = 44.sp,
                            letterSpacing = (-1.6).sp,
                            brush = auraTextBrush
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(top = 12.dp)
                    )

            when (val state = timerState) {
                is SleepTimerState.Active -> {
                    val minutes = state.remainingSeconds / 60
                    val seconds = state.remainingSeconds % 60
                    val formattedTime = String.format("%02d:%02d", minutes, seconds)
                    val targetFraction = if (state.totalSeconds > 0L) {
                        (state.remainingSeconds.toFloat() / state.totalSeconds.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val smoothFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(durationMillis = 850, easing = LinearEasing),
                        label = "timerDepleteFraction"
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    ) {
                        Text(
                            text = formattedTime,
                            style = FlacifyTheme.typography.playbackTimestamp.copy(
                                fontSize = 76.sp,
                                lineHeight = 80.sp,
                                letterSpacing = (-3.0).sp,
                                brush = auraTextBrush
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (state.stopAtEndOfTrack) "Stopping at end of track" else "Playback pauses automatically",
                            style = FlacifyTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                        Spacer(modifier = Modifier.height(34.dp))

                        // Smoothly depleting aura hairline progress bar (GPU scaleX, zero layout passes)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(colors.divider)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .graphicsLayer {
                                        scaleX = smoothFraction.coerceIn(0f, 1f)
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                                    }
                                    .clip(CircleShape)
                                    .background(auraBarBrush)
                            )
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "+5 min",
                                style = FlacifyTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = colors.primaryText,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { timerManager.extendTimer(5) }
                                    .padding(vertical = 12.dp, horizontal = 4.dp)
                            )
                            Text(
                                text = "+15 min",
                                style = FlacifyTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = colors.primaryText,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { timerManager.extendTimer(15) }
                                    .padding(vertical = 12.dp, horizontal = 4.dp)
                            )
                            Text(
                                text = "Stop",
                                style = FlacifyTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = colors.error,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable { timerManager.cancelTimer() }
                                    .padding(vertical = 12.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }

                is SleepTimerState.Finished -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp)
                    ) {
                        Text(
                            text = "00:00",
                            style = FlacifyTheme.typography.playbackTimestamp.copy(
                                fontSize = 76.sp,
                                lineHeight = 80.sp,
                                letterSpacing = (-3.0).sp
                            ),
                            color = colors.tertiaryText.copy(alpha = 0.35f),
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Playback paused.",
                            style = FlacifyTheme.typography.bodyLarge,
                            color = colors.secondaryText
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        TimerStartTextButton(
                            label = "Set again →",
                            onClick = { timerManager.startTimer(selectedMinutes) }
                        )
                    }
                }

                SleepTimerState.Inactive -> {
                    // Monumental dial readout + mathematically locked calibrated tick ruler
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = selectedMinutes.toString().padStart(2, '0'),
                                style = FlacifyTheme.typography.playbackTimestamp.copy(
                                    fontSize = 88.sp,
                                    lineHeight = 90.sp,
                                    letterSpacing = (-3.6).sp,
                                    brush = auraTextBrush
                                ),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "min",
                                style = FlacifyTheme.typography.heading2.copy(
                                    fontWeight = FontWeight.Normal
                                ),
                                color = colors.secondaryText,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(34.dp))

                        PrecisionTickRuler(
                            minutes = selectedMinutes,
                            onMinutesChange = { selectedMinutes = it }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        AlignedRulerLabels(
                            selectedMinutes = selectedMinutes,
                            marks = listOf(5, 30, 60, 90, 120)
                        )

                        Spacer(modifier = Modifier.height(36.dp))

                        // Primary CTA + understated End of track trigger on the same thumb rail
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TimerStartTextButton(
                                label = "Start $selectedMinutes min →",
                                onClick = { timerManager.startTimer(selectedMinutes) }
                            )

                            Text(
                                text = "End of track",
                                style = FlacifyTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.secondaryText,
                                maxLines = 1,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable(role = Role.Button) {
                                        timerManager.startTimerForEndOfTrack()
                                    }
                                    .padding(vertical = 14.dp, horizontal = 4.dp)
                            )
                        }
                    }

                    // Clean uncrowded bottom instant-anchor rail (short single-word items)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(15, 30, 60, 90).forEach { m ->
                                val isCurrent = selectedMinutes == m
                                Text(
                                    text = "${m}m",
                                    style = if (isCurrent) {
                                        FlacifyTheme.typography.bodyMedium.copy(brush = auraTextBrush)
                                    } else {
                                        FlacifyTheme.typography.bodyMedium
                                    },
                                    fontWeight = FontWeight.Medium,
                                    color = if (isCurrent) Color.Unspecified else colors.secondaryText,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            selectedMinutes = m
                                            timerManager.startTimer(m)
                                        }
                                        .padding(vertical = 14.dp, horizontal = 6.dp)
                                )
                            }
                            Text(
                                text = "Custom",
                                style = FlacifyTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.tertiaryText,
                                maxLines = 1,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        customMinutesInput = ""
                                        showCustomDurationDialog = true
                                    }
                                    .padding(vertical = 14.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
            }
                }
            }
        }
    }

    if (showCustomDurationDialog) {
        val minutes = customMinutesInput.trim().toIntOrNull()?.takeIf { it in 1..480 }
        var attempted by remember { mutableStateOf(false) }

        FlacifyGlassDialog(
            onDismissRequest = { showCustomDurationDialog = false },
            title = {
                Text("Custom timer", style = FlacifyTheme.typography.heading2, color = colors.primaryText)
            },
            text = {
                FlacifyGlassTextField(
                    value = customMinutesInput,
                    onValueChange = { if (it.length <= 3) customMinutesInput = it },
                    placeholderText = "Minutes (1–480)",
                    errorMessage = if (attempted && minutes == null) "Enter 1–480 minutes." else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showCustomDurationDialog = false },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cancel", color = colors.secondaryText, maxLines = 1)
                }
            },
            confirmButton = {
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(FlacifyTheme.shapes.micro)
                        .background(colors.accent)
                        .clickable {
                            attempted = true
                            if (minutes != null) {
                                timerManager.startTimer(minutes)
                                showCustomDurationDialog = false
                            }
                        }
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Start", color = colors.onAccent, style = FlacifyTheme.typography.primaryButton, maxLines = 1)
                }
            }
        )
    }
}

@Composable
private fun PrecisionTickRuler(
    minutes: Int,
    onMinutesChange: (Int) -> Unit
) {
    val colors = FlacifyTheme.colors
    val headColor = FlacifyAura.headColor(colors.isDark)
    val startColor = FlacifyAura.haloColor(colors.isDark)
    val density = LocalDensity.current
    val edgeInsetPx = with(density) { 4.dp.toPx() }
    var totalWidthPx by remember { mutableFloatStateOf(1f) }

    fun xToMinutes(x: Float): Int {
        val usableWidth = (totalWidthPx - edgeInsetPx * 2f).coerceAtLeast(1f)
        val frac = ((x - edgeInsetPx) / usableWidth).coerceIn(0f, 1f)
        val stepped = (frac * RULER_TOTAL_TICKS).roundToInt()
        return (RULER_MIN_MINUTES + stepped * RULER_STEP_MINUTES)
            .coerceIn(RULER_MIN_MINUTES, RULER_MAX_MINUTES)
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .semantics { contentDescription = "Timer duration ruler, $minutes minutes" }
            .onSizeChanged { totalWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onMinutesChange(xToMinutes(down.position.x))
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (change.pressed) {
                            change.consume()
                            onMinutesChange(xToMinutes(change.position.x))
                        } else {
                            change.consume()
                            break
                        }
                    }
                }
            }
    ) {
        val usableWidth = (size.width - edgeInsetPx * 2f).coerceAtLeast(1f)
        val selectedFrac = ((minutes - RULER_MIN_MINUTES).toFloat() / (RULER_MAX_MINUTES - RULER_MIN_MINUTES).toFloat())
            .coerceIn(0f, 1f)
        val selectedX = edgeInsetPx + usableWidth * selectedFrac
        val baselineY = size.height * 0.85f

        for (i in 0..RULER_TOTAL_TICKS) {
            val tickMinutes = RULER_MIN_MINUTES + i * RULER_STEP_MINUTES
            val x = edgeInsetPx + usableWidth * (i.toFloat() / RULER_TOTAL_TICKS.toFloat())
            val isMajor = tickMinutes % 30 == 0 || tickMinutes == RULER_MIN_MINUTES
            val isMid = tickMinutes % 15 == 0
            val tickHeight = when {
                isMajor -> size.height * 0.56f
                isMid -> size.height * 0.36f
                else -> size.height * 0.22f
            }
            val isActive = x <= selectedX + 1f
            drawLine(
                color = if (isActive) startColor.copy(alpha = if (isMajor) 0.9f else 0.52f) else colors.divider,
                start = Offset(x, baselineY - tickHeight),
                end = Offset(x, baselineY),
                strokeWidth = if (isMajor) 3f else 2f,
                cap = StrokeCap.Round
            )
        }

        // Baseline hairline
        drawLine(
            color = colors.divider,
            start = Offset(edgeInsetPx, baselineY),
            end = Offset(size.width - edgeInsetPx, baselineY),
            strokeWidth = 1f
        )

        // Soft glow behind luminous needle
        drawCircle(
            brush = Brush.radialGradient(
                0f to startColor.copy(alpha = if (colors.isDark) 0.28f else 0.16f),
                1f to Color.Transparent,
                center = Offset(selectedX, size.height * 0.45f),
                radius = 18.dp.toPx()
            ),
            radius = 18.dp.toPx(),
            center = Offset(selectedX, size.height * 0.45f)
        )

        // Luminous needle locked directly onto the exact tick coordinate
        drawLine(
            color = headColor,
            start = Offset(selectedX, size.height * 0.08f),
            end = Offset(selectedX, baselineY + 4f),
            strokeWidth = 5f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Places every calibration label at the exact mathematical x-coordinate of its
 * corresponding tick mark (instead of SpaceBetween, which drifted 30/60/90 off-axis).
 */
@Composable
private fun AlignedRulerLabels(
    selectedMinutes: Int,
    marks: List<Int>
) {
    val colors = FlacifyTheme.colors
    val edgeInset = 4.dp
    val labelBoxWidth = 34.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val usableWidth = (maxWidth - edgeInset * 2).coerceAtLeast(1.dp)
        marks.forEach { mark ->
            val frac = ((mark - RULER_MIN_MINUTES).toFloat() / (RULER_MAX_MINUTES - RULER_MIN_MINUTES).toFloat())
                .coerceIn(0f, 1f)
            val isExact = abs(selectedMinutes - mark) < 3
            val rawOffset = when (mark) {
                marks.first() -> edgeInset
                marks.last() -> maxWidth - edgeInset - labelBoxWidth
                else -> edgeInset + usableWidth * frac - (labelBoxWidth / 2)
            }
            val alignment = when (mark) {
                marks.first() -> TextAlign.Start
                marks.last() -> TextAlign.End
                else -> TextAlign.Center
            }
            Text(
                text = mark.toString(),
                style = FlacifyTheme.typography.playbackTimestamp.copy(
                    fontSize = 10.5.sp,
                    fontWeight = if (isExact) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (isExact) colors.primaryText else colors.tertiaryText,
                textAlign = alignment,
                maxLines = 1,
                modifier = Modifier
                    .width(labelBoxWidth)
                    .offset(x = rawOffset.coerceIn(0.dp, (maxWidth - labelBoxWidth).coerceAtLeast(0.dp)))
            )
        }
    }
}

@Composable
private fun TimerStartTextButton(
    label: String,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val auraHalo = FlacifyAura.haloColor(colors.isDark)
    val flash = remember { Animatable(0f) }
    val glow = maxOf(if (isPressed) 1f else 0f, flash.value)

    Box(
        modifier = Modifier
            .heightIn(min = 52.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    scope.launch {
                        flash.snapTo(1f)
                        flash.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                    }
                    onClick()
                }
            )
            .padding(vertical = 12.dp, horizontal = 2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (glow > 0.01f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val r = size.height * 1.15f
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to auraHalo.copy(alpha = (if (colors.isDark) 0.24f else 0.18f) * glow),
                        1.0f to Color.Transparent,
                        center = Offset(size.width * 0.35f, size.height / 2f),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(size.width * 0.35f, size.height / 2f)
                )
            }
        }
        Text(
            text = label,
            style = FlacifyTheme.typography.heading2.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.6).sp,
                brush = auraTextBrush
            ),
            maxLines = 1
        )
    }
}
