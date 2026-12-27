package com.flacify.music.feature.home

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.flacify.music.core.data.scanner.ScanStatus
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.designsystem.theme.bounceClick
import com.flacify.music.core.model.Song
import com.flacify.music.core.ui.component.FlacifyGlassSheet
import com.flacify.music.core.ui.component.SongRow
import com.flacify.music.core.ui.component.rememberFloatingDockBottomClearance
import com.flacify.music.core.ui.state.FlacifyEmptyStateLayout
import com.flacify.music.feature.playlists.AddToPlaylistSheet

/**
 * Tacto × Fabrica × Katie Hunter inspired editorial Home poster:
 * generous negative space, single bold inverted hero block,
 * 3 typographic directional index links, and a quiet 5-track recent list.
 */
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToSearch: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onNavigateToSettings: () -> Unit = {},
    onNavigateToSongs: () -> Unit = {},
    onNavigateToAlbums: () -> Unit = {},
    onNavigateToArtists: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val albumCount by viewModel.albumCount.collectAsStateWithLifecycle()
    val artistCount by viewModel.artistCount.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentPlayingSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val bottomClearance = rememberFloatingDockBottomClearance(hasActiveTrack = currentSong != null)

    var selectedSongForOptions by remember { mutableStateOf<Song?>(null) }
    var showAddToPlaylistSong by remember { mutableStateOf<Song?>(null) }

    BackHandler(enabled = selectedSongForOptions != null || showAddToPlaylistSong != null) {
        when {
            showAddToPlaylistSong != null -> showAddToPlaylistSong = null
            selectedSongForOptions != null -> selectedSongForOptions = null
        }
    }

    val colors = FlacifyTheme.colors
    val featuredSong = currentSong ?: recentlyAdded.firstOrNull()
    val recentPreview = remember(recentlyAdded) { recentlyAdded.take(5) }

    val auraTextBrush = com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(colors.isDark)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomClearance)
    ) {
        // 1. Whisper top bar: brand wordmark + single quiet Search link
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "flacify®",
                    style = FlacifyTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = colors.primaryText
                )
                Text(
                    text = "Search",
                    style = FlacifyTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                    maxLines = 1,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onNavigateToSearch)
                        .padding(vertical = 14.dp)
                )
            }
        }

        // 2. Oversized Editorial Headline with Cobalt -> Azure -> Cyan Aura Gradient
        item {
            Text(
                text = "Listen.",
                style = FlacifyTheme.typography.displayHero.copy(
                    fontSize = 58.sp,
                    lineHeight = 56.sp,
                    letterSpacing = (-2.6).sp,
                    fontWeight = FontWeight.Bold,
                    brush = auraTextBrush
                ),
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(28.dp))
        }

        // 3. Empty state if no songs indexed
        if (songCount == 0 && scanStatus !is ScanStatus.Scanning) {
            item {
                FlacifyEmptyStateLayout(
                    title = "No music yet.",
                    explanation = "Scan your device to start listening.",
                    icon = FlacifyIcons.MusicNote,
                    primaryActionLabel = "Scan library",
                    onPrimaryAction = { viewModel.scanLibrary() }
                )
            }
        } else {
            // 4. Fabrica-inspired single high-contrast inverted hero card (locked to 24dp rail)
            if (featuredSong != null) {
                item {
                    HeroTrackBlock(
                        song = featuredSong,
                        isActive = currentSong?.id == featuredSong.id,
                        isPlaying = currentSong?.id == featuredSong.id && isPlaying,
                        onClick = {
                            if (currentSong?.id == featuredSong.id) {
                                viewModel.togglePlayPause()
                            } else {
                                viewModel.playSong(featuredSong, recentlyAdded)
                            }
                        },
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }

            // 5. Tacto-style stacked directional index links (zero boxes, zero icons)
            item {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    thickness = 0.5.dp,
                    color = colors.divider
                )
                EditorialIndexLink(
                    title = "Songs",
                    count = songCount,
                    onClick = onNavigateToSongs
                )
                EditorialIndexLink(
                    title = "Albums",
                    count = albumCount,
                    onClick = onNavigateToAlbums
                )
                EditorialIndexLink(
                    title = "Artists",
                    count = artistCount,
                    onClick = onNavigateToArtists
                )
                Spacer(modifier = Modifier.height(40.dp))
            }

            // 6. Quiet 5-track Recent preview
            if (recentPreview.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent",
                            style = FlacifyTheme.typography.caption,
                            color = colors.tertiaryText
                        )
                        Text(
                            text = "All ↗",
                            style = FlacifyTheme.typography.caption,
                            color = colors.secondaryText,
                            modifier = Modifier.clickable(onClick = onNavigateToSongs)
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        thickness = 0.5.dp,
                        color = colors.divider
                    )
                }

                items(recentPreview, key = { it.id }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSong?.id == song.id && isPlaying,
                        onClick = { viewModel.playSong(song, recentlyAdded) },
                        onMoreClick = { selectedSongForOptions = song }
                    )
                }
            }
        }
    }

    // Minimal Song Options Sheet
    selectedSongForOptions?.let { song ->
        FlacifyGlassSheet(onDismissRequest = { selectedSongForOptions = null }) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = song.title,
                    style = FlacifyTheme.typography.heading2,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artistName,
                    style = FlacifyTheme.typography.caption,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
                SheetTextAction("Play next") {
                    viewModel.playNext(song)
                    selectedSongForOptions = null
                    Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                }
                SheetTextAction(if (song.isFavorite) "Remove favorite" else "Favorite") {
                    viewModel.toggleFavorite(song)
                    selectedSongForOptions = null
                }
                SheetTextAction("Add to playlist") {
                    selectedSongForOptions = null
                    showAddToPlaylistSong = song
                }
            }
        }
    }

    showAddToPlaylistSong?.let { song ->
        AddToPlaylistSheet(
            song = song,
            playlists = playlists,
            onAdd = { viewModel.addSongToPlaylist(it, song.id) },
            onCreate = { viewModel.createPlaylist(it, song.id) },
            onDismiss = { showAddToPlaylistSong = null }
        )
    }
}

