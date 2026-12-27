package com.flacify.music.feature.more

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.BuildConfig
import com.flacify.music.core.data.repository.ThemeMode
import com.flacify.music.core.data.scanner.ScanStatus
import com.flacify.music.core.designsystem.theme.AuraTheme
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.designsystem.theme.LocalReducedMotion
import com.flacify.music.core.ui.component.FlacifyAuraPanel
import com.flacify.music.core.ui.component.FlacifyGlassDialog
import com.flacify.music.core.ui.component.LocalFlacifyToast
import com.flacify.music.core.ui.component.rememberFloatingDockBottomClearance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pure Swiss typographic Settings screen:
 * numbered editorial chapters (01–03) matching FlacifyAuraPanel's exhibition rhythm.
 * Zero icons, zero explanatory subtitles, one word left and one quiet value right.
 */
@Composable
fun MoreScreen(
    viewModel: MoreViewModel,
    onRescanClick: () -> Unit,
    isScanning: Boolean,
    scanStatus: ScanStatus = ScanStatus.Idle,
    onEqualizerClick: () -> Unit = {},
    onSleepTimerClick: () -> Unit = {},
    isCheckingUpdate: Boolean = false,
    betaChannel: Boolean = false,
    onCheckForUpdatesClick: () -> Unit = {},
    onToggleBetaChannel: () -> Unit = {},
    hasActiveTrack: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val toast = LocalFlacifyToast.current
    val scope = rememberCoroutineScope()
    var clearingArtwork by remember { mutableStateOf(false) }

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val auraTheme by viewModel.auraTheme.collectAsStateWithLifecycle()
    val minDuration by viewModel.minTrackDurationSec.collectAsStateWithLifecycle()
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val albumCount by viewModel.albumCount.collectAsStateWithLifecycle()
    val artistCount by viewModel.artistCount.collectAsStateWithLifecycle()
    val bottomClearance = rememberFloatingDockBottomClearance(hasActiveTrack = hasActiveTrack)

    var showThemeDialog by remember { mutableStateOf(false) }
    var showPalettePanel by remember { mutableStateOf(false) }
    var showStorageDialog by remember { mutableStateOf(false) }

    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 24.dp,
            end = 24.dp,
            top = 44.dp,
            bottom = bottomClearance
        )
    ) {
        item {
            Text(
                text = "Settings",
                style = FlacifyTheme.typography.displayHero.copy(
                    fontSize = 50.sp,
                    lineHeight = 50.sp,
                    letterSpacing = (-2.2).sp,
                    brush = auraTextBrush
                )
            )
            Spacer(modifier = Modifier.height(28.dp))
        }

        // 01 / APPEARANCE
        item {
            SettingSectionHeader(label = "01 / APPEARANCE")
            MinimalSettingRow(
                label = "Theme",
                value = when (themeMode) {
                    ThemeMode.SYSTEM -> "System"
                    ThemeMode.DARK -> "Dark"
                    ThemeMode.LIGHT -> "Paper"
                },
                onClick = { showThemeDialog = true }
            )
            PaletteSettingRow(
                auraTheme = auraTheme,
                onClick = { showPalettePanel = true }
            )
        }

        // 02 / SOUND
        item {
            Spacer(modifier = Modifier.height(28.dp))
            SettingSectionHeader(label = "02 / SOUND")
            MinimalSettingRow(label = "Equalizer", value = "↗", onClick = onEqualizerClick)
            MinimalSettingRow(label = "Sleep timer", value = "↗", onClick = onSleepTimerClick)
        }

        // 03 / STORAGE
        item {
            Spacer(modifier = Modifier.height(28.dp))
            SettingSectionHeader(label = "03 / STORAGE")
            MinimalSettingRow(
                label = "Library",
                value = "$songCount songs",
                onClick = { showStorageDialog = true }
            )
            RescanSettingRow(
                isScanning = isScanning,
                scanStatus = scanStatus,
                onClick = onRescanClick
            )
            MinimalSettingRow(
                label = if (clearingArtwork) "Clearing…" else "Clear cache",
                value = if (clearingArtwork) "" else "↗",
                enabled = !clearingArtwork,
                onClick = {
                    clearingArtwork = true
                    scope.launch {
                        val message = try {
                            viewModel.clearArtworkCache(context)
                            "Cache cleared"
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            "Failed"
                        } finally {
                            clearingArtwork = false
                        }
                        toast?.show(message)
                    }
                }
            )
        }

        // 04 / UPDATES
        item {
            Spacer(modifier = Modifier.height(28.dp))
            SettingSectionHeader(label = "04 / UPDATES")
            MinimalSettingRow(
                label = "Check for updates",
                value = if (isCheckingUpdate) "Checking" else "↗",
                enabled = !isCheckingUpdate,
                onClick = onCheckForUpdatesClick
            )
            MinimalSettingRow(
                label = "Beta channel",
                value = if (betaChannel) "On" else "Off",
                onClick = onToggleBetaChannel
            )
        }

        item {
            Spacer(modifier = Modifier.height(36.dp))
            Text(
                text = "flacify ${BuildConfig.VERSION_NAME}",
                style = FlacifyTheme.typography.playbackTimestamp,
                color = colors.tertiaryText
            )
        }
    }

    if (showPalettePanel) {
        PalettePickerPanel(
            selectedTheme = auraTheme,
            themeMode = themeMode,
            onSelectTheme = viewModel::setAuraTheme,
            onSelectMode = viewModel::setThemeMode,
            onDismiss = { showPalettePanel = false }
        )
    }

    if (showThemeDialog) {
        FlacifyGlassDialog(
            onDismissRequest = { showThemeDialog = false },
            title = {
                Text(
                    text = "Theme",
                    style = FlacifyTheme.typography.heading2,
                    color = colors.primaryText
                )
            },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            ThemeMode.SYSTEM -> "System"
                            ThemeMode.DARK -> "Dark"
                            ThemeMode.LIGHT -> "Paper"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = themeMode == mode,
                                onClick = {
                                    viewModel.setThemeMode(mode)
                                    showThemeDialog = false
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.primaryText,
                                    unselectedColor = colors.tertiaryText
                                )
                            )
                            Text(
                                text = label,
                                style = FlacifyTheme.typography.bodyLarge,
                                color = colors.primaryText,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                    }
                }
            },
            confirmButton = {
                Box(
                    modifier = Modifier
                        .clip(FlacifyTheme.shapes.micro)
                        .background(colors.accent)
                        .clickable { showThemeDialog = false }
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Done", color = colors.onAccent, style = FlacifyTheme.typography.primaryButton, maxLines = 1)
                }
            }
        )
    }

    if (showStorageDialog) {
        FlacifyGlassDialog(
            onDismissRequest = { showStorageDialog = false },
            title = {
                Text(
                    text = "Library",
                    style = FlacifyTheme.typography.heading2,
                    color = colors.primaryText
                )
            },
            text = {
                Column {
                    StatLine("Songs", songCount.toString())
                    StatLine("Albums", albumCount.toString())
                    StatLine("Artists", artistCount.toString())
                    StatLine("Min length", "${minDuration}s")
                }
            },
            confirmButton = {
                Box(
                    modifier = Modifier
                        .clip(FlacifyTheme.shapes.micro)
                        .background(colors.accent)
                        .clickable { showStorageDialog = false }
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Done", color = colors.onAccent, style = FlacifyTheme.typography.primaryButton, maxLines = 1)
                }
            }
        )
    }
}

