package com.flacify.music.feature.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.flacify.music.core.audio.equalizer.EqualizerController
import com.flacify.music.core.audio.timer.SleepTimerManager
import com.flacify.music.core.data.repository.PlaylistRepository
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.AdaptiveStatusBarsEffect
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.RepeatMode
import com.flacify.music.core.model.ShuffleMode
import kotlinx.coroutines.launch
import com.flacify.music.core.ui.component.ConfirmRemovalDialog
import com.flacify.music.core.ui.component.FlacifyAuraPanel
import com.flacify.music.core.ui.component.HighPrecisionScrubber
import com.flacify.music.core.ui.component.SmoothArtwork
import com.flacify.music.core.ui.component.SongRow
import com.flacify.music.feature.equalizer.EqualizerSheet
import com.flacify.music.feature.lyrics.LyricsScreen
import com.flacify.music.feature.playlists.AddToPlaylistSheet
import com.flacify.music.feature.timer.SleepTimerSheet

/**
 * Museum-print Now Playing screen:
 * pure canvas, zero top clutter, full-width square cover photograph,
 * bold editorial typography, hairline scrubber, 3 primary transport controls,
 * and a whisper-quiet typographic utility row at the bottom.
 */
@Composable
fun NowPlayingScreen(
    viewModel: NowPlayingViewModel,
    sleepTimerManager: SleepTimerManager,
    equalizerController: EqualizerController,
    playlistRepository: PlaylistRepository,
    onDismiss: () -> Unit,
    onGoToAlbum: (Long) -> Unit = {},
    onGoToArtist: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val currentPositionMs by viewModel.currentPositionMs.collectAsStateWithLifecycle()
    val durationMs by viewModel.durationMs.collectAsStateWithLifecycle()
    val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
    val shuffleMode by viewModel.shuffleMode.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val lyricsUiState by viewModel.lyricsUiState.collectAsStateWithLifecycle()

    var showQueueSheet by remember { mutableStateOf(false) }
    var showClearQueueDialog by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showLyricsScreen by remember { mutableStateOf(false) }
    var showMoreMenuSheet by remember { mutableStateOf(false) }
    var showAudioInfoDialog by remember { mutableStateOf(false) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        if (showLyricsScreen) {
            showLyricsScreen = false
        } else {
            onDismiss()
        }
    }

    val dragScope = rememberCoroutineScope()
    val dragY = remember { Animatable(0f) }
    val motion = FlacifyTheme.motion

    LaunchedEffect(currentSong) {
        if (currentSong == null) onDismiss()
    }

    val song = currentSong ?: return
    val colors = FlacifyTheme.colors

    AdaptiveStatusBarsEffect(isLightBackground = !colors.isDark)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* Touch shield */ }
    ) {
        com.flacify.music.core.designsystem.theme.FlacifyAuraBackdrop(intensity = 0.85f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .graphicsLayer {
                    val y = dragY.value
                    translationY = y
                    if (y > 0f) {
                        alpha = (1f - (y / 1100f)).coerceIn(0.65f, 1f)
                    }
                },
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ── TOP & ARTWORK (1:1 finger-tracked, velocity-aware drag to dismiss) ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        val velocityTracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { velocityTracker.resetTracking() },
                            onVerticalDrag = { change, dragAmount ->
                                if (dragAmount > 0f || dragY.value > 0f) {
                                    change.consume()
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    val next = (dragY.value + dragAmount).coerceAtLeast(0f)
                                    dragScope.launch { dragY.snapTo(next) }
                                }
                            },
                            onDragEnd = {
                                val velocityY = velocityTracker.calculateVelocity().y
                                if (dragY.value > 160f || velocityY > 900f) {
                                    onDismiss()
                                }
                                dragScope.launch {
                                    dragY.animateTo(
                                        targetValue = 0f,
                                        initialVelocity = velocityY.coerceAtMost(2400f),
                                        animationSpec = motion.spatialSpring
                                    )
                                }
                            },
                            onDragCancel = {
                                dragScope.launch {
                                    dragY.animateTo(0f, animationSpec = motion.spatialSpring)
                                }
                            }
                        )
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 11.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = FlacifyIcons.ChevronDown,
                            contentDescription = "Close",
                            tint = colors.primaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = { showMoreMenuSheet = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = FlacifyIcons.More,
                            contentDescription = "Options",
                            tint = colors.primaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Compact right-anchored editorial cover sleeve with zero-flash crossfade
                SmoothArtwork(
                    artworkUri = song.artworkUri.takeIf { song.hasValidArtwork },
                    contentDescription = "${song.title} artwork",
                    fallbackIconSize = 40.dp,
                    crossfadeMs = 520,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(end = 24.dp)
                        .fillMaxWidth(0.60f)
                        .aspectRatio(1f)
                        .clip(FlacifyTheme.shapes.micro)
                        .background(colors.surfaceVariant)
                )
            }

            // ── TYPOGRAPHY, SCRUBBER, TRANSPORT & WHISPER FOOTER ──
            val auraTitleBrush = com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(colors.isDark)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    AnimatedContent(
                        targetState = song,
                        contentKey = { it.id },
                        transitionSpec = {
                            (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(240, easing = FastOutSlowInEasing)) { 10 }) togetherWith
                                (fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                    slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { -10 })
                        },
                        modifier = Modifier.weight(1f),
                        label = "nowPlayingMetaCrossfade"
                    ) { displayedSong ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Fixed 2-line slot prevents any vertical layout shift between short and long titles
                            Text(
                                text = displayedSong.title,
                                style = FlacifyTheme.typography.playerSongTitle.copy(brush = auraTitleBrush),
                                minLines = 2,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = displayedSong.artistName.ifBlank { "Unknown" },
                                style = FlacifyTheme.typography.playerArtistName,
                                color = colors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { viewModel.toggleFavorite(song) },
                        modifier = Modifier
                            .offset(x = 12.dp, y = (-6).dp)
                            .size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) FlacifyIcons.HeartFilled else FlacifyIcons.HeartOutline,
                            contentDescription = if (isFavorite) "Remove favorite" else "Favorite",
                            tint = if (isFavorite) com.flacify.music.core.designsystem.theme.FlacifyAura.haloColor(colors.isDark) else colors.tertiaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                HighPrecisionScrubber(
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    trackKey = song.id,
                    onSeek = viewModel::seekTo,
                    trackColor = colors.divider,
                    progressColor = colors.primaryText,
                    textColor = colors.tertiaryText
                )

                // Whisper single-word quality cue ONLY when lossless (fixed 20dp slot, smooth fade)
                val qualityAlpha by animateFloatAsState(
                    targetValue = if (song.isLossless) 1f else 0f,
                    animationSpec = tween(durationMillis = 220),
                    label = "qualityCueAlpha"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (qualityAlpha > 0.01f) {
                        Text(
                            text = if (song.audioQuality?.isHiRes == true) "HI-RES" else "LOSSLESS",
                            style = FlacifyTheme.typography.playbackTimestamp,
                            color = colors.tertiaryText,
                            modifier = Modifier
                                .graphicsLayer { alpha = qualityAlpha }
                                .clickable(enabled = song.isLossless) { showAudioInfoDialog = true }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Bespoke Editorial Typographic Transport Deck (Prev · Play/Pause · Next)
                EditorialTransportDeck(
                    isPlaying = isPlaying,
                    onPrevious = viewModel::skipToPrevious,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::skipToNext
                )

                Spacer(modifier = Modifier.height(34.dp))

                // Whisper typographic bottom links
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerTextLink(label = "Queue", active = false) { showQueueSheet = true }
                    PlayerTextLink(label = "Lyrics", active = false) { showLyricsScreen = true }
                    PlayerTextLink(
                        label = "Shuffle",
                        active = shuffleMode == ShuffleMode.ON
                    ) { viewModel.toggleShuffle() }
                    PlayerTextLink(
                        label = if (repeatMode == RepeatMode.ONE) "Repeat 1" else "Repeat",
                        active = repeatMode != RepeatMode.OFF
                    ) { viewModel.toggleRepeat() }
                }
            }
        }

        // ── 02 / QUEUE — FULL-CANVAS EXHIBITION PANEL ──
        if (showQueueSheet) {
            val isDark = colors.isDark
            val auraTextBrush = FlacifyAura.textBrush(isDark)
            val auraBarBrush = FlacifyAura.barBrush(isDark)
            FlacifyAuraPanel(
                indexLabel = "02 / QUEUE",
                onDismiss = { showQueueSheet = false },
                trailingActionLabel = if (queue.isNotEmpty()) "Clear" else null,
                onTrailingAction = { showClearQueueDialog = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 12.dp, bottom = 18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "Queue",
                        style = FlacifyTheme.typography.displayHero.copy(
                            fontSize = 42.sp,
                            lineHeight = 46.sp,
                            letterSpacing = (-1.4).sp,
                            brush = auraTextBrush
                        ),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = queue.size.toString(),
                        style = FlacifyTheme.typography.playbackTimestamp.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = colors.tertiaryText,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = colors.divider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                if (queue.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Column {
                            Text(
                                text = "Empty.",
                                style = FlacifyTheme.typography.displayHero.copy(
                                    fontSize = 52.sp,
                                    letterSpacing = (-1.8).sp
                                ),
                                fontWeight = FontWeight.Bold,
                                color = colors.tertiaryText.copy(alpha = 0.35f)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Play a song or album to fill the queue.",
                                style = FlacifyTheme.typography.bodyMedium,
                                color = colors.secondaryText
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
                    ) {
                        itemsIndexed(queue, key = { index, item -> "${item.id}_$index" }) { index, queueSong ->
                            val isRowPlaying = song.id == queueSong.id && isPlaying
                            Box(modifier = Modifier.fillMaxWidth()) {
                                if (isRowPlaying) {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .fillMaxHeight()
                                                .padding(vertical = 10.dp)
                                                .width(2.5.dp)
                                                .background(auraBarBrush)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        SongRow(
                                            song = queueSong,
                                            isPlaying = isRowPlaying,
                                            trackIndex = index + 1,
                                            onClick = {
                                                viewModel.playQueueItem(queueSong)
                                                showQueueSheet = false
                                            }
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clickable(
                                                role = Role.Button,
                                                onClick = { viewModel.removeFromQueue(index) }
                                            )
                                            .semantics {
                                                contentDescription = "Remove ${queueSong.title} from queue"
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "—",
                                            style = FlacifyTheme.typography.bodyLarge.copy(
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = colors.tertiaryText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── 01 / MENU — FULL-CANVAS POSTER COMMAND PANEL ──
        if (showMoreMenuSheet) {
            val isDark = colors.isDark
            val auraTextBrush = FlacifyAura.textBrush(isDark)
            val formatLabel = remember(song.mimeType, song.mediaUri) {
                val fromMime = song.mimeType
                    .substringAfterLast('/')
                    .substringBefore(';')
                    .uppercase()
                    .takeIf { it.isNotBlank() && it != "OCTET-STREAM" && it != "MPEG" }
                val fromUri = song.mediaUri
                    .substringAfterLast('.', "")
                    .substringBefore('?')
                    .uppercase()
                    .takeIf { it.isNotBlank() && it.length <= 5 }
                when {
                    fromMime != null -> fromMime
                    fromUri != null -> fromUri
                    song.mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
                    else -> null
                }
            }
            val colophon = remember(formatLabel, song.sampleRate, song.bitrate) {
                buildList {
                    if (formatLabel != null) add(formatLabel)
                    if (song.sampleRate > 0) add("${song.sampleRate} Hz")
                    if (song.bitrate > 0) add("${song.bitrate / 1000} kbps")
                }.joinToString("  ·  ")
            }

            FlacifyAuraPanel(
                indexLabel = "01 / MENU",
                onDismiss = { showMoreMenuSheet = false }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp)
                ) {
                    Spacer(modifier = Modifier.height(14.dp))
                    // Track signature header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = song.title,
                                style = FlacifyTheme.typography.heading1.copy(
                                    fontSize = 28.sp,
                                    lineHeight = 32.sp,
                                    letterSpacing = (-0.9).sp,
                                    brush = auraTextBrush
                                ),
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = song.artistName,
                                style = FlacifyTheme.typography.bodyMedium,
                                color = colors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(18.dp))
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(FlacifyTheme.shapes.micro)
                                .background(colors.surfaceVariant)
                        ) {
                            SmoothArtwork(
                                artworkUri = if (song.hasValidArtwork) song.artworkUri else null,
                                contentDescription = song.albumTitle,
                                modifier = Modifier.fillMaxSize(),
                                fallbackIconSize = 20.dp,
                                crossfadeMs = 360
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Monumental numbered poster commands
                    EditorialMenuCommand(index = "01", title = "Add to playlist") {
                        showMoreMenuSheet = false
                        showAddToPlaylistSheet = true
                    }
                    EditorialMenuCommand(index = "02", title = "Go to album") {
                        showMoreMenuSheet = false
                        onGoToAlbum(song.albumId)
                    }
                    EditorialMenuCommand(index = "03", title = "Go to artist") {
                        showMoreMenuSheet = false
                        onGoToArtist(song.artistId)
                    }
                    EditorialMenuCommand(index = "04", title = "Equalizer") {
                        showMoreMenuSheet = false
                        showEqualizerSheet = true
                    }
                    EditorialMenuCommand(index = "05", title = "Sleep timer") {
                        showMoreMenuSheet = false
                        showSleepTimerSheet = true
                    }
                    EditorialMenuCommand(index = "06", title = "Audio details") {
                        showMoreMenuSheet = false
                        showAudioInfoDialog = true
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (colophon.isNotBlank()) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                        Text(
                            text = colophon,
                            style = FlacifyTheme.typography.playbackTimestamp.copy(
                                fontSize = 11.sp,
                                letterSpacing = 0.4.sp
                            ),
                            color = colors.tertiaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 18.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(18.dp))
                    }
                }
            }
        }

        if (showAddToPlaylistSheet) {
            AddToPlaylistSheet(
                song = song,
                playlistRepository = playlistRepository,
                onDismiss = { showAddToPlaylistSheet = false }
            )
        }

        if (showAudioInfoDialog) {
            AudioInformationDialog(
                song = song,
                onDismiss = { showAudioInfoDialog = false }
            )
        }

        if (showClearQueueDialog) {
            ConfirmRemovalDialog(
                title = "Clear queue?",
                message = "Remove all upcoming tracks.",
                action = "Clear",
                onDismiss = { showClearQueueDialog = false },
                onConfirm = {
                    viewModel.clearQueue()
                    showClearQueueDialog = false
                }
            )
        }

        if (showSleepTimerSheet) {
            SleepTimerSheet(
                timerManager = sleepTimerManager,
                onDismiss = { showSleepTimerSheet = false }
            )
        }

        if (showEqualizerSheet) {
            EqualizerSheet(
                equalizerController = equalizerController,
                onDismiss = { showEqualizerSheet = false }
            )
        }

        if (showLyricsScreen) {
            LyricsScreen(
                song = song,
                currentPositionMs = currentPositionMs,
                lyricsUiState = lyricsUiState,
                onSeek = viewModel::seekTo,
                onDismiss = { showLyricsScreen = false },
                onImportFile = viewModel::importLyricsFile,
                onRetry = viewModel::refreshLyrics
            )
        }
    }
}

@Composable
private fun PlayerTextLink(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val labelColor by animateColorAsState(
        targetValue = if (active) FlacifyTheme.colors.primaryText else FlacifyTheme.colors.tertiaryText,
        animationSpec = tween(durationMillis = 160),
        label = "playerLinkColor"
    )
    val dotAlpha by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "playerLinkDotAlpha"
    )
    val isDark = FlacifyTheme.colors.isDark
    val auraTextBrush = com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(isDark)
    val auraBarBrush = com.flacify.music.core.designsystem.theme.FlacifyAura.barBrush(isDark)
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = if (active) {
                FlacifyTheme.typography.caption.copy(brush = auraTextBrush)
            } else {
                FlacifyTheme.typography.caption
            },
            fontWeight = FontWeight.Medium,
            color = if (active) androidx.compose.ui.graphics.Color.Unspecified else labelColor,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(width = 14.dp, height = 2.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(auraBarBrush)
        )
    }
}

@Composable
private fun EditorialMenuCommand(
    index: String,
    title: String,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val isDark = colors.isDark
    val auraTextBrush = FlacifyAura.textBrush(isDark)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shiftProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(durationMillis = FlacifyTheme.motion.durationMicro, easing = FlacifyTheme.motion.easeOut),
        label = "menuCommandShift"
    )
    val indexColor by animateColorAsState(
        targetValue = if (isPressed) colors.primaryText else colors.tertiaryText,
        animationSpec = tween(durationMillis = FlacifyTheme.motion.durationMicroExit, easing = FlacifyTheme.motion.easeOut),
        label = "menuCommandIndexColor"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = index,
            style = FlacifyTheme.typography.playbackTimestamp.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp
            ),
            color = indexColor,
            modifier = Modifier.width(38.dp)
        )
        Text(
            text = title,
            style = FlacifyTheme.typography.heading1.copy(
                fontSize = 25.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.6).sp,
                brush = if (isPressed) auraTextBrush else null
            ),
            fontWeight = FontWeight.Medium,
            color = if (isPressed) Color.Unspecified else colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer { translationX = shiftProgress * 6.dp.toPx() }
        )
    }
}

/**
 * Signature Swiss editorial typographic transport deck:
 * [← Prev]   ·   [Play / Pause]   ·   [Next →]
 * Framed with razor-thin 0.5.dp hairline borders, zero continuous playing animation,
 * and a velvety clipped click-only aura wash. Locked horizontal sizing prevents shifts.
 */
@Composable
private fun EditorialTransportDeck(
    isPlaying: Boolean,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EditorialSkipTextButton(
            label = "← Prev",
            contentDesc = "Previous track",
            nudgeX = (-3).dp,
            alignment = Alignment.CenterStart,
            onClick = onPrevious,
            modifier = Modifier.weight(1f)
        )

        EditorialPlayPauseButton(
            isPlaying = isPlaying,
            onClick = onTogglePlayPause
        )

        EditorialSkipTextButton(
            label = "Next →",
            contentDesc = "Next track",
            nudgeX = 3.dp,
            alignment = Alignment.CenterEnd,
            onClick = onNext,
            modifier = Modifier.weight(1f)
        )
    }
}

private val TransportEaseOut = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
private fun EditorialPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val isDark = colors.isDark
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val auraTextBrush = FlacifyAura.textBrush(isDark)
    val auraHalo = FlacifyAura.haloColor(isDark)
    val shape = androidx.compose.ui.graphics.RectangleShape

    // Velvety non-bouncy press compression
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.945f else 1f,
        animationSpec = tween(
            durationMillis = if (isPressed) 110 else 280,
            easing = TransportEaseOut
        ),
        label = "playPauseScale"
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 90 else 320,
            easing = TransportEaseOut
        ),
        label = "playPausePressGlow"
    )

    // One-shot smooth expanding aura click wave (zero idle animation while playing)
    val tapFlash = remember { Animatable(0f) }
    val pulse = remember { Animatable(1f) }
    val clickIntensity = maxOf(pressGlow, tapFlash.value)

    val restingBorderColor = if (isDark) {
        Color.White.copy(alpha = if (isPlaying) 0.24f else 0.16f)
    } else {
        colors.primaryText.copy(alpha = if (isPlaying) 0.24f else 0.15f)
    }
    val borderColor by animateColorAsState(
        targetValue = if (clickIntensity > 0.08f) {
            auraHalo.copy(alpha = (if (isDark) 0.58f else 0.48f) * clickIntensity.coerceIn(0.45f, 1f))
        } else {
            restingBorderColor
        },
        animationSpec = tween(durationMillis = 220, easing = TransportEaseOut),
        label = "playPauseBorderColor"
    )

    Box(
        modifier = Modifier
            .width(128.dp)
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .semantics { contentDescription = if (isPlaying) "Pause" else "Play" }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    scope.launch {
                        tapFlash.snapTo(1f)
                        tapFlash.animateTo(0f, tween(460, easing = TransportEaseOut))
                    }
                    scope.launch {
                        pulse.snapTo(0f)
                        pulse.animateTo(1f, tween(520, easing = TransportEaseOut))
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        // Click-only clipped aura wash & expanding ring + crisp 0.5.dp square hairline border
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.width * 0.62f

            if (clickIntensity > 0.01f) {
                val touchPeak = (if (isDark) 0.24f else 0.18f) * clickIntensity
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to auraHalo.copy(alpha = touchPeak),
                        0.68f to auraHalo.copy(alpha = touchPeak * 0.28f),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = baseRadius
                    ),
                    radius = baseRadius,
                    center = center
                )
            }

            val p = pulse.value
            if (p < 0.999f) {
                val pulseRadius = size.width * (0.18f + 0.58f * p)
                val pulseAlpha = (1f - p) * (if (isDark) 0.24f else 0.18f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.66f to auraHalo.copy(alpha = pulseAlpha),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = pulseRadius
                    ),
                    radius = pulseRadius,
                    center = center
                )
            }

            val strokePx = 0.5.dp.toPx()
            val inset = strokePx / 2f
            drawRect(
                color = borderColor,
                topLeft = Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - strokePx, size.height - strokePx),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx)
            )
        }

        AnimatedContent(
            targetState = isPlaying,
            transitionSpec = {
                val dir = if (targetState) 9 else -9
                (slideInVertically(animationSpec = tween(220, easing = TransportEaseOut)) { dir } +
                    fadeIn(animationSpec = tween(200, easing = TransportEaseOut))) togetherWith
                    (slideOutVertically(animationSpec = tween(170, easing = TransportEaseOut)) { -dir } +
                        fadeOut(animationSpec = tween(150, easing = TransportEaseOut)))
            },
            label = "editorialPlayPauseText"
        ) { playing ->
            val useGradient = playing || clickIntensity > 0.15f
            Text(
                text = if (playing) "Pause" else "Play",
                style = FlacifyTheme.typography.displayHero.copy(
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    letterSpacing = (-0.7).sp,
                    fontWeight = FontWeight.SemiBold,
                    brush = if (useGradient) auraTextBrush else null
                ),
                color = if (useGradient) Color.Unspecified else colors.primaryText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EditorialSkipTextButton(
    label: String,
    contentDesc: String,
    nudgeX: androidx.compose.ui.unit.Dp,
    alignment: Alignment,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FlacifyTheme.colors
    val isDark = colors.isDark
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val auraTextBrush = FlacifyAura.textBrush(isDark)
    val auraHalo = FlacifyAura.haloColor(isDark)
    val shape = androidx.compose.ui.graphics.RectangleShape

    val tapFlash = remember { Animatable(0f) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.945f else 1f,
        animationSpec = tween(
            durationMillis = if (isPressed) 110 else 280,
            easing = TransportEaseOut
        ),
        label = "skipTextScale"
    )
    val nudgeProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) FlacifyTheme.motion.durationMicroExit else FlacifyTheme.motion.durationNormal,
            easing = FlacifyTheme.motion.easeOut
        ),
        label = "skipTextNudge"
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isPressed) 90 else 320,
            easing = FlacifyTheme.motion.easeOut
        ),
        label = "skipPressGlow"
    )
    val glowIntensity = maxOf(pressGlow, tapFlash.value)
    val showGradient = glowIntensity > 0.14f

    val restingBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        colors.primaryText.copy(alpha = 0.14f)
    }
    val motion = FlacifyTheme.motion
    val borderColor by animateColorAsState(
        targetValue = if (glowIntensity > 0.08f) {
            auraHalo.copy(alpha = (if (isDark) 0.55f else 0.45f) * glowIntensity.coerceIn(0.45f, 1f))
        } else {
            restingBorderColor
        },
        animationSpec = tween(durationMillis = motion.durationNormal, easing = motion.easeOut),
        label = "skipBorderColor"
    )

    Box(
        modifier = modifier,
        contentAlignment = alignment
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .height(48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .semantics { contentDescription = contentDesc }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        scope.launch {
                            tapFlash.snapTo(1f)
                            tapFlash.animateTo(0f, tween(420, easing = motion.easeOut))
                        }
                        onClick()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                if (glowIntensity > 0.01f) {
                    val r = size.width * 0.65f
                    val peak = (if (isDark) 0.22f else 0.17f) * glowIntensity
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to auraHalo.copy(alpha = peak),
                            0.70f to auraHalo.copy(alpha = peak * 0.26f),
                            1.0f to Color.Transparent,
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(size.width / 2f, size.height / 2f)
                    )
                }
                val strokePx = 0.5.dp.toPx()
                val inset = strokePx / 2f
                drawRect(
                    color = borderColor,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - strokePx, size.height - strokePx),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx)
                )
            }

            Text(
                text = label,
                style = FlacifyTheme.typography.button.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.2).sp,
                    brush = if (showGradient) auraTextBrush else null
                ),
                color = if (showGradient) Color.Unspecified else colors.secondaryText,
                maxLines = 1,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .graphicsLayer { translationX = nudgeProgress * nudgeX.toPx() }
            )
        }
    }
}


