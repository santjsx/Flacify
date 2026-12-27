package com.flacify.music.feature.library

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import coil.compose.AsyncImage
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.designsystem.theme.bounceClick
import com.flacify.music.core.model.Album
import com.flacify.music.core.model.AlbumSortOption
import com.flacify.music.core.model.Artist
import com.flacify.music.core.model.ArtistDetailSortOption
import com.flacify.music.core.model.Playlist
import com.flacify.music.core.model.Song
import com.flacify.music.core.model.SortOption
import com.flacify.music.core.ui.component.ArtistArtworkView
import com.flacify.music.core.ui.component.ConfirmRemovalDialog
import com.flacify.music.core.ui.component.FlacifyAuraPanel
import com.flacify.music.core.ui.component.FlacifyGlassDialog
import com.flacify.music.core.ui.component.FlacifyGlassDropdownMenu
import com.flacify.music.core.ui.component.FlacifyGlassMenuItem
import com.flacify.music.core.ui.component.LocalFlacifyToast
import com.flacify.music.core.ui.component.SongOptionsPanel
import com.flacify.music.core.ui.component.SongRow
import com.flacify.music.core.ui.component.rememberFloatingDockBottomClearance
import com.flacify.music.core.ui.state.FlacifyEmptyStateLayout
import com.flacify.music.core.ui.state.FlacifyErrorStateLayout
import com.flacify.music.core.ui.state.FlacifyStateLoader
import com.flacify.music.feature.playlists.AddToPlaylistSheet
import com.flacify.music.feature.playlists.NewPlaylistDialog
import kotlinx.coroutines.launch

