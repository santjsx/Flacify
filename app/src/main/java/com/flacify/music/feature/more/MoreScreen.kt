package com.flacify.music.feature.more

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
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
 * Swiss Specimen Board Settings screen — inspired by hardware chassis plates and
 * Teenage Engineering instrument controls. Zero generic category stacks, zero
 * popup theme dialogs: live 3-way Theme bar, 10-bar Aura Color Keyboard,
 * 2x2 hairline crosshair Instrument Grid with live readouts, and 3 quiet utilities.
 */
@Composable
fun MoreScreen(
    viewModel: MoreViewModel,
    onRescanClick: () -> Unit,
    isScanning: Boolean,
    scanStatus: ScanStatus = ScanStatus.Idle,
    onEqualizerClick: () -> Unit = {},
    onSleepTimerClick: () -> Unit = {},
    eqStateLabel: String = "Off",
    isEqActive: Boolean = false,
    sleepTimerLabel: String = "Off",
    isSleepTimerActive: Boolean = false,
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
    val downloadArtistImages by viewModel.downloadArtistImagesEnabled.collectAsStateWithLifecycle()
    val artistImagesWifiOnly by viewModel.artistImagesWifiOnly.collectAsStateWithLifecycle()
    val imageCredits by viewModel.artistImageCredits.collectAsStateWithLifecycle()
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val albumCount by viewModel.albumCount.collectAsStateWithLifecycle()
    val artistCount by viewModel.artistCount.collectAsStateWithLifecycle()
    val bottomClearance = rememberFloatingDockBottomClearance(hasActiveTrack = hasActiveTrack)

    var showPalettePanel by remember { mutableStateOf(false) }
    var showStorageDialog by remember { mutableStateOf(false) }
    var showImageCreditsDialog by remember { mutableStateOf(false) }
    var clearingArtistImages by remember { mutableStateOf(false) }

    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val paletteIndex = remember(auraTheme) { (AuraTheme.entries.indexOf(auraTheme) + 1).coerceAtLeast(1) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 24.dp,
            end = 24.dp,
            top = 44.dp,
            bottom = bottomClearance
        )
    ) {
        // 1. Specimen masthead + live library ledger
        item {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "Settings",
                    style = FlacifyTheme.typography.displayHero.copy(
                        fontSize = 50.sp,
                        lineHeight = 50.sp,
                        letterSpacing = (-2.2).sp,
                        brush = auraTextBrush
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = BuildConfig.VERSION_NAME,
                    style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.5.sp),
                    color = colors.tertiaryText,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "$songCount tracks  ·  $albumCount albums  ·  $artistCount artists",
                style = FlacifyTheme.typography.playbackTimestamp.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .clickable(role = Role.Button) { showStorageDialog = true }
                    .padding(vertical = 6.dp)
            )
            Spacer(modifier = Modifier.height(24.dp))
        }

        // 2. Inline 3-way segmented Theme bar (zero popup dialog)
        item {
            ThemeSegmentedBar(
                selectedMode = themeMode,
                onSelectMode = viewModel::setThemeMode
            )
            Spacer(modifier = Modifier.height(26.dp))
        }

        // 3. 10-bar live tactile Aura Color Keyboard
        item {
            AuraKeyboardStrip(
                selectedTheme = auraTheme,
                selectedIndex = paletteIndex,
                onSelectTheme = viewModel::setAuraTheme,
                onOpenGallery = { showPalettePanel = true }
            )
            Spacer(modifier = Modifier.height(28.dp))
        }

        // 4. 2x2 hairline crosshair Instrument Grid (live readouts, CLS = 0)
        item {
            InstrumentCrosshairGrid(
                eqStateLabel = eqStateLabel,
                isEqActive = isEqActive,
                onEqualizerClick = onEqualizerClick,
                sleepTimerLabel = sleepTimerLabel,
                isSleepTimerActive = isSleepTimerActive,
                onSleepTimerClick = onSleepTimerClick,
                songCount = songCount,
                isScanning = isScanning,
                scanStatus = scanStatus,
                onRescanClick = onRescanClick,
                isCheckingUpdate = isCheckingUpdate,
                betaChannel = betaChannel,
                onCheckForUpdatesClick = onCheckForUpdatesClick,
                onPrivacyPolicyClick = { openPrivacyPolicy(context, toast) }
            )
            Spacer(modifier = Modifier.height(18.dp))
        }

        // 5. Quiet single-line utilities
        item {
            val minSteps = listOf(0, 15, 30, 60)
            MinimalSettingRow(
                label = "Min track length",
                value = if (minDuration == 0) "Off" else "${minDuration}s",
                onClick = {
                    val idx = minSteps.indexOf(minDuration)
                    val next = minSteps[(idx + 1) % minSteps.size]
                    viewModel.setMinTrackDurationSec(next)
                    toast?.show(if (next == 0) "Scanning all audio lengths" else "Min track length: ${next}s")
                }
            )
            if (BuildConfig.SELF_UPDATE_ENABLED) {
                MinimalSettingRow(
                    label = "Beta channel",
                    value = if (betaChannel) "On" else "Off",
                    accentValue = betaChannel,
                    onClick = {
                        onToggleBetaChannel()
                        toast?.show(if (!betaChannel) "Beta channel enabled" else "Stable channel enabled")
                    }
                )
            }
            MinimalSettingRow(
                label = "Download artist images",
                value = if (downloadArtistImages) "On" else "Off",
                accentValue = downloadArtistImages,
                onClick = {
                    val next = !downloadArtistImages
                    viewModel.setDownloadArtistImagesEnabled(next)
                    toast?.show(
                        if (next) "Artist photo lookups enabled"
                        else "Online artist lookups disabled"
                    )
                }
            )
            Text(
                text = "Find artist photos online and save them on this device. Enabling sends artist names or IDs to MusicBrainz & Wikimedia. Audio files and history are never uploaded.",
                style = FlacifyTheme.typography.caption.copy(lineHeight = 16.sp),
                color = colors.tertiaryText,
                modifier = Modifier.padding(top = 4.dp, bottom = 10.dp)
            )
            if (downloadArtistImages) {
                MinimalSettingRow(
                    label = "Wi-Fi only downloads",
                    value = if (artistImagesWifiOnly) "On" else "Off",
                    accentValue = artistImagesWifiOnly,
                    onClick = {
                        val next = !artistImagesWifiOnly
                        viewModel.setArtistImagesWifiOnly(next)
                        toast?.show(if (next) "Artist images: Wi-Fi only" else "Artist images: any network")
                    }
                )
            }
            if (imageCredits.isNotEmpty()) {
                MinimalSettingRow(
                    label = "Image credits",
                    value = "${imageCredits.size} ↗",
                    onClick = { showImageCreditsDialog = true }
                )
            }
            MinimalSettingRow(
                label = if (clearingArtistImages) "Clearing artist images…" else "Clear artist images",
                value = if (clearingArtistImages) "" else "↗",
                enabled = !clearingArtistImages,
                onClick = {
                    clearingArtistImages = true
                    scope.launch {
                        val message = try {
                            viewModel.clearDownloadedArtistImages()
                            "Downloaded artist images cleared"
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            "Failed"
                        } finally {
                            clearingArtistImages = false
                        }
                        toast?.show(message)
                    }
                }
            )
            if (BuildConfig.SELF_UPDATE_ENABLED) {
                MinimalSettingRow(
                    label = "Privacy policy",
                    value = "↗",
                    onClick = { openPrivacyPolicy(context, toast) }
                )
            }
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

        // 6. Quiet hardware specimen colophon
        item {
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "FLACIFY  ·  BUILD ${BuildConfig.VERSION_CODE}  ·  ANDROID 10+",
                style = FlacifyTheme.typography.playbackTimestamp.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.1.sp
                ),
                color = colors.tertiaryText,
                maxLines = 1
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

    if (showImageCreditsDialog) {
        FlacifyGlassDialog(
            onDismissRequest = { showImageCreditsDialog = false },
            title = {
                Text(
                    text = "Artist image credits",
                    style = FlacifyTheme.typography.heading2,
                    color = colors.primaryText
                )
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(imageCredits, key = { _, c -> c.artistId }) { _, credit ->
                        Column {
                            Text(
                                text = credit.artistName,
                                style = FlacifyTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.primaryText
                            )
                            Text(
                                text = buildString {
                                    append(credit.source)
                                    credit.license?.let { append(" · $it") }
                                    credit.author?.let { append(" · $it") }
                                },
                                style = FlacifyTheme.typography.caption,
                                color = colors.secondaryText
                            )
                            credit.pageUrl?.let { url ->
                                Text(
                                    text = url,
                                    style = FlacifyTheme.typography.caption,
                                    color = colors.tertiaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Box(
                    modifier = Modifier
                        .clip(FlacifyTheme.shapes.micro)
                        .background(colors.accent)
                        .clickable { showImageCreditsDialog = false }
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
                    StatLine("Min length", if (minDuration == 0) "Off" else "${minDuration}s")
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
private fun ThemeSegmentedBar(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit
) {
    val colors = FlacifyTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .border(0.5.dp, colors.divider, RectangleShape)
    ) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            val selected = mode == selectedMode
            val label = when (mode) {
                ThemeMode.SYSTEM -> "System"
                ThemeMode.DARK -> "Dark"
                ThemeMode.LIGHT -> "Paper"
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (selected) colors.accent else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelectMode(mode) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = FlacifyTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    ),
                    color = if (selected) colors.onAccent else colors.secondaryText,
                    maxLines = 1
                )
            }
            if (index < ThemeMode.entries.lastIndex) {
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(colors.divider)
                )
            }
        }
    }
}

@Composable
private fun AuraKeyboardStrip(
    selectedTheme: AuraTheme,
    selectedIndex: Int,
    onSelectTheme: (AuraTheme) -> Unit,
    onOpenGallery: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val swatchBorder = if (colors.isDark) Color.White.copy(alpha = 0.14f) else colors.primaryText.copy(alpha = 0.14f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selectedTheme.displayName,
                style = FlacifyTheme.typography.heading2.copy(
                    fontSize = 19.sp,
                    letterSpacing = (-0.4).sp,
                    brush = auraTextBrush
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "${selectedIndex.toString().padStart(2, '0')} / ${AuraTheme.entries.size}  ·  All ↗",
                style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.sp),
                color = colors.tertiaryText,
                maxLines = 1,
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onOpenGallery)
                    .padding(vertical = 10.dp, horizontal = 4.dp)
            )
        }

        // 10 tactile vertical swatch bars — 1-tap instant live theme switching (CLS = 0)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            AuraTheme.entries.forEach { theme ->
                val isSelected = theme == selectedTheme
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .semantics { contentDescription = theme.displayName }
                        .clickable(role = Role.RadioButton) { onSelectTheme(theme) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .background(theme.palette.swatchBrush)
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val stroke = 0.5.dp.toPx()
                            val inset = stroke / 2f
                            drawRect(
                                color = if (isSelected) colors.primaryText else swatchBorder,
                                topLeft = Offset(inset, inset),
                                size = Size(size.width - stroke, size.height - stroke),
                                style = Stroke(width = if (isSelected) stroke * 2f else stroke)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(1.5.dp)
                            .background(if (isSelected) colors.primaryText else Color.Transparent)
                    )
                }
            }
        }
    }
}