@Composable
private fun PaletteSettingRow(
    auraTheme: AuraTheme,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val borderTint = if (colors.isDark) Color.White.copy(alpha = 0.18f) else colors.primaryText.copy(alpha = 0.16f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Palette",
                style = FlacifyTheme.typography.bodyLarge.copy(
                    fontSize = 18.sp,
                    letterSpacing = (-0.3).sp,
                    fontWeight = FontWeight.Normal
                ),
                color = colors.primaryText
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = auraTheme.displayName,
                    style = FlacifyTheme.typography.bodyMedium,
                    color = colors.tertiaryText,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(10.dp)
                        .clip(RectangleShape)
                        .background(auraTheme.palette.swatchBrush)
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val stroke = 0.5.dp.toPx()
                        val inset = stroke / 2f
                        drawRect(
                            color = borderTint,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke)
                        )
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}

/**
 * Full-canvas exhibition gallery for choosing any of Flacify's 10 curated gradient
 * palettes with an inline System / Dark / Paper switch so users can preview every
 * palette instantly on both OLED Black and Warm Paper.
 */
@Composable
private fun PalettePickerPanel(
    selectedTheme: AuraTheme,
    themeMode: ThemeMode,
    onSelectTheme: (AuraTheme) -> Unit,
    onSelectMode: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val isDark = colors.isDark
    val activeTextBrush = FlacifyAura.textBrush(isDark)
    val activeBarBrush = FlacifyAura.barBrush(isDark)
    val swatchBorder = if (isDark) Color.White.copy(alpha = 0.16f) else colors.primaryText.copy(alpha = 0.16f)

    FlacifyAuraPanel(
        indexLabel = "06 / PALETTE",
        onDismiss = onDismiss
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Heading + inline mode switcher for instant Light/Dark OLED previewing
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 12.dp, bottom = 14.dp)
            ) {
                Text(
                    text = "Palette",
                    style = FlacifyTheme.typography.displayHero.copy(
                        fontSize = 42.sp,
                        lineHeight = 46.sp,
                        letterSpacing = (-1.6).sp,
                        brush = activeTextBrush
                    ),
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val active = themeMode == mode
                        val label = when (mode) {
                            ThemeMode.SYSTEM -> "System"
                            ThemeMode.DARK -> "Dark"
                            ThemeMode.LIGHT -> "Paper"
                        }
                        Column(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clickable(role = Role.RadioButton) { onSelectMode(mode) }
                                .padding(vertical = 6.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = label,
                                style = if (active) {
                                    FlacifyTheme.typography.bodyMedium.copy(brush = activeTextBrush)
                                } else {
                                    FlacifyTheme.typography.bodyMedium
                                },
                                fontWeight = FontWeight.Medium,
                                color = if (active) Color.Unspecified else colors.tertiaryText,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .height(2.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) activeBarBrush else androidx.compose.ui.graphics.SolidColor(Color.Transparent)
                                    )
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = colors.divider,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
            ) {
                itemsIndexed(AuraTheme.entries, key = { _, item -> item.name }) { index, theme ->
                    val isSelected = theme == selectedTheme
                    val rowTextBrush = if (isDark) theme.palette.darkTextBrush else theme.palette.lightTextBrush
                    val rowBarBrush = if (isDark) theme.palette.darkBarBrush else theme.palette.lightBarBrush

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) { onSelectTheme(theme) }
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier.matchParentSize()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxHeight()
                                        .padding(vertical = 12.dp)
                                        .width(2.5.dp)
                                        .background(rowBarBrush)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = (index + 1).toString().padStart(2, '0'),
                                    style = FlacifyTheme.typography.playbackTimestamp.copy(
                                        fontSize = 11.sp,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = if (isSelected) colors.primaryText else colors.tertiaryText,
                                    modifier = Modifier.width(30.dp)
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = theme.displayName,
                                        style = FlacifyTheme.typography.heading2.copy(
                                            fontSize = 19.sp,
                                            lineHeight = 23.sp,
                                            letterSpacing = (-0.5).sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            brush = rowTextBrush
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = theme.mood,
                                        style = FlacifyTheme.typography.caption.copy(fontSize = 11.5.sp),
                                        color = colors.tertiaryText,
                                        maxLines = 1
                                    )
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                // Crisp sharp rectangular swatch bar representing the authentic reference card
                                Box(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .height(16.dp)
                                        .clip(RectangleShape)
                                        .background(theme.palette.swatchBrush)
                                ) {
                                    Canvas(modifier = Modifier.matchParentSize()) {
                                        val stroke = 0.5.dp.toPx()
                                        val inset = stroke / 2f
                                        drawRect(
                                            color = swatchBorder,
                                            topLeft = Offset(inset, inset),
                                            size = Size(size.width - stroke, size.height - stroke),
                                            style = Stroke(width = stroke)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                        }
                    }
                }
            }
        }
    }
}

