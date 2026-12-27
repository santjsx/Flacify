package com.flacify.music.feature.playlists

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.core.data.repository.PlaybackRepository
import com.flacify.music.core.data.repository.PlaylistRepository
import com.flacify.music.core.designsystem.theme.FlacifyAura
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.model.Playlist
import com.flacify.music.core.model.Song
import com.flacify.music.core.ui.component.ConfirmRemovalDialog
import com.flacify.music.core.ui.component.FlacifyAuraPanel
import com.flacify.music.core.ui.state.FlacifyEmptyStateLayout
import com.flacify.music.feature.favorites.ArchivalTrackRow
import com.flacify.music.feature.favorites.SquareHairlineAction
import kotlinx.coroutines.launch

private val PlaylistEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Full-canvas Swiss exhibition Playlists screen:
 * zero bottom sheets, zero stacked popup panels, zero drag handles.
 * Navigates seamlessly between the numbered archival index and collection detail
 * inside a single full-canvas FlacifyAuraPanel (pure #000000 OLED in dark mode,
 * warm atmospheric paper in light mode).
 */
@Composable
fun PlaylistsSheet(
    playlistRepository: PlaylistRepository,
    playbackRepository: PlaybackRepository,
    onBrowseSongs: () -> Unit,
    onDismiss: () -> Unit
) {
    val playlists by playlistRepository.getAllPlaylists().collectAsStateWithLifecycle(initialValue = emptyList())
    val currentSong by playbackRepository.currentSong.collectAsStateWithLifecycle()
    val isPlaying by playbackRepository.isPlaying.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var confirmDelete by remember(selectedPlaylist?.id) { mutableStateOf(false) }
    var songToRemove by remember(selectedPlaylist?.id) { mutableStateOf<Song?>(null) }

    val colors = FlacifyTheme.colors
    val auraTextBrush = FlacifyAura.textBrush(colors.isDark)
    val auraBarBrush = FlacifyAura.barBrush(colors.isDark)

    // Let system back return from playlist detail to the index before closing the panel
    BackHandler(enabled = selectedPlaylist != null) {
        selectedPlaylist = null
    }

    FlacifyAuraPanel(
        indexLabel = if (selectedPlaylist == null) "08 / PLAYLISTS" else "08 / COLLECTION",
        onDismiss = {
            if (selectedPlaylist != null) selectedPlaylist = null else onDismiss()
        },
        trailingActionLabel = if (selectedPlaylist == null) "New +" else "Delete",
        onTrailingAction = {
            if (selectedPlaylist == null) showCreateDialog = true else confirmDelete = true
        }
    ) {
        AnimatedContent(
            targetState = selectedPlaylist,
            transitionSpec = {
                val forward = targetState != null
                val slideIn = if (forward) 48 else -48
                val slideOut = if (forward) -48 else 48
                (slideInHorizontally(tween(240, easing = PlaylistEaseOut)) { slideIn } +
                    fadeIn(tween(200, easing = PlaylistEaseOut))) togetherWith
                    (slideOutHorizontally(tween(190, easing = PlaylistEaseOut)) { slideOut } +
                        fadeOut(tween(160, easing = PlaylistEaseOut)))
            },
            label = "playlistsFullCanvasNav",
            modifier = Modifier.fillMaxSize()
        ) { activePlaylist ->
            if (activePlaylist == null) {
                PlaylistIndexView(
                    playlists = playlists,
                    auraTextBrush = auraTextBrush,
                    onSelectPlaylist = { selectedPlaylist = it },
                    onCreatePlaylist = { showCreateDialog = true }
                )
            } else {
                val playlistSongs by playlistRepository
                    .getSongsForPlaylist(activePlaylist.id)
                    .collectAsStateWithLifecycle(initialValue = emptyList())

                PlaylistDetailView(
                    playlist = activePlaylist,
                    songs = playlistSongs,
                    currentSongId = currentSong?.id,
                    isPlaying = isPlaying,
                    auraTextBrush = auraTextBrush,
                    auraBarBrush = auraBarBrush,
                    onBack = { selectedPlaylist = null },
                    onPlayAll = {
                        if (playlistSongs.isNotEmpty()) {
                            playbackRepository.playSong(playlistSongs.first(), playlistSongs)
                        }
                    },
                    onShuffle = {
                        if (playlistSongs.isNotEmpty()) {
                            val shuffled = playlistSongs.shuffled()
                            playbackRepository.playSong(shuffled.first(), shuffled)
                        }
                    },
                    onPlaySong = { song -> playbackRepository.playSong(song, playlistSongs) },
                    onRemoveSong = { songToRemove = it },
                    onBrowseSongs = {
                        selectedPlaylist = null
                        onDismiss()
                        onBrowseSongs()
                    }
                )
            }
        }
    }

    if (showCreateDialog) {
        NewPlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { playlistRepository.createPlaylist(it) },
            onCreated = { showCreateDialog = false }
        )
    }

    if (confirmDelete && selectedPlaylist != null) {
        val target = selectedPlaylist!!
        ConfirmRemovalDialog(
            title = "Delete playlist?",
            message = "Delete “${target.name}”?",
            action = "Delete",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                scope.launch { playlistRepository.deletePlaylist(target.id) }
                confirmDelete = false
                selectedPlaylist = null
            }
        )
    }

    songToRemove?.let { song ->
        selectedPlaylist?.let { playlist ->
            ConfirmRemovalDialog(
                title = "Remove song?",
                message = "Remove “${song.title}” from “${playlist.name}”?",
                action = "Remove",
                onDismiss = { songToRemove = null },
                onConfirm = {
                    scope.launch { playlistRepository.removeSongFromPlaylist(playlist.id, song.id) }
                    songToRemove = null
                }
            )
        }
    }
}

