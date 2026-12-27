package com.flacify.music.feature.lyrics

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyAuraBackdrop
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.Song
import com.flacify.music.core.ui.state.FlacifyStateLoader
import com.flacify.music.feature.nowplaying.LyricsUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Exhibition-page Lyrics screen:
 * full-canvas aura backdrop, whisper index header (zero icon clutter),
 * left-aligned poetry typography with gradient active line, and an
 * asymmetric watermark empty state with bottom thumb-arc text actions.
 */
@Composable
fun LyricsScreen(
    song: Song,
    currentPositionMs: Long,
    lyricsUiState: LyricsUiState,
    onSeek: (Long) -> Unit,
    onDismiss: () -> Unit,
    onImportFile: (Uri) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val listState = rememberLazyListState()
    var isUserScrolling by remember { mutableStateOf(false) }

    val lrcPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) onImportFile(uri)
    }

    BackHandler(enabled = true) { onDismiss() }

    LaunchedEffect(isUserScrolling) {
        if (isUserScrolling) {
            delay(3500)
            isUserScrolling = false
        }
    }

    val lyrics = (lyricsUiState as? LyricsUiState.Success)?.lyrics
    val activeIndex = lyrics?.findActiveLineIndex(currentPositionMs) ?: -1

    LaunchedEffect(activeIndex, isUserScrolling) {
        if (!isUserScrolling && activeIndex >= 0 && lyrics != null && lyrics.lines.isNotEmpty()) {
            listState.animateScrollToItem(
                index = activeIndex,
                scrollOffset = -320
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        FlacifyAuraBackdrop(intensity = 0.9f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Whisper index header (zero mic icon, zero clutter)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "05 / LYRICS",
                    style = FlacifyTheme.typography.playbackTimestamp.copy(
                        fontSize = 10.5.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = colors.tertiaryText
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Import",
                        style = FlacifyTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.secondaryText,
                        maxLines = 1,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { lrcPickerLauncher.launch("*/*") }
                            .padding(vertical = 14.dp, horizontal = 4.dp)
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Text(
                        text = "Close",
                        style = FlacifyTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.primaryText,
                        maxLines = 1,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onDismiss)
                            .padding(vertical = 14.dp)
                    )
                }
            }

            // Quiet left-aligned track signature
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 6.dp, bottom = 14.dp)
            ) {
                Text(
                    text = song.title,
                    style = FlacifyTheme.typography.heading2.copy(
                        fontSize = 22.sp,
                        letterSpacing = (-0.6).sp,
                        brush = auraTextBrush
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artistName.ifBlank { "Unknown" },
                    style = FlacifyTheme.typography.caption,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 24.dp),
                thickness = 0.5.dp,
                color = colors.divider
            )

            when (lyricsUiState) {
                is LyricsUiState.Loading -> {
                    FlacifyStateLoader(
                        text = "Reading lyrics…",
                        modifier = Modifier.weight(1f)
                    )
                }

                is LyricsUiState.Empty -> {
                    ExhibitionLyricsEmpty(
                        watermark = "Lyrics.",
                        caption = "No .lrc file found alongside this track.",
                        onImport = { lrcPickerLauncher.launch("*/*") },
                        onRescan = onRetry,
                        modifier = Modifier.weight(1f)
                    )
                }

                is LyricsUiState.Success -> {
                    if (lyricsUiState.isInstrumental) {
                        ExhibitionLyricsEmpty(
                            watermark = "Instr.",
                            caption = "Instrumental recording — no vocal lyrics.",
                            onImport = null,
                            onRescan = null,
                            modifier = Modifier.weight(1f)
                        )
                    } else if (lyricsUiState.lyrics.lines.isEmpty()) {
                        ExhibitionLyricsEmpty(
                            watermark = "Lyrics.",
                            caption = "No local lyrics indexed for this track.",
                            onImport = { lrcPickerLauncher.launch("*/*") },
                            onRescan = onRetry,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .pointerInput(Unit) {
                                    detectDragGestures { _, _ -> isUserScrolling = true }
                                },
                            contentPadding = PaddingValues(
                                start = 24.dp,
                                end = 24.dp,
                                top = 56.dp,
                                bottom = 180.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            itemsIndexed(lyricsUiState.lyrics.lines) { index, line ->
                                val isSync = lyricsUiState.lyrics.isSynchronized
                                val isActive = isSync && index == activeIndex
                                Text(
                                    text = line.text,
                                    style = FlacifyTheme.typography.heading1.copy(
                                        fontSize = if (isActive) 28.sp else 21.sp,
                                        lineHeight = if (isActive) 34.sp else 28.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        letterSpacing = if (isActive) (-0.9).sp else (-0.4).sp,
                                        brush = if (isActive) auraTextBrush else null
                                    ),
                                    color = when {
                                        isActive -> Color.Unspecified
                                        isSync -> colors.tertiaryText.copy(alpha = 0.42f)
                                        else -> colors.primaryText
                                    },
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = isSync) {
                                            onSeek(line.timestampMs)
                                            isUserScrolling = false
                                        }
                                        .graphicsLayer {
                                            alpha = if (!isSync || isActive) 1f else 0.7f
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExhibitionLyricsEmpty(
    watermark: String,
    caption: String,
    onImport: (() -> Unit)?,
    onRescan: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val auraHalo = FlacifyAura.haloColor(colors.isDark)
    val scope = rememberCoroutineScope()
    val importInteraction = remember { MutableInteractionSource() }
    val importPressed by importInteraction.collectIsPressedAsState()
    val importFlash = remember { Animatable(0f) }
    val glow = maxOf(if (importPressed) 1f else 0f, importFlash.value)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(1.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = watermark,
                style = FlacifyTheme.typography.displayHero.copy(
                    fontSize = 68.sp,
                    lineHeight = 66.sp,
                    letterSpacing = (-3.0).sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.tertiaryText.copy(alpha = 0.22f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = caption,
                style = FlacifyTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                color = colors.secondaryText
            )
        }

        if (onImport != null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(
                                interactionSource = importInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    scope.launch {
                                        importFlash.snapTo(1f)
                                        importFlash.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
                                    }
                                    onImport()
                                }
                            )
                            .padding(vertical = 12.dp, horizontal = 2.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (glow > 0.01f) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val r = size.height * 1.1f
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
                            text = "→ Import .lrc",
                            style = FlacifyTheme.typography.heading2.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                brush = auraTextBrush
                            ),
                            maxLines = 1
                        )
                    }

                    if (onRescan != null) {
                        Text(
                            text = "Rescan",
                            style = FlacifyTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.secondaryText,
                            maxLines = 1,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(onClick = onRescan)
                                .padding(vertical = 14.dp, horizontal = 4.dp)
                        )
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(1.dp))
        }
    }
}