@Composable
private fun HeroTrackBlock(
    song: Song,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = FlacifyTheme.colors.accent
    val fg = FlacifyTheme.colors.onAccent
    val fgMuted = fg.copy(alpha = 0.68f)
    val outerShape = FlacifyTheme.shapes.large
    val innerShape = FlacifyTheme.shapes.micro

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(216.dp)
            .bounceClick(scaleDown = 0.985f, onClick = onClick)
            .clip(outerShape)
            .background(bg)
            .padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(innerShape)
                    .background(fg.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                if (song.hasValidArtwork) {
                    AsyncImage(
                        model = song.artworkUri,
                        contentDescription = "${song.title} artwork",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        imageVector = FlacifyIcons.MusicNote,
                        contentDescription = null,
                        tint = fgMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = if (isActive && isPlaying) "Playing" else if (isActive) "Paused" else "Latest",
                style = FlacifyTheme.typography.caption,
                color = fgMuted
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text(
                    text = song.title,
                    style = FlacifyTheme.typography.heading1.copy(
                        fontSize = 26.sp,
                        lineHeight = 29.sp,
                        letterSpacing = (-0.9).sp
                    ),
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = song.artistName.ifBlank { "Unknown" },
                    style = FlacifyTheme.typography.bodyMedium,
                    color = fgMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(fg),
                contentAlignment = Alignment.Center
            ) {
                val showPause = isActive && isPlaying
                AnimatedContent(
                    targetState = showPause,
                    transitionSpec = {
                        (scaleIn(initialScale = 0.78f, animationSpec = tween(140)) + fadeIn(tween(120))) togetherWith
                            (scaleOut(targetScale = 0.78f, animationSpec = tween(120)) + fadeOut(tween(100)))
                    },
                    label = "heroPlayPause"
                ) { paused ->
                    Icon(
                        imageVector = if (paused) FlacifyIcons.Pause else FlacifyIcons.Play,
                        contentDescription = if (paused) "Pause" else "Play",
                        tint = bg,
                        modifier = Modifier
                            .size(20.dp)
                            .offset(x = if (paused) 0.dp else 1.5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialIndexLink(
    title: String,
    count: Int,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "↘",
                    style = FlacifyTheme.typography.heading2,
                    color = FlacifyTheme.colors.tertiaryText
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = title,
                    style = FlacifyTheme.typography.heading1.copy(
                        fontSize = 26.sp,
                        lineHeight = 28.sp,
                        letterSpacing = (-0.8).sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FlacifyTheme.colors.primaryText
                )
            }
            Text(
                text = count.toString(),
                style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 12.sp),
                color = FlacifyTheme.colors.tertiaryText
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp),
            thickness = 0.5.dp,
            color = FlacifyTheme.colors.divider
        )
    }
}

@Composable
private fun SheetTextAction(title: String, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = FlacifyTheme.typography.bodyLarge.copy(fontSize = 16.5.sp),
                color = FlacifyTheme.colors.primaryText,
                maxLines = 1
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = FlacifyTheme.colors.divider)
    }
}
