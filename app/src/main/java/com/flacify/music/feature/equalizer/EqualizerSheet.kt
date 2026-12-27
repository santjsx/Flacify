package com.flacify.music.feature.equalizer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.core.audio.equalizer.EqualizerBand
import com.flacify.music.core.audio.equalizer.EqualizerController
import com.flacify.music.core.designsystem.theme.DarkAuraEnd
import com.flacify.music.core.designsystem.theme.DarkAuraMid
import com.flacify.music.core.designsystem.theme.DarkAuraStart
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.designsystem.theme.LightAuraBarEnd
import com.flacify.music.core.designsystem.theme.LightAuraBarMid
import com.flacify.music.core.designsystem.theme.LightAuraBarStart
import com.flacify.music.core.ui.component.FlacifyAuraPanel
import kotlin.math.abs

/**
 * Braun / Teenage Engineering inspired vertical studio console Equalizer:
 * full-canvas aura backdrop, typographic Active/Bypass toggle, soft fade-masked
 * preset strip, compact calibrated vertical bipolar fader bank (with vertical
 * page scroll and horizontal multi-band scroll), and a clean Bass boost strip.
 */
@Composable
fun EqualizerSheet(
    equalizerController: EqualizerController,
    onDismiss: () -> Unit
) {
    val uiState by equalizerController.uiState.collectAsStateWithLifecycle()
    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val auraBarBrush = FlacifyAura.barBrush(colors.isDark)
    val auraVertBrush = FlacifyAura.verticalBarBrush(colors.isDark)

    FlacifyAuraPanel(
        indexLabel = "03 / EQ",
        onDismiss = onDismiss,
        trailingActionLabel = if (uiState.isAvailable && uiState.isEnabled) "Flat" else null,
        onTrailingAction = if (uiState.isAvailable && uiState.isEnabled) {
            {
                uiState.bands.forEach { band ->
                    equalizerController.setBandLevel(band.index, 0)
                }
                if (uiState.isBassBoostSupported) {
                    equalizerController.setBassBoost(0)
                }
            }
        } else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            // Oversized heading + typographic Active/Bypass state toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "Equalizer",
                    style = FlacifyTheme.typography.displayHero.copy(
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                        letterSpacing = (-1.6).sp,
                        brush = auraTextBrush
                    ),
                    maxLines = 1
                )

                ConsolePowerToggle(
                    enabled = uiState.isEnabled,
                    onToggle = { equalizerController.setEnabled(!uiState.isEnabled) }
                )
            }

            if (!uiState.isAvailable) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 96.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column {
                        Text(
                            text = "Unavailable.",
                            style = FlacifyTheme.typography.displayHero.copy(
                                fontSize = 48.sp,
                                letterSpacing = (-2.0).sp
                            ),
                            color = colors.tertiaryText.copy(alpha = 0.35f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Hardware equalizer is not supported on this output.",
                            style = FlacifyTheme.typography.bodyMedium,
                            color = colors.secondaryText
                        )
                    }
                }
            } else {
                // Soft fade-masked horizontal preset strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    contentPadding = PaddingValues(start = 24.dp, end = 40.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val fadePx = 36.dp.toPx().coerceAtMost(size.width * 0.18f)
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color.Black,
                                    (1f - fadePx / size.width).coerceIn(0.75f, 1f) to Color.Black,
                                    1f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                ) {
                    items(uiState.availablePresets) { preset ->
                        val isSelected = preset == uiState.currentPreset
                        val activeStyle = isSelected && uiState.isEnabled
                        Column(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(enabled = uiState.isEnabled) {
                                    equalizerController.setPreset(preset)
                                },
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = preset,
                                style = if (activeStyle) {
                                    FlacifyTheme.typography.bodyMedium.copy(brush = auraTextBrush)
                                } else {
                                    FlacifyTheme.typography.bodyMedium
                                },
                                fontWeight = FontWeight.Medium,
                                color = when {
                                    activeStyle -> Color.Unspecified
                                    !uiState.isEnabled -> colors.tertiaryText.copy(alpha = 0.45f)
                                    else -> colors.tertiaryText
                                },
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(2.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (activeStyle) auraBarBrush else SolidColor(Color.Transparent)
                                    )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    thickness = 0.5.dp,
                    color = colors.divider
                )

                // Compact, calibrated vertical studio fader module (never stretched full-screen)
                val faderTrackHeight = 232.dp
                val maxDb = (uiState.bands.firstOrNull()?.maxLevelMilliBel ?: 1500) / 100
                val minDb = (uiState.bands.firstOrNull()?.minLevelMilliBel ?: -1500) / 100

                Spacer(modifier = Modifier.height(28.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .alpha(if (uiState.isEnabled) 1f else 0.36f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Subtle dB scale margin pinned on the left rail
                        Column(
                            modifier = Modifier
                                .width(28.dp)
                                .padding(top = 38.dp)
                                .height(faderTrackHeight),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = "+$maxDb",
                                style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 10.sp),
                                color = colors.tertiaryText,
                                maxLines = 1
                            )
                            Text(
                                text = "0",
                                style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 10.sp),
                                color = colors.secondaryText,
                                maxLines = 1
                            )
                            Text(
                                text = "$minDb".replace('-', '−'),
                                style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 10.sp),
                                color = colors.tertiaryText,
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Horizontally scrollable channel bank so >5 bands never squish
                        BoxWithConstraints(modifier = Modifier.weight(1f)) {
                            val bandCount = uiState.bands.size.coerceAtLeast(1)
                            val minChannelWidth = 54.dp
                            val channelWidth = maxOf(maxWidth / bandCount, minChannelWidth)
                            val totalBankWidth = maxOf(maxWidth, channelWidth * bandCount)
                            val bankScroll = rememberScrollState()

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(bankScroll)
                            ) {
                                Box(modifier = Modifier.width(totalBankWidth)) {
                                    // Shared horizontal calibration datum lines behind the track rails
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 38.dp)
                                            .height(faderTrackHeight)
                                    ) {
                                        val lineColor = colors.divider
                                        val zeroColor = colors.tertiaryText.copy(alpha = 0.55f)
                                        listOf(0f, 0.25f, 0.75f, 1f).forEach { stop ->
                                            val y = size.height * stop
                                            drawLine(
                                                color = lineColor,
                                                start = Offset(0f, y),
                                                end = Offset(size.width, y),
                                                strokeWidth = 1f
                                            )
                                        }
                                        drawLine(
                                            color = zeroColor,
                                            start = Offset(0f, size.height * 0.5f),
                                            end = Offset(size.width, size.height * 0.5f),
                                            strokeWidth = 1.5f
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        uiState.bands.forEach { band ->
                                            VerticalConsoleFader(
                                                band = band,
                                                isEnabled = uiState.isEnabled,
                                                trackHeight = faderTrackHeight,
                                                verticalBrush = auraVertBrush,
                                                textBrush = auraTextBrush,
                                                onLevelChange = { level ->
                                                    equalizerController.setBandLevel(band.index, level)
                                                },
                                                modifier = Modifier.width(channelWidth)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(34.dp))

                // Bottom Bass Boost Strip
                if (uiState.isBassBoostSupported) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        thickness = 0.5.dp,
                        color = colors.divider
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val bassFraction = (uiState.bassBoostStrength.toFloat() / 1000f).coerceIn(0f, 1f)
                    val bassPercent = uiState.bassBoostStrength / 10
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 10.dp)
                            .alpha(if (uiState.isEnabled) 1f else 0.36f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Bass",
                            style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.5.sp),
                            color = colors.secondaryText,
                            modifier = Modifier.width(46.dp)
                        )
                        HorizontalConsoleFader(
                            fraction = bassFraction,
                            enabled = uiState.isEnabled,
                            brush = auraBarBrush,
                            onFractionChange = { f ->
                                equalizerController.setBassBoost((f * 1000f).toInt().toShort())
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$bassPercent%",
                            style = if (bassPercent > 0 && uiState.isEnabled) {
                                FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.5.sp, brush = auraTextBrush)
                            } else {
                                FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.5.sp)
                            },
                            color = if (bassPercent > 0 && uiState.isEnabled) Color.Unspecified else colors.tertiaryText,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(46.dp)
                        )
                    }
                }

                // Subtle caption for current output preset state
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${uiState.bands.size} bands",
                        style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 10.5.sp),
                        color = colors.tertiaryText
                    )
                    Text(
                        text = if (uiState.isEnabled) uiState.currentPreset else "Bypassed",
                        style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 10.5.sp),
                        color = colors.tertiaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun ConsolePowerToggle(
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val auraBarBrush = FlacifyAura.barBrush(colors.isDark)
    val labelColor by animateColorAsState(
        targetValue = if (enabled) colors.primaryText else colors.tertiaryText,
        animationSpec = tween(160),
        label = "eqPowerColor"
    )

    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggle
            )
            .padding(start = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (enabled) auraBarBrush else SolidColor(colors.disabledState))
        )
        Text(
            text = if (enabled) "Active" else "Bypass",
            style = if (enabled) {
                FlacifyTheme.typography.bodyMedium.copy(brush = auraTextBrush)
            } else {
                FlacifyTheme.typography.bodyMedium
            },
            fontWeight = FontWeight.Medium,
            color = if (enabled) Color.Unspecified else labelColor,
            maxLines = 1
        )
    }
}