@Composable
private fun InstrumentCrosshairGrid(
    eqStateLabel: String,
    isEqActive: Boolean,
    onEqualizerClick: () -> Unit,
    sleepTimerLabel: String,
    isSleepTimerActive: Boolean,
    onSleepTimerClick: () -> Unit,
    songCount: Int,
    isScanning: Boolean,
    scanStatus: ScanStatus,
    onRescanClick: () -> Unit,
    isCheckingUpdate: Boolean,
    betaChannel: Boolean,
    onCheckForUpdatesClick: () -> Unit,
    onPrivacyPolicyClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val haloColor = FlacifyAura.haloColor(colors.isDark)
    val headColor = FlacifyAura.headColor(colors.isDark)

    // Guaranteed serene 1050ms hairline sweep for Rescan tile even when 0 new tracks found
    val latestIsScanning by rememberUpdatedState(isScanning)
    val latestScanStatus by rememberUpdatedState(scanStatus)
    var pulseTrigger by remember { mutableIntStateOf(0) }
    var isAnimatingScan by remember { mutableStateOf(false) }
    var scanResultLabel by remember { mutableStateOf<String?>(null) }
    val scanSweep = remember { Animatable(0f) }
    val scanAlpha = remember { Animatable(0f) }

    LaunchedEffect(isScanning) {
        if (isScanning && !isAnimatingScan) pulseTrigger++
    }
    LaunchedEffect(pulseTrigger) {
        if (pulseTrigger == 0) return@LaunchedEffect
        isAnimatingScan = true
        scanResultLabel = null
        scanAlpha.snapTo(1f)
        if (reducedMotion) {
            scanSweep.snapTo(0.5f)
            scanAlpha.animateTo(0.45f, tween(450, easing = RescanEase))
            scanAlpha.animateTo(1f, tween(450, easing = RescanEase))
        } else {
            do {
                scanSweep.snapTo(0f)
                scanSweep.animateTo(1f, tween(1050, easing = RescanEase))
            } while (latestIsScanning)
        }
        scanResultLabel = when (val result = latestScanStatus) {
            is ScanStatus.Completed -> if (result.addedCount > 0) "+${result.addedCount} added" else "Up to date"
            is ScanStatus.Error -> "Failed"
            else -> "Up to date"
        }
        scanAlpha.animateTo(0f, tween(260, easing = RescanEase))
        isAnimatingScan = false
        delay(1800L)
        if (!latestIsScanning && !isAnimatingScan) scanResultLabel = null
    }

    // Subtle hairline sweep for Update tile while checking GitHub Releases
    val latestChecking by rememberUpdatedState(isCheckingUpdate)
    val updateSweep = remember { Animatable(0f) }
    val updateAlpha = remember { Animatable(0f) }
    LaunchedEffect(isCheckingUpdate) {
        if (!isCheckingUpdate) return@LaunchedEffect
        updateAlpha.snapTo(1f)
        if (reducedMotion) {
            updateSweep.snapTo(0.5f)
            while (latestChecking) {
                updateAlpha.animateTo(0.45f, tween(450, easing = RescanEase))
                updateAlpha.animateTo(1f, tween(450, easing = RescanEase))
            }
        } else {
            while (latestChecking) {
                updateSweep.snapTo(0f)
                updateSweep.animateTo(1f, tween(950, easing = RescanEase))
            }
        }
        updateAlpha.animateTo(0f, tween(220, easing = RescanEase))
    }

    val scanBusy = isScanning || isAnimatingScan
    val scanReadout = when {
        scanBusy -> "Scanning"
        scanResultLabel != null -> scanResultLabel.orEmpty()
        else -> "$songCount tracks"
    }
    val updateReadout = when {
        isCheckingUpdate -> "Checking"
        betaChannel -> "Beta · v${BuildConfig.VERSION_NAME}"
        else -> "v${BuildConfig.VERSION_NAME}"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)

        // Row 1: EQ | Sleep
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            InstrumentTile(
                microLabel = "EQ",
                title = "Equalizer",
                readout = eqStateLabel,
                accentReadout = isEqActive,
                onClick = onEqualizerClick,
                contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp, end = 16.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(colors.divider)
            )
            InstrumentTile(
                microLabel = "TIMER",
                title = "Sleep",
                readout = sleepTimerLabel,
                accentReadout = isSleepTimerActive,
                onClick = onSleepTimerClick,
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, bottom = 16.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Crosshair horizontal hairline with per-half live aura sweep slots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HairlineSweepBar(
                progress = scanSweep.value,
                alpha = scanAlpha.value,
                headColor = headColor,
                haloColor = haloColor,
                reducedMotion = reducedMotion,
                modifier = Modifier.weight(1f)
            )
            HairlineSweepBar(
                progress = updateSweep.value,
                alpha = updateAlpha.value,
                headColor = headColor,
                haloColor = haloColor,
                reducedMotion = reducedMotion,
                modifier = Modifier.weight(1f)
            )
        }

        // Row 2: Rescan | Update
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            InstrumentTile(
                microLabel = "INDEX",
                title = "Rescan",
                readout = scanReadout,
                accentReadout = scanBusy || scanResultLabel != null,
                enabled = !scanBusy,
                onClick = {
                    pulseTrigger++
                    onRescanClick()
                },
                contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp, end = 16.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(colors.divider)
            )
            if (BuildConfig.SELF_UPDATE_ENABLED) {
                InstrumentTile(
                    microLabel = "BUILD",
                    title = "Update",
                    readout = updateReadout,
                    accentReadout = isCheckingUpdate,
                    enabled = !isCheckingUpdate,
                    onClick = onCheckForUpdatesClick,
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, bottom = 16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            } else {
                InstrumentTile(
                    microLabel = "POLICY",
                    title = "Privacy",
                    readout = "View online",
                    accentReadout = false,
                    onClick = onPrivacyPolicyClick,
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, bottom = 16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}

@Composable
private fun InstrumentTile(
    microLabel: String,
    title: String,
    readout: String,
    accentReadout: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)

    Column(
        modifier = modifier
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(contentPadding),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = microLabel,
                style = FlacifyTheme.typography.playbackTimestamp.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = colors.tertiaryText,
                maxLines = 1
            )
            Text(
                text = "↗",
                style = FlacifyTheme.typography.bodyMedium.copy(
                    fontSize = 12.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = colors.tertiaryText,
                maxLines = 1
            )
        }

        Column {
            Text(
                text = title,
                style = FlacifyTheme.typography.heading2.copy(
                    fontSize = 22.sp,
                    lineHeight = 25.sp,
                    letterSpacing = (-0.6).sp,
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = readout,
                style = if (accentReadout) {
                    FlacifyTheme.typography.playbackTimestamp.copy(
                        fontSize = 11.sp,
                        brush = auraTextBrush,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                } else {
                    FlacifyTheme.typography.playbackTimestamp.copy(
                        fontSize = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                    )
                },
                color = if (accentReadout) Color.Unspecified else colors.tertiaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HairlineSweepBar(
    progress: Float,
    alpha: Float,
    headColor: Color,
    haloColor: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = FlacifyTheme.colors
    Box(
        modifier = modifier.height(1.5.dp),
        contentAlignment = Alignment.Center
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
        Canvas(modifier = Modifier.fillMaxSize()) {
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
                val segWidth = w * 0.48f
                val startX = (w + segWidth) * progress - segWidth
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

private const val PRIVACY_POLICY_URL = "https://santhoshh-r.github.io/Flacify/privacy.html"

private fun openPrivacyPolicy(context: Context, toast: com.flacify.music.core.ui.component.FlacifyToastState?) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)))
    }.onFailure {
        toast?.show("No browser available to open privacy policy")
    }
}

private val RescanEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
private fun MinimalSettingRow(
    label: String,
    value: String,
    accentValue: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(vertical = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = FlacifyTheme.typography.bodyLarge.copy(
                    fontSize = 16.5.sp,
                    letterSpacing = (-0.25).sp,
                    fontWeight = FontWeight.Normal,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = if (enabled) colors.primaryText else colors.tertiaryText
            )
            if (value.isNotEmpty()) {
                Text(
                    text = value,
                    style = if (accentValue) {
                        FlacifyTheme.typography.playbackTimestamp.copy(
                            fontSize = 11.5.sp,
                            brush = auraTextBrush
                        )
                    } else {
                        FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.5.sp)
                    },
                    color = if (accentValue) Color.Unspecified else colors.tertiaryText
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