@Composable
private fun PlaylistIndexView(
    playlists: List<Playlist>,
    auraTextBrush: Brush,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreatePlaylist: () -> Unit
) {
    val colors = FlacifyTheme.colors

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = 18.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "Playlists",
                style = FlacifyTheme.typography.displayHero.copy(
                    fontSize = 44.sp,
                    lineHeight = 46.sp,
                    letterSpacing = (-1.8).sp,
                    brush = auraTextBrush
                ),
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = playlists.size.toString(),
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

        if (playlists.isEmpty()) {
            // Rare asymmetric watermark empty state (zero queue icon, zero black rectangle box)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                Column {
                    Text(
                        text = "Lists.",
                        style = FlacifyTheme.typography.displayHero.copy(
                            fontSize = 66.sp,
                            lineHeight = 68.sp,
                            letterSpacing = (-2.6).sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = colors.tertiaryText.copy(alpha = 0.28f),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No local collections yet.",
                        style = FlacifyTheme.typography.bodyMedium,
                        color = colors.secondaryText
                    )
                }

                Box(modifier = Modifier.padding(bottom = 28.dp)) {
                    SquareHairlineAction(
                        label = "→ New playlist",
                        onClick = onCreatePlaylist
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
                itemsIndexed(playlists, key = { _, playlist -> playlist.id }) { index, playlist ->
                    ArchivalPlaylistRow(
                        index = index + 1,
                        playlist = playlist,
                        auraTextBrush = auraTextBrush,
                        onClick = { onSelectPlaylist(playlist) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchivalPlaylistRow(
    index: Int,
    playlist: Playlist,
    auraTextBrush: Brush,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val shiftProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = tween(durationMillis = FlacifyTheme.motion.durationMicro, easing = FlacifyTheme.motion.easeOut),
        label = "playlistRowShift"
    )
    val indexColor by animateColorAsState(
        targetValue = if (isPressed) colors.primaryText else colors.tertiaryText,
        animationSpec = tween(FlacifyTheme.motion.durationMicroExit, easing = FlacifyTheme.motion.easeOut),
        label = "playlistIndexColor"
    )
    val unitLabel = if (playlist.trackCount == 1) "track" else "tracks"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 24.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 78.dp)
                .padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = index.toString().padStart(2, '0'),
                style = FlacifyTheme.typography.playbackTimestamp.copy(
                    fontSize = 11.5.sp,
                    letterSpacing = 0.6.sp
                ),
                color = indexColor,
                modifier = Modifier.width(34.dp)
            )

            Text(
                text = playlist.name,
                style = FlacifyTheme.typography.heading1.copy(
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    letterSpacing = (-0.7).sp,
                    fontWeight = FontWeight.Medium,
                    brush = if (isPressed) auraTextBrush else null
                ),
                color = if (isPressed) Color.Unspecified else colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer { translationX = shiftProgress * 6.dp.toPx() }
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = playlist.trackCount.toString().padStart(2, '0'),
                    style = FlacifyTheme.typography.playbackTimestamp.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = colors.primaryText
                )
                Text(
                    text = unitLabel,
                    style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 10.sp),
                    color = colors.tertiaryText
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
    }
}

@Composable
private fun PlaylistDetailView(
    playlist: Playlist,
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    auraTextBrush: Brush,
    auraBarBrush: Brush,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onRemoveSong: (Song) -> Unit,
    onBrowseSongs: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val totalMinutes = remember(songs) { (songs.sumOf { it.durationMs } / 60_000L).toInt() }
    val metaLine = remember(songs.size, totalMinutes) {
        val word = if (songs.size == 1) "track" else "tracks"
        if (totalMinutes > 0) "${songs.size} $word  ·  $totalMinutes min"
        else "${songs.size} $word"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 18.dp)
        ) {
            Text(
                text = "← All playlists",
                style = FlacifyTheme.typography.bodyMedium,
                color = colors.secondaryText,
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clickable(role = Role.Button, onClick = onBack)
                    .padding(vertical = 8.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = playlist.name,
                style = FlacifyTheme.typography.displayHero.copy(
                    fontSize = 38.sp,
                    lineHeight = 42.sp,
                    letterSpacing = (-1.4).sp,
                    brush = auraTextBrush
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = metaLine,
                style = FlacifyTheme.typography.playbackTimestamp.copy(
                    fontSize = 11.5.sp,
                    letterSpacing = 0.2.sp
                ),
                color = colors.tertiaryText
            )

            if (songs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SquareHairlineAction(label = "Play all →", onClick = onPlayAll)
                    Text(
                        text = "Shuffle",
                        style = FlacifyTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.secondaryText,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Button, onClick = onShuffle)
                            .padding(vertical = 14.dp, horizontal = 4.dp)
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = colors.divider,
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        if (songs.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                Column {
                    Text(
                        text = "Empty.",
                        style = FlacifyTheme.typography.displayHero.copy(
                            fontSize = 62.sp,
                            lineHeight = 64.sp,
                            letterSpacing = (-2.4).sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = colors.tertiaryText.copy(alpha = 0.28f),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Add tracks from any song menu.",
                        style = FlacifyTheme.typography.bodyMedium,
                        color = colors.secondaryText
                    )
                }
                Box(modifier = Modifier.padding(bottom = 28.dp)) {
                    SquareHairlineAction(label = "→ Browse songs", onClick = onBrowseSongs)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
            ) {
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    val isRowPlaying = currentSongId == song.id && isPlaying
                    ArchivalTrackRow(
                        index = index + 1,
                        song = song,
                        isPlaying = isRowPlaying,
                        auraTextBrush = auraTextBrush,
                        auraBarBrush = auraBarBrush,
                        removeDescription = "Remove ${song.title} from ${playlist.name}",
                        onClick = { onPlaySong(song) },
                        onRemove = { onRemoveSong(song) }
                    )
                }
            }
        }
    }
}