private val CoreLibraryTabs = listOf(
    LibraryTab.SONGS,
    LibraryTab.ALBUMS,
    LibraryTab.ARTISTS
)

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onScanLibrary: () -> Unit,
    isScanning: Boolean,
    onNavigateToSearch: () -> Unit = {},
    onFavoritesClick: () -> Unit = {},
    onPlaylistsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val albumSortOption by viewModel.albumSortOption.collectAsStateWithLifecycle()
    val artistDetailSortOption by viewModel.artistDetailSortOption.collectAsStateWithLifecycle()
    val downloadArtistImagesEnabled by viewModel.downloadArtistImagesEnabled.collectAsStateWithLifecycle()
    val songCount by viewModel.songCount.collectAsStateWithLifecycle()
    val albumCount by viewModel.albumCount.collectAsStateWithLifecycle()
    val artistCount by viewModel.artistCount.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistCount by viewModel.playlistCount.collectAsStateWithLifecycle()
    val favoriteCount by viewModel.favoriteCount.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val selectedPlaylist by viewModel.selectedPlaylist.collectAsStateWithLifecycle()
    val selectedPlaylistSongs by viewModel.selectedPlaylistSongs.collectAsStateWithLifecycle()
    val selectedAlbum by viewModel.selectedAlbum.collectAsStateWithLifecycle()
    val selectedAlbumSongs by viewModel.selectedAlbumSongs.collectAsStateWithLifecycle()
    val selectedArtist by viewModel.selectedArtist.collectAsStateWithLifecycle()
    val selectedArtistSongs by viewModel.selectedArtistSongs.collectAsStateWithLifecycle()
    val currentSong by viewModel.currentPlayingSong.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val pagedSongs = viewModel.pagedSongs.collectAsLazyPagingItems()
    val bottomClearance = rememberFloatingDockBottomClearance(hasActiveTrack = currentSong != null)

    var isSortMenuExpanded by remember { mutableStateOf(false) }
    var isAlbumSortMenuExpanded by remember { mutableStateOf(false) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var selectedSongForOptions by remember { mutableStateOf<Song?>(null) }
    var showAddToPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var showDeletePlaylistConfirm by remember { mutableStateOf(false) }
    var songToRemove by remember(selectedPlaylist?.id) { mutableStateOf<Song?>(null) }

    BackHandler(enabled = selectedPlaylist != null || selectedAlbum != null || selectedArtist != null) {
        when {
            selectedPlaylist != null -> viewModel.selectPlaylist(null)
            selectedAlbum != null -> viewModel.selectAlbum(null)
            selectedArtist != null -> viewModel.selectArtist(null)
        }
    }

    val colors = FlacifyTheme.colors
    val activeCount = when (selectedTab) {
        LibraryTab.PLAYLISTS -> playlistCount
        LibraryTab.SONGS -> songCount
        LibraryTab.ALBUMS -> albumCount
        LibraryTab.ARTISTS -> artistCount
    }

    var displayedAlbum by remember { mutableStateOf<Album?>(null) }
    if (selectedAlbum != null) {
        displayedAlbum = selectedAlbum
    }

    var displayedArtist by remember { mutableStateOf<Artist?>(null) }
    if (selectedArtist != null) {
        displayedArtist = selectedArtist
    }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
        // Whisper top action bar (plain text links, zero icons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (selectedTab) {
                LibraryTab.SONGS -> {
                    Box {
                        Text(
                            text = "Sort",
                            style = FlacifyTheme.typography.bodyMedium,
                            color = colors.secondaryText,
                            modifier = Modifier
                                .clickable { isSortMenuExpanded = true }
                                .padding(end = 20.dp, top = 4.dp, bottom = 4.dp)
                        )
                        FlacifyGlassDropdownMenu(
                            expanded = isSortMenuExpanded,
                            onDismissRequest = { isSortMenuExpanded = false }
                        ) {
                            SortOption.entries.forEach { option ->
                                FlacifyGlassMenuItem(
                                    text = option.displayName,
                                    selected = option == sortOption,
                                    onClick = {
                                        viewModel.selectSortOption(option)
                                        isSortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                LibraryTab.ALBUMS -> {
                    Box {
                        Text(
                            text = "Sort",
                            style = FlacifyTheme.typography.bodyMedium,
                            color = colors.secondaryText,
                            modifier = Modifier
                                .clickable { isAlbumSortMenuExpanded = true }
                                .padding(end = 20.dp, top = 4.dp, bottom = 4.dp)
                        )
                        FlacifyGlassDropdownMenu(
                            expanded = isAlbumSortMenuExpanded,
                            onDismissRequest = { isAlbumSortMenuExpanded = false }
                        ) {
                            AlbumSortOption.entries.forEach { option ->
                                FlacifyGlassMenuItem(
                                    text = option.displayName,
                                    selected = option == albumSortOption,
                                    onClick = {
                                        viewModel.selectAlbumSortOption(option)
                                        isAlbumSortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
                LibraryTab.PLAYLISTS -> {
                    Text(
                        text = "New +",
                        style = FlacifyTheme.typography.bodyMedium,
                        color = colors.secondaryText,
                        modifier = Modifier
                            .clickable { showNewPlaylistDialog = true }
                            .padding(end = 20.dp, top = 4.dp, bottom = 4.dp)
                    )
                }
                else -> Unit
            }

            Text(
                text = "Search",
                style = FlacifyTheme.typography.bodyMedium,
                color = colors.secondaryText,
                modifier = Modifier
                    .clickable(onClick = onNavigateToSearch)
                    .padding(vertical = 4.dp)
            )
        }

        // Massive editorial section title + whisper count (Fabrica Projects. (27) rhythm)
        val auraTextBrush = com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(colors.isDark)
        val auraBarBrush = com.flacify.music.core.designsystem.theme.FlacifyAura.barBrush(colors.isDark)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = selectedTab.title,
                style = FlacifyTheme.typography.displayHero.copy(
                    fontSize = 50.sp,
                    lineHeight = 50.sp,
                    letterSpacing = (-2.2).sp,
                    brush = auraTextBrush
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = activeCount.toString(),
                style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 12.sp),
                color = colors.tertiaryText,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Plain-text tab switcher (zero pill boxes, zero borders)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoreLibraryTabs.forEach { tab ->
                val isSelected = tab == selectedTab
                Column(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { viewModel.selectTab(tab) },
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = tab.title,
                        style = if (isSelected) {
                            FlacifyTheme.typography.bodyMedium.copy(brush = auraTextBrush)
                        } else {
                            FlacifyTheme.typography.bodyMedium
                        },
                        fontWeight = FontWeight.Medium,
                        color = if (isSelected) androidx.compose.ui.graphics.Color.Unspecified else colors.tertiaryText,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(1.5.dp)
                            .background(
                                if (isSelected) auraBarBrush
                                else androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent)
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

        // Two-column hairline index strip for Favorites & Playlists (fixed 48dp height, CLS = 0)
        CollectionsIndexStrip(
            favoriteCount = favoriteCount,
            playlistCount = playlistCount,
            onFavoritesClick = onFavoritesClick,
            onPlaylistsClick = onPlaylistsClick
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp),
            thickness = 0.5.dp,
            color = colors.divider
        )

        when (selectedTab) {
            LibraryTab.PLAYLISTS -> {
                if (playlists.isEmpty()) {
                    FlacifyEmptyStateLayout(
                        title = "No playlists.",
                        explanation = "Create a local collection.",
                        icon = FlacifyIcons.Queue,
                        primaryActionLabel = "New playlist",
                        onPrimaryAction = { showNewPlaylistDialog = true }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = bottomClearance)
                    ) {
                        items(playlists, key = { it.id }) { playlist ->
                            TypographicIndexRow(
                                title = playlist.name,
                                trailing = playlist.trackCount.toString(),
                                onClick = { viewModel.selectPlaylist(playlist) }
                            )
                        }
                    }
                }
            }

            LibraryTab.SONGS -> {
                val refresh = pagedSongs.loadState.refresh
                if (pagedSongs.itemCount == 0) {
                    when {
                        isScanning || refresh is LoadState.Loading -> {
                            FlacifyStateLoader(text = if (isScanning) "Scanning…" else "Loading…")
                        }
                        refresh is LoadState.Error -> {
                            FlacifyErrorStateLayout(
                                title = "Couldn't load.",
                                explanation = "Try scanning again.",
                                retryLabel = "Retry",
                                onRetry = pagedSongs::retry
                            )
                        }
                        else -> {
                            FlacifyEmptyStateLayout(
                                title = "No songs.",
                                explanation = "Scan your device storage.",
                                icon = FlacifyIcons.MusicNote,
                                primaryActionLabel = "Scan library",
                                onPrimaryAction = onScanLibrary
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Quiet inline text transport actions (no heavy pill boxes)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Play all ↗",
                                style = FlacifyTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.primaryText,
                                modifier = Modifier.clickable {
                                    val items = (0 until minOf(pagedSongs.itemCount, 100)).mapNotNull { pagedSongs[it] }
                                    if (items.isNotEmpty()) viewModel.playQueue(items, 0)
                                }
                            )
                            Text(
                                text = "Shuffle ↗",
                                style = FlacifyTheme.typography.bodyMedium,
                                color = colors.secondaryText,
                                modifier = Modifier.clickable {
                                    val items = (0 until minOf(pagedSongs.itemCount, 100)).mapNotNull { pagedSongs[it] }.shuffled()
                                    if (items.isNotEmpty()) viewModel.playQueue(items, 0)
                                }
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            thickness = 0.5.dp,
                            color = colors.divider
                        )

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = bottomClearance)
                        ) {
                            items(
                                count = pagedSongs.itemCount,
                                key = pagedSongs.itemKey { it.id }
                            ) { index ->
                                val song = pagedSongs[index]
                                if (song != null) {
                                    SongRow(
                                        song = song,
                                        isPlaying = currentSong?.id == song.id && isPlaying,
                                        onClick = { viewModel.playSong(song, pagedSongs.itemSnapshotList.items) },
                                        onMoreClick = { selectedSongForOptions = song }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.ALBUMS -> {
                if (albums.isEmpty()) {
                    if (isScanning) {
                        FlacifyStateLoader(text = "Scanning…")
                    } else {
                        FlacifyEmptyStateLayout(
                            title = "No albums.",
                            explanation = "Scan your device storage.",
                            icon = FlacifyIcons.Album,
                            primaryActionLabel = "Scan library",
                            onPrimaryAction = onScanLibrary
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 24.dp,
                            end = 24.dp,
                            top = 20.dp,
                            bottom = bottomClearance
                        ),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(26.dp)
                    ) {
                        items(albums, key = { it.id }) { album ->
                            AlbumGalleryTile(
                                album = album,
                                onClick = { viewModel.selectAlbum(album) }
                            )
                        }
                    }
                }
            }

            LibraryTab.ARTISTS -> {
                if (artists.isEmpty()) {
                    if (isScanning) {
                        FlacifyStateLoader(text = "Scanning…")
                    } else {
                        FlacifyEmptyStateLayout(
                            title = "No artists.",
                            explanation = "Scan your device storage.",
                            icon = FlacifyIcons.Artist,
                            primaryActionLabel = "Scan library",
                            onPrimaryAction = onScanLibrary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = bottomClearance)
                    ) {
                        items(artists, key = { it.id }) { artist ->
                            ArtistIndexRow(
                                artist = artist,
                                downloadEnabled = downloadArtistImagesEnabled,
                                onRequestThumbnail = { viewModel.requestArtistThumbnail(artist) },
                                onClick = { viewModel.selectArtist(artist) }
                            )
                        }
                    }
                }
            }
        }
        }

        val detailMotion = FlacifyTheme.motion
        val detailReducedMotion = com.flacify.music.core.designsystem.theme.LocalReducedMotion.current

        // Full-Screen Minimal Editorial Album Detail View (preserves Albums scroll position)
        AnimatedVisibility(
            visible = selectedAlbum != null,
            enter = if (detailReducedMotion) {
                fadeIn(animationSpec = tween(detailMotion.durationMicro, easing = detailMotion.easeOut))
            } else {
                fadeIn(animationSpec = tween(180, easing = detailMotion.easeOut)) +
                    slideInHorizontally(
                        initialOffsetX = { it / 12 },
                        animationSpec = tween(detailMotion.durationPanel, easing = detailMotion.easeOut)
                    )
            },
            exit = if (detailReducedMotion) {
                fadeOut(animationSpec = tween(detailMotion.durationMicroExit, easing = detailMotion.easeOut))
            } else {
                fadeOut(animationSpec = tween(130, easing = detailMotion.easeOut)) +
                    slideOutHorizontally(
                        targetOffsetX = { it / 12 },
                        animationSpec = tween(detailMotion.durationPanelExit, easing = detailMotion.easeOut)
                    )
            }
        ) {
            displayedAlbum?.let { album ->
                AlbumDetailScreen(
                    album = album,
                    songs = selectedAlbumSongs,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    bottomClearance = bottomClearance,
                    onBack = { viewModel.selectAlbum(null) },
                    onPlayAll = {
                        if (selectedAlbumSongs.isNotEmpty()) viewModel.playQueue(selectedAlbumSongs, 0)
                    },
                    onShuffle = {
                        if (selectedAlbumSongs.isNotEmpty()) viewModel.playQueue(selectedAlbumSongs.shuffled(), 0)
                    },
                    onSongClick = { viewModel.playSong(it, selectedAlbumSongs) },
                    onSongMoreClick = { selectedSongForOptions = it }
                )
            }
        }

        // Full-Screen Minimal Editorial Artist Detail View (preserves Artists scroll position)
        AnimatedVisibility(
            visible = selectedArtist != null,
            enter = if (detailReducedMotion) {
                fadeIn(animationSpec = tween(detailMotion.durationMicro, easing = detailMotion.easeOut))
            } else {
                fadeIn(animationSpec = tween(180, easing = detailMotion.easeOut)) +
                    slideInHorizontally(
                        initialOffsetX = { it / 12 },
                        animationSpec = tween(detailMotion.durationPanel, easing = detailMotion.easeOut)
                    )
            },
            exit = if (detailReducedMotion) {
                fadeOut(animationSpec = tween(detailMotion.durationMicroExit, easing = detailMotion.easeOut))
            } else {
                fadeOut(animationSpec = tween(130, easing = detailMotion.easeOut)) +
                    slideOutHorizontally(
                        targetOffsetX = { it / 12 },
                        animationSpec = tween(detailMotion.durationPanelExit, easing = detailMotion.easeOut)
                    )
            }
        ) {
            displayedArtist?.let { artist ->
                val toast = LocalFlacifyToast.current
                val scope = rememberCoroutineScope()
                val photoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) {
                        scope.launch {
                            val ok = viewModel.setCustomArtistImage(artist.id, uri)
                            toast?.show(if (ok) "Artist image updated" else "Couldn't load image")
                        }
                    }
                }

                ArtistDetailScreen(
                    artist = artist,
                    songs = selectedArtistSongs,
                    sortOption = artistDetailSortOption,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    bottomClearance = bottomClearance,
                    onBack = { viewModel.selectArtist(null) },
                    onSortSelected = viewModel::selectArtistDetailSortOption,
                    onPlayAll = { viewModel.playAllForArtist(artist.id, shuffle = false) },
                    onShuffle = { viewModel.playAllForArtist(artist.id, shuffle = true) },
                    onSongClick = { viewModel.playSong(it, selectedArtistSongs) },
                    onSongMoreClick = { selectedSongForOptions = it },
                    onRefreshImage = {
                        viewModel.refreshArtistArtwork(artist.id)
                        toast?.show(
                            if (downloadArtistImagesEnabled) "Refreshing artist image…"
                            else "Enable online artist images in Settings"
                        )
                    },
                    onChangeImage = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onResetImage = {
                        scope.launch {
                            viewModel.resetArtistImage(artist.id)
                            toast?.show("Artist image reset")
                        }
                    }
                )
            }
        }
    }

    // Full-canvas Playlist Detail overlay
    selectedPlaylist?.let { playlist ->
        FlacifyAuraPanel(
            indexLabel = "COLLECTION",
            onDismiss = { viewModel.selectPlaylist(null) },
            trailingActionLabel = "Delete",
            onTrailingAction = { showDeletePlaylistConfirm = true }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
            ) {
                DetailTracklistSheet(
                    title = playlist.name,
                    subtitle = "${selectedPlaylistSongs.size} tracks",
                    artworkUri = null,
                    songs = selectedPlaylistSongs,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    emptyText = "Empty playlist.",
                    onPlayAll = { viewModel.playQueue(selectedPlaylistSongs, 0) },
                    onShuffle = { viewModel.playQueue(selectedPlaylistSongs.shuffled(), 0) },
                    onSongClick = { viewModel.playSong(it, selectedPlaylistSongs) },
                    onSongMoreClick = { selectedSongForOptions = it },
                    onBrowseSongs = {
                        viewModel.selectPlaylist(null)
                        viewModel.selectTab(LibraryTab.SONGS)
                    },
                    onDeletePlaylist = null
                )
            }
        }
    }

    if (showDeletePlaylistConfirm && selectedPlaylist != null) {
        val targetPlaylist = selectedPlaylist!!
        ConfirmRemovalDialog(
            title = "Delete playlist?",
            message = "“${targetPlaylist.name}” will be removed.",
            action = "Delete",
            onDismiss = { showDeletePlaylistConfirm = false },
            onConfirm = {
                viewModel.deletePlaylist(targetPlaylist.id)
                showDeletePlaylistConfirm = false
            }
        )
    }

    // Full-canvas Swiss Song Options overlay
    selectedSongForOptions?.let { song ->
        val activePlaylist = selectedPlaylist
        SongOptionsPanel(
            song = song,
            onDismiss = { selectedSongForOptions = null },
            onPlayNow = {
                val contextQueue = when {
                    activePlaylist != null -> selectedPlaylistSongs
                    selectedAlbum != null -> selectedAlbumSongs
                    selectedArtist != null -> selectedArtistSongs
                    else -> pagedSongs.itemSnapshotList.items
                }
                viewModel.playSong(song, contextQueue)
            },
            onPlayNext = { viewModel.playNext(song) },
            onAddToQueue = { viewModel.addToQueue(song) },
            onToggleFavorite = { viewModel.toggleFavorite(song) },
            onAddToPlaylist = { showAddToPlaylistSong = song },
            onGoToAlbum = if (selectedAlbum?.id != song.albumId && song.albumId > 0L) {
                {
                    albums.find { it.id == song.albumId }?.let { album ->
                        viewModel.selectPlaylist(null)
                        viewModel.selectArtist(null)
                        viewModel.selectTab(LibraryTab.ALBUMS)
                        viewModel.selectAlbum(album)
                    }
                }
            } else null,
            onGoToArtist = if (selectedArtist == null) {
                {
                    viewModel.openArtistForSong(song.id)
                }
            } else null,
            onRemoveFromPlaylist = if (activePlaylist != null) {
                { songToRemove = song }
            } else null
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
                    viewModel.removeSongFromPlaylist(playlist.id, song.id)
                    songToRemove = null
                }
            )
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

    if (showNewPlaylistDialog) {
        NewPlaylistDialog(
            onDismiss = { showNewPlaylistDialog = false },
            onCreate = { viewModel.createPlaylist(it) },
            onCreated = { showNewPlaylistDialog = false }
        )
    }
}

@Composable
private fun AlbumGalleryTile(
    album: Album,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(FlacifyTheme.shapes.micro)
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (album.id > 0L) {
                AsyncImage(
                    model = "content://media/external/audio/albumart/${album.id}",
                    contentDescription = "${album.title} artwork",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(
                    imageVector = FlacifyIcons.Album,
                    contentDescription = null,
                    tint = colors.tertiaryText,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = album.title,
            style = FlacifyTheme.typography.albumTitle.copy(
                brush = com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(colors.isDark)
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.artistName,
            style = FlacifyTheme.typography.caption,
            color = colors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ArtistIndexRow(
    artist: Artist,
    downloadEnabled: Boolean,
    onRequestThumbnail: () -> Unit,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors

    // Only triggers a throttled, deduplicated background fetch when user opted in
    LaunchedEffect(artist.id, downloadEnabled) {
        if (downloadEnabled && !artist.isUnknown && artist.userImageUri.isNullOrBlank()) {
            onRequestThumbnail()
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtistArtworkView(
                artist = artist,
                size = 52.dp,
                cornerRadius = 4.dp,
                targetDecodePx = 192
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = artist.name,
                style = FlacifyTheme.typography.songTitle.copy(
                    fontSize = 16.5.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Medium,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp)
            )
            Text(
                text = if (artist.trackCount == 1) "1" else artist.trackCount.toString(),
                style = FlacifyTheme.typography.trackDuration.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                color = colors.tertiaryText,
                maxLines = 1
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp),
            thickness = 0.5.dp,
            color = colors.divider
        )
    }
}

@Composable
private fun TypographicIndexRow(
    title: String,
    trailing: String,
    onClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = FlacifyTheme.typography.songTitle.copy(fontSize = 17.sp),
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 16.dp)
            )
            Text(
                text = trailing,
                style = FlacifyTheme.typography.trackDuration,
                color = colors.tertiaryText
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp),
            thickness = 0.5.dp,
            color = colors.divider
        )
    }
}

@Composable
private fun DetailTracklistSheet(
    title: String,
    subtitle: String,
    artworkUri: String?,
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    numbered: Boolean = false,
    emptyText: String = "No tracks.",
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onBrowseSongs: (() -> Unit)? = null,
    onDeletePlaylist: (() -> Unit)? = null
) {
    val colors = FlacifyTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (artworkUri != null) {
                    AsyncImage(
                        model = artworkUri,
                        contentDescription = "$title artwork",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(FlacifyTheme.shapes.micro)
                            .background(colors.surfaceVariant),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = FlacifyTheme.typography.heading1.copy(fontSize = 26.sp, lineHeight = 30.sp),
                        color = colors.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = FlacifyTheme.typography.caption,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (songs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    Text(
                        text = "Play all ↗",
                        style = FlacifyTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.primaryText,
                        modifier = Modifier.clickable(onClick = onPlayAll)
                    )
                    Text(
                        text = "Shuffle ↗",
                        style = FlacifyTheme.typography.bodyMedium,
                        color = colors.secondaryText,
                        modifier = Modifier.clickable(onClick = onShuffle)
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = colors.divider)
            }
        }

        if (songs.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = emptyText,
                        style = FlacifyTheme.typography.bodyMedium,
                        color = colors.secondaryText,
                        textAlign = TextAlign.Center
                    )
                    if (onBrowseSongs != null) {
                        TextButton(onClick = onBrowseSongs) {
                            Text("Browse songs", color = colors.primaryText)
                        }
                    }
                }
            }
        } else {
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                SongRow(
                    song = song,
                    isPlaying = currentSong?.id == song.id && isPlaying,
                    trackIndex = if (numbered) index + 1 else null,
                    onClick = { onSongClick(song) },
                    onMoreClick = { onSongMoreClick(song) },
                    modifier = Modifier.padding(horizontal = 0.dp)
                )
            }
        }

        if (onDeletePlaylist != null) {
            item {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Delete playlist",
                    style = FlacifyTheme.typography.bodyMedium,
                    color = colors.error,
                    modifier = Modifier
                        .clickable(onClick = onDeletePlaylist)
                        .padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun LibrarySheetAction(
    title: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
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
                color = if (isDestructive) FlacifyTheme.colors.error else FlacifyTheme.colors.primaryText,
                maxLines = 1
            )
        }
        HorizontalDivider(thickness = 0.5.dp, color = FlacifyTheme.colors.divider)
    }
}

/**
 * Full-screen Swiss editorial Album Detail view:
 * generous negative space, sharp left-aligned square cover sleeve paired with
 * whisper tabular track count, full unwrapped title, single inverted Play action,
 * and a clean numbered tracklist with zero repeated artwork.
 */
@Composable
private fun AlbumDetailScreen(
    album: Album,
    songs: List<Song>,
    currentSong: Song?,
    isPlaying: Boolean,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMoreClick: (Song) -> Unit
) {
    val colors = FlacifyTheme.colors
    val artworkUri = "content://media/external/audio/albumart/${album.id}".takeIf { album.id > 0L }
    val trackTotal = songs.size.takeIf { it > 0 } ?: album.trackCount

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* Touch shield so taps never leak to Albums grid */ }
    ) {
        com.flacify.music.core.designsystem.theme.FlacifyAuraBackdrop(intensity = 0.8f)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomClearance)
        ) {
            item {
                // Minimal top bar: back arrow (optically aligned to 24dp rail) + optional year
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 11.dp, end = 24.dp, top = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = FlacifyIcons.ChevronLeft,
                            contentDescription = "Back",
                            tint = colors.primaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    if (album.year > 0) {
                        Text(
                            text = album.year.toString(),
                            style = FlacifyTheme.typography.playbackTimestamp.copy(fontSize = 11.5.sp),
                            color = colors.tertiaryText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Editorial sleeve row: left-aligned sharp artwork + whisper track count in open margin
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.68f)
                            .aspectRatio(1f)
                            .clip(FlacifyTheme.shapes.micro)
                            .background(colors.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (artworkUri != null) {
                            AsyncImage(
                                model = artworkUri,
                                contentDescription = "${album.title} artwork",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = FlacifyIcons.Album,
                                contentDescription = null,
                                tint = colors.tertiaryText,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.32f)
                            .fillMaxHeight()
                            .padding(start = 16.dp),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = trackTotal.toString().padStart(2, '0'),
                            style = FlacifyTheme.typography.playbackTimestamp.copy(
                                fontSize = 26.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = (-1.0).sp
                            ),
                            color = colors.primaryText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (trackTotal == 1) "track" else "tracks",
                            style = FlacifyTheme.typography.caption,
                            color = colors.tertiaryText
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Full unwrapped album title & quiet artist
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                ) {
                    Text(
                        text = album.title,
                        style = FlacifyTheme.typography.heading1.copy(
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.9).sp,
                            brush = com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(colors.isDark)
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = album.artistName.ifBlank { "Unknown" },
                        style = FlacifyTheme.typography.playerArtistName.copy(fontSize = 14.5.sp),
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (songs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(22.dp))

                    // Single inverted monochrome Play button + quiet Shuffle text link
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .bounceClick(scaleDown = 0.96f, onClick = onPlayAll)
                                .clip(FlacifyTheme.shapes.micro)
                                .background(colors.accent)
                                .padding(horizontal = 22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = FlacifyIcons.Play,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier
                                        .size(13.dp)
                                        .offset(x = 1.dp)
                                )
                                Text(
                                    text = "Play",
                                    style = FlacifyTheme.typography.button,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onAccent,
                                    maxLines = 1
                                )
                            }
                        }

                        Text(
                            text = "Shuffle ↗",
                            style = FlacifyTheme.typography.bodyMedium,
                            color = colors.secondaryText,
                            maxLines = 1,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(onClick = onShuffle)
                                .padding(vertical = 14.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        thickness = 0.5.dp,
                        color = colors.divider
                    )
                } else {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            if (songs.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No tracks.",
                            style = FlacifyTheme.typography.bodyMedium,
                            color = colors.tertiaryText
                        )
                    }
                }
            } else {
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSong?.id == song.id && isPlaying,
                        trackIndex = index + 1,
                        onClick = { onSongClick(song) },
                        onMoreClick = { onSongMoreClick(song) }
                    )
                }
            }
        }
    }
}

/**
 * Compact Swiss editorial Artist Detail view:
 * - Compact back bar + overflow menu (Refresh/Change/Reset image, Credits, Sort)
 * - 132dp square artist photograph alongside canonical name, song count, album count & duration
 * - Single inverted monochrome Play All button + quiet Shuffle text action
 * - Complete local song list (including collaborations) showing original raw artist credits
 */
@Composable
private fun ArtistDetailScreen(
    artist: Artist,
    songs: List<Song>,
    sortOption: ArtistDetailSortOption,
    currentSong: Song?,
    isPlaying: Boolean,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onSortSelected: (ArtistDetailSortOption) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onSongClick: (Song) -> Unit,
    onSongMoreClick: (Song) -> Unit,
    onRefreshImage: () -> Unit,
    onChangeImage: () -> Unit,
    onResetImage: () -> Unit
) {
    val colors = FlacifyTheme.colors
    val songTotal = songs.size.takeIf { it > 0 } ?: artist.trackCount
    val albumTotal = remember(songs, artist.albumCount) {
        if (songs.isNotEmpty()) songs.map { it.albumId }.filter { it > 0L }.distinct().size
        else artist.albumCount
    }
    val totalDurationFormatted = remember(songs, artist.totalDurationMs) {
        val totalMs = if (songs.isNotEmpty()) songs.sumOf { it.durationMs } else artist.totalDurationMs
        if (totalMs <= 0L) ""
        else {
            val mins = totalMs / 60_000L
            val hrs = mins / 60L
            val rem = mins % 60L
            when {
                hrs > 0 && rem > 0 -> "${hrs}h ${rem}m"
                hrs > 0 -> "${hrs}h"
                mins > 0 -> "$mins min"
                else -> "${(totalMs / 1000L).coerceAtLeast(1)}s"
            }
        }
    }

    val metaLine = remember(songTotal, albumTotal, totalDurationFormatted) {
        val parts = mutableListOf<String>()
        parts.add(if (songTotal == 1) "1 song" else "$songTotal songs")
        if (albumTotal > 0) parts.add(if (albumTotal == 1) "1 album" else "$albumTotal albums")
        if (totalDurationFormatted.isNotEmpty()) parts.add(totalDurationFormatted)
        parts.joinToString(" · ")
    }

    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showCreditsDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* Touch shield so taps never leak to Artists list */ }
    ) {
        com.flacify.music.core.designsystem.theme.FlacifyAuraBackdrop(intensity = 0.8f)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomClearance)
        ) {
            item {
                // Compact top bar: back navigation + sort + overflow menu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 11.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = FlacifyIcons.ChevronLeft,
                            contentDescription = "Back",
                            tint = colors.primaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box {
                            Text(
                                text = "Sort",
                                style = FlacifyTheme.typography.bodyMedium,
                                color = colors.secondaryText,
                                modifier = Modifier
                                    .clickable { showSortMenu = true }
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            )
                            FlacifyGlassDropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                ArtistDetailSortOption.entries.forEach { option ->
                                    FlacifyGlassMenuItem(
                                        text = option.displayName,
                                        selected = option == sortOption,
                                        onClick = {
                                            onSortSelected(option)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        if (!artist.isUnknown) {
                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = FlacifyIcons.More,
                                        contentDescription = "Artist options",
                                        tint = colors.secondaryText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                FlacifyGlassDropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    FlacifyGlassMenuItem(
                                        text = "Change artist image",
                                        selected = false,
                                        onClick = {
                                            showOverflowMenu = false
                                            onChangeImage()
                                        }
                                    )
                                    FlacifyGlassMenuItem(
                                        text = "Refresh artist image",
                                        selected = false,
                                        onClick = {
                                            showOverflowMenu = false
                                            onRefreshImage()
                                        }
                                    )
                                    if (!artist.userImageUri.isNullOrBlank() || !artist.cachedImagePath.isNullOrBlank()) {
                                        FlacifyGlassMenuItem(
                                            text = "Reset artist image",
                                            selected = false,
                                            onClick = {
                                                showOverflowMenu = false
                                                onResetImage()
                                            }
                                        )
                                    }
                                    if (!artist.cachedImagePath.isNullOrBlank() && !artist.artworkLicense.isNullOrBlank()) {
                                        FlacifyGlassMenuItem(
                                            text = "Image credits",
                                            selected = false,
                                            onClick = {
                                                showOverflowMenu = false
                                                showCreditsDialog = true
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Compact editorial header: 132dp square photograph + canonical name & metadata
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    ArtistArtworkView(
                        artist = artist,
                        size = 132.dp,
                        cornerRadius = 4.dp,
                        targetDecodePx = 512
                    )
                    Spacer(modifier = Modifier.width(18.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = artist.name,
                            style = FlacifyTheme.typography.heading1.copy(
                                fontSize = 26.sp,
                                lineHeight = 30.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.9).sp,
                                brush = com.flacify.music.core.designsystem.theme.FlacifyAura.textBrush(colors.isDark)
                            ),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = metaLine,
                            style = FlacifyTheme.typography.playbackTimestamp.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            ),
                            color = colors.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (songTotal > 0) {
                    Spacer(modifier = Modifier.height(22.dp))

                    // Single inverted monochrome Play All button + quiet Shuffle text link
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .bounceClick(scaleDown = 0.96f, onClick = onPlayAll)
                                .clip(FlacifyTheme.shapes.micro)
                                .background(colors.accent)
                                .padding(horizontal = 22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = FlacifyIcons.Play,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier
                                        .size(13.dp)
                                        .offset(x = 1.dp)
                                )
                                Text(
                                    text = "Play All",
                                    style = FlacifyTheme.typography.button,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onAccent,
                                    maxLines = 1
                                )
                            }
                        }

                        Text(
                            text = "Shuffle ↗",
                            style = FlacifyTheme.typography.bodyMedium,
                            color = colors.secondaryText,
                            maxLines = 1,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable(onClick = onShuffle)
                                .padding(vertical = 14.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        thickness = 0.5.dp,
                        color = colors.divider
                    )
                } else {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            if (songs.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No tracks.",
                            style = FlacifyTheme.typography.bodyMedium,
                            color = colors.tertiaryText
                        )
                    }
                }
            } else {
                items(songs, key = { it.id }) { song ->
                    SongRow(
                        song = song,
                        isPlaying = currentSong?.id == song.id && isPlaying,
                        onClick = { onSongClick(song) },
                        onMoreClick = { onSongMoreClick(song) }
                    )
                }
            }
        }
    }

    if (showCreditsDialog) {
        FlacifyGlassDialog(
            onDismissRequest = { showCreditsDialog = false },
            title = {
                Text(
                    text = "Image credits",
                    style = FlacifyTheme.typography.heading2,
                    color = colors.primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = artist.name,
                        style = FlacifyTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.primaryText
                    )
                    Text(
                        text = "Source: ${artist.artworkSource ?: "Local fallback"}",
                        style = FlacifyTheme.typography.caption,
                        color = colors.secondaryText
                    )
                    artist.artworkAuthor?.let { author ->
                        Text(
                            text = "Author: $author",
                            style = FlacifyTheme.typography.caption,
                            color = colors.secondaryText
                        )
                    }
                    artist.artworkLicense?.let { license ->
                        Text(
                            text = "License: $license",
                            style = FlacifyTheme.typography.caption,
                            color = colors.secondaryText
                        )
                    }
                    artist.artworkLicenseUrl?.let { url ->
                        Text(
                            text = url,
                            style = FlacifyTheme.typography.caption,
                            color = colors.tertiaryText
                        )
                    }
                    artist.artworkPageUrl?.let { url ->
                        Text(
                            text = "Page: $url",
                            style = FlacifyTheme.typography.caption,
                            color = colors.tertiaryText
                        )
                    }
                }
            },
            confirmButton = {
                Box(
                    modifier = Modifier
                        .clip(FlacifyTheme.shapes.micro)
                        .background(colors.accent)
                        .clickable { showCreditsDialog = false }
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Done", color = colors.onAccent, style = FlacifyTheme.typography.primaryButton, maxLines = 1)
                }
            }
        )
    }
}

/**
 * Swiss two-column hairline index strip pinned beneath Library tabs.
 * Fixed 48dp height (CLS = 0) with live counts and direct entry to
 * full-canvas Favorites and Playlists screens.
 */
@Composable
private fun CollectionsIndexStrip(
    favoriteCount: Int,
    playlistCount: Int,
    onFavoritesClick: () -> Unit,
    onPlaylistsClick: () -> Unit
) {
    val colors = FlacifyTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CollectionsIndexCell(
            label = "Favorites",
            count = favoriteCount,
            onClick = onFavoritesClick,
            contentPadding = PaddingValues(end = 16.dp),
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
        CollectionsIndexCell(
            label = "Playlists",
            count = playlistCount,
            onClick = onPlaylistsClick,
            contentPadding = PaddingValues(start = 16.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun CollectionsIndexCell(
    label: String,
    count: Int,
    onClick: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val colors = FlacifyTheme.colors
    Row(
        modifier = modifier
            .clickable(role = Role.Button, onClick = onClick)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = FlacifyTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$count ↗",
            style = FlacifyTheme.typography.playbackTimestamp.copy(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            ),
            color = colors.tertiaryText,
            maxLines = 1
        )
    }
}