@Composable
private fun VerticalConsoleFader(
    band: EqualizerBand,
    isEnabled: Boolean,
    trackHeight: androidx.compose.ui.unit.Dp,
    verticalBrush: Brush,
    textBrush: Brush,
    onLevelChange: (Short) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FlacifyTheme.colors
    val headColor = FlacifyAura.headColor(colors.isDark)
    val haloColor = FlacifyAura.haloColor(colors.isDark)
    val freqLabel = when {
        band.centerFreqHz >= 1000 -> "${band.centerFreqHz / 1000}k"
        else -> "${band.centerFreqHz}"
    }
    val min = band.minLevelMilliBel.toFloat()
    val max = band.maxLevelMilliBel.toFloat()
    val range = (max - min).coerceAtLeast(1f)
    val fraction = ((band.currentLevelMilliBel.toFloat() - min) / range).coerceIn(0f, 1f)
    val dbVal = band.currentLevelMilliBel / 100
    val dbText = when {
        dbVal > 0 -> "+$dbVal"
        dbVal < 0 -> "${dbVal}".replace('-', '−')
        else -> "0"
    }

    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }

    val dragExpand by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = FlacifyTheme.motion.durationMicroExit, easing = FlacifyTheme.motion.easeOut),
        label = "eqCapExpand"
    )

    fun fracToLevel(rawFrac: Float): Short {
        val clamped = rawFrac.coerceIn(0f, 1f)
        // Soft detent snap right around 0 dB center so setting flat is effortless
        val snapped = if (abs(clamped - 0.5f) < 0.025f) 0.5f else clamped
        val value = min + snapped * range
        return if (snapped == 0.5f && min < 0f && max > 0f) 0 else value.toInt().toShort()
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Live dB readout above track
        Text(
            text = dbText,
            style = if (dbVal != 0 && isEnabled) {
                FlacifyTheme.typography.playbackTimestamp.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    brush = textBrush
                )
            } else {
                FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.sp)
            },
            color = if (dbVal != 0 && isEnabled) Color.Unspecified else colors.tertiaryText,
            maxLines = 1,
            modifier = Modifier.height(22.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Single GPU Canvas vertical bipolar precision track (zero layout passes per drag frame)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .semantics {
                    contentDescription = "$freqLabel hertz band, $dbText decibels"
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                }
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(isEnabled, min, max) {
                    if (!isEnabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        isDragging = true
                        var lastY = down.position.y
                        onLevelChange(fracToLevel(1f - lastY / trackHeightPx))

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull() ?: break
                                if (change.pressed) {
                                    change.consume()
                                    if (abs(change.position.y - lastY) > 0.5f) {
                                        lastY = change.position.y
                                        onLevelChange(fracToLevel(1f - lastY / trackHeightPx))
                                    }
                                } else {
                                    change.consume()
                                    break
                                }
                            }
                        } finally {
                            isDragging = false
                        }
                    }
                }
        ) {
            val centerX = size.width / 2f
            val h = size.height
            val railWidth = 2.dp.toPx()
            val fillWidth = 3.dp.toPx()

            // Center vertical hairline rail
            drawRoundRect(
                color = colors.divider,
                topLeft = Offset(centerX - railWidth / 2f, 0f),
                size = androidx.compose.ui.geometry.Size(railWidth, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(railWidth / 2f, railWidth / 2f)
            )

            // Bipolar aura fill growing from 0.5f center datum
            val fromTopFrac = 1f - maxOf(fraction, 0.5f)
            val spanFrac = abs(fraction - 0.5f)
            if (spanFrac > 0.005f) {
                drawRoundRect(
                    brush = verticalBrush,
                    topLeft = Offset(centerX - fillWidth / 2f, fromTopFrac * h),
                    size = androidx.compose.ui.geometry.Size(fillWidth, spanFrac * h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(fillWidth / 2f, fillWidth / 2f)
                )
            }

            // Soft aura halo while actively dragging
            val capCenterY = ((1f - fraction) * h).coerceIn(0f, h)
            if (dragExpand > 0.01f && isEnabled) {
                val r = 22.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        0f to haloColor.copy(alpha = (if (colors.isDark) 0.30f else 0.22f) * dragExpand),
                        1f to Color.Transparent,
                        center = Offset(centerX, capCenterY),
                        radius = r
                    ),
                    radius = r,
                    center = Offset(centerX, capCenterY)
                )
            }

            // Machined horizontal fader cap
            val capW = (24.dp + 6.dp * dragExpand).toPx()
            val capH = (5.dp + 2.dp * dragExpand).toPx()
            val capTop = (capCenterY - capH / 2f).coerceIn(0f, (h - capH).coerceAtLeast(0f))
            drawRoundRect(
                color = if ((dbVal != 0 || isDragging) && isEnabled) headColor else colors.primaryText,
                topLeft = Offset(centerX - capW / 2f, capTop),
                size = androidx.compose.ui.geometry.Size(capW, capH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(capH / 2f, capH / 2f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Bottom frequency label
        Text(
            text = freqLabel,
            style = FlacifyTheme.typography.playbackTimestamp.copy(
                fontSize = 11.sp,
                fontWeight = if (isDragging || (dbVal != 0 && isEnabled)) FontWeight.Medium else FontWeight.Normal
            ),
            color = if (isDragging || (dbVal != 0 && isEnabled)) colors.primaryText else colors.secondaryText,
            maxLines = 1,
            modifier = Modifier.height(22.dp)
        )
    }
}

@Composable
private fun HorizontalConsoleFader(
    fraction: Float,
    enabled: Boolean,
    brush: Brush,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FlacifyTheme.colors
    val headColor = FlacifyAura.headColor(colors.isDark)
    val haloColor = FlacifyAura.haloColor(colors.isDark)
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    val clamped = fraction.coerceIn(0f, 1f)
    val dragExpand by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = FlacifyTheme.motion.durationMicroExit, easing = FlacifyTheme.motion.easeOut),
        label = "eqBassExpand"
    )

    Canvas(
        modifier = modifier
            .height(48.dp)
            .semantics {
                contentDescription = "Bass boost"
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
            }
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    var lastX = down.position.x
                    onFractionChange((lastX / widthPx).coerceIn(0f, 1f))

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (change.pressed) {
                                change.consume()
                                if (abs(change.position.x - lastX) > 0.5f) {
                                    lastX = change.position.x
                                    onFractionChange((lastX / widthPx).coerceIn(0f, 1f))
                                }
                            } else {
                                change.consume()
                                break
                            }
                        }
                    } finally {
                        isDragging = false
                    }
                }
            }
    ) {
        val centerY = size.height / 2f
        val w = size.width
        val railH = 2.dp.toPx()
        val fillH = 3.dp.toPx()

        drawRoundRect(
            color = colors.divider,
            topLeft = Offset(0f, centerY - railH / 2f),
            size = androidx.compose.ui.geometry.Size(w, railH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(railH / 2f, railH / 2f)
        )

        if (clamped > 0.005f) {
            drawRoundRect(
                brush = brush,
                topLeft = Offset(0f, centerY - fillH / 2f),
                size = androidx.compose.ui.geometry.Size(w * clamped, fillH),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(fillH / 2f, fillH / 2f)
            )
        }

        val capCenterX = clamped * w
        if (dragExpand > 0.01f && enabled) {
            val r = 20.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    0f to haloColor.copy(alpha = (if (colors.isDark) 0.28f else 0.20f) * dragExpand),
                    1f to Color.Transparent,
                    center = Offset(capCenterX, centerY),
                    radius = r
                ),
                radius = r,
                center = Offset(capCenterX, centerY)
            )
        }

        val capW = (5.dp + 1.dp * dragExpand).toPx()
        val capH = (16.dp + 4.dp * dragExpand).toPx()
        val capLeft = (capCenterX - capW / 2f).coerceIn(0f, (w - capW).coerceAtLeast(0f))
        drawRoundRect(
            color = if ((clamped > 0.005f || isDragging) && enabled) headColor else colors.primaryText,
            topLeft = Offset(capLeft, centerY - capH / 2f),
            size = androidx.compose.ui.geometry.Size(capW, capH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(capW / 2f, capW / 2f)
        )
    }
}