private val RescanEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Minimal hairline rescan row: the bottom divider itself sweeps with a calm
 * aura pulse for at least one full cycle (even when 0 new tracks are found),
 * then settles quietly with an inline result label. Zero spinners, CLS = 0.
 */
@Composable
private fun RescanSettingRow(
    isScanning: Boolean,
    scanStatus: ScanStatus,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val haloColor = FlacifyAura.haloColor(colors.isDark)
    val headColor = FlacifyAura.headColor(colors.isDark)

    val latestIsScanning by rememberUpdatedState(isScanning)
    val latestScanStatus by rememberUpdatedState(scanStatus)

    var pulseTrigger by remember { mutableIntStateOf(0) }
    var isAnimating by remember { mutableStateOf(false) }
    var statusLabel by remember { mutableStateOf<String?>(null) }
    val sweepProgress = remember { Animatable(0f) }
    val sweepAlpha = remember { Animatable(0f) }

    // Trigger pulse if scan started externally (e.g., from Library screen)
    LaunchedEffect(isScanning) {
        if (isScanning && !isAnimating) pulseTrigger++
    }

    // Keyed only on pulseTrigger so isScanning flipping false mid-sweep never cancels the animation
    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger == 0) return@LaunchedEffect
        isAnimating = true
        statusLabel = null
        sweepAlpha.snapTo(1f)

        // Guarantee at least one serene 1050ms sweep even if storage scan finishes instantaneously
        if (reducedMotion) {
            sweepProgress.snapTo(0.5f)
            sweepAlpha.animateTo(0.45f, tween(450, easing = RescanEase))
            sweepAlpha.animateTo(1f, tween(450, easing = RescanEase))
        } else {
            do {
                sweepProgress.snapTo(0f)
                sweepProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1050, easing = RescanEase)
                )
            } while (latestIsScanning)
        }

        statusLabel = when (val result = latestScanStatus) {
            is ScanStatus.Completed -> if (result.addedCount > 0) "+${result.addedCount} added" else "Up to date"
            is ScanStatus.Error -> "Failed"
            else -> "Up to date"
        }

        sweepAlpha.animateTo(0f, tween(durationMillis = 260, easing = RescanEase))
        isAnimating = false

        delay(1800L)
        if (!latestIsScanning && !isAnimating) statusLabel = null
    }

    val busy = isScanning || isAnimating
    val trailingText = when {
        busy -> "Scanning"
        statusLabel != null -> statusLabel.orEmpty()
        else -> "↗"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !busy) {
                    pulseTrigger++
                    onClick()
                }
                .padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Rescan",
                style = FlacifyTheme.typography.bodyLarge.copy(
                    fontSize = 18.sp,
                    letterSpacing = (-0.3).sp,
                    fontWeight = FontWeight.Normal
                ),
                color = colors.primaryText
            )
            Text(
                text = trailingText,
                style = FlacifyTheme.typography.bodyMedium,
                color = if (busy || statusLabel != null) colors.secondaryText else colors.tertiaryText,
                maxLines = 1
            )
        }

        // Fixed 1.5dp slot (CLS = 0): quiet hairline + luminous traveling pulse
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp),
            contentAlignment = Alignment.Center
        ) {
            HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val alpha = sweepAlpha.value
                if (alpha <= 0.01f) return@Canvas
                val w = size.width
                val h = size.height
                if (reducedMotion) {
                    drawRect(
                        color = headColor.copy(alpha = alpha * 0.85f),
                        topLeft = Offset.Zero,
                        size = Size(w, h)
                    )
                } else {
                    val segWidth = w * 0.34f
                    val startX = (w + segWidth) * sweepProgress.value - segWidth
                    val endX = startX + segWidth
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.5f to headColor.copy(alpha = alpha),
                            0.85f to haloColor.copy(alpha = alpha * 0.7f),
                            1.0f to Color.Transparent,
                            startX = startX,
                            endX = endX
                        ),
                        topLeft = Offset(startX.coerceAtLeast(0f), 0f),
                        size = Size(
                            width = (endX.coerceAtMost(w) - startX.coerceAtLeast(0f)).coerceAtLeast(0f),
                            height = h
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSectionHeader(label: String) {
    val colors = FlacifyTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = FlacifyTheme.typography.playbackTimestamp.copy(
                fontSize = 10.sp,
                lineHeight = 14.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Medium
            ),
            color = colors.tertiaryText,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}

@Composable
private fun MinimalSettingRow(
    label: String,
    value: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = FlacifyTheme.typography.bodyLarge.copy(
                    fontSize = 18.sp,
                    letterSpacing = (-0.3).sp,
                    fontWeight = FontWeight.Normal
                ),
                color = if (enabled) colors.primaryText else colors.tertiaryText
            )
            if (value.isNotEmpty()) {
                Text(
                    text = value,
                    style = FlacifyTheme.typography.bodyMedium,
                    color = colors.tertiaryText
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = FlacifyTheme.typography.bodyMedium, color = FlacifyTheme.colors.secondaryText)
            Text(value, style = FlacifyTheme.typography.playbackTimestamp, color = FlacifyTheme.colors.primaryText)
        }
        HorizontalDivider(thickness = 0.5.dp, color = FlacifyTheme.colors.divider)
    }
}
