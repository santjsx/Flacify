package com.flacify.music.core.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.core.audio.equalizer.EqualizerController
import com.flacify.music.core.audio.timer.SleepTimerManager
import com.flacify.music.core.audio.timer.SleepTimerState
import com.flacify.music.core.data.repository.PlaybackRepository
import com.flacify.music.core.data.repository.PlaylistRepository
import com.flacify.music.core.data.repository.SongRepository
import com.flacify.music.core.data.scanner.ScanStatus
import com.flacify.music.core.designsystem.icon.FlacifyIcons
import com.flacify.music.core.designsystem.theme.FlacifyAuraBackdrop
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.ui.component.FlacifyToastHost
import com.flacify.music.core.ui.component.FlacifyToastState
import com.flacify.music.core.ui.component.LocalFlacifyToast
import com.flacify.music.core.ui.component.UnifiedFloatingDock
import com.flacify.music.core.update.OtaUpdateManager
import com.flacify.music.core.update.UpdateState
import com.flacify.music.feature.update.UpdatePanel
import com.flacify.music.feature.equalizer.EqualizerSheet
import com.flacify.music.feature.favorites.FavoritesSheet
import com.flacify.music.feature.home.HomeScreen
import com.flacify.music.feature.home.HomeViewModel
import com.flacify.music.feature.library.LibraryScreen
import com.flacify.music.feature.library.LibraryTab
import com.flacify.music.feature.library.LibraryViewModel
import com.flacify.music.feature.more.MoreScreen
import com.flacify.music.feature.more.MoreViewModel
import com.flacify.music.feature.nowplaying.NowPlayingScreen
import com.flacify.music.feature.nowplaying.NowPlayingViewModel
import com.flacify.music.feature.playlists.PlaylistsSheet
import com.flacify.music.feature.search.SearchScreen
import com.flacify.music.feature.search.SearchViewModel
import com.flacify.music.feature.timer.SleepTimerSheet

enum class NavigationDestination(val label: String, val icon: () -> ImageVector) {
    HOME("Home", { FlacifyIcons.Home }),
    LIBRARY("Library", { FlacifyIcons.Library }),
    SEARCH("Search", { FlacifyIcons.Search }),
    MORE("Settings", { FlacifyIcons.Settings })
}

@Composable
fun NavigationScaffold(
    playbackRepository: PlaybackRepository,
    songRepository: SongRepository,
    playlistRepository: PlaylistRepository,
    sleepTimerManager: SleepTimerManager,
    equalizerController: EqualizerController,
    otaUpdateManager: OtaUpdateManager,
    modifier: Modifier = Modifier
) {
    val destinationStack = remember { mutableStateListOf(NavigationDestination.HOME) }
    val currentDestination = destinationStack.lastOrNull() ?: NavigationDestination.HOME

    fun navigateTo(destination: NavigationDestination) {
        if (destination == NavigationDestination.HOME) {
            destinationStack.clear()
            destinationStack.add(NavigationDestination.HOME)
        } else if (currentDestination != destination) {
            destinationStack.remove(destination)
            destinationStack.add(destination)
        }
    }

    var isNowPlayingOpen by remember { mutableStateOf(false) }
    var isMoreSleepTimerOpen by remember { mutableStateOf(false) }
    var isMoreEqualizerOpen by remember { mutableStateOf(false) }
    var isFavoritesOpen by remember { mutableStateOf(false) }
    var isPlaylistsOpen by remember { mutableStateOf(false) }

    val hasAnyOverlayOpen = isNowPlayingOpen || isMoreSleepTimerOpen || isMoreEqualizerOpen || isFavoritesOpen || isPlaylistsOpen

    val context = LocalContext.current
    val toastState = remember { FlacifyToastState() }
    var lastBackPressTime by remember { mutableLongStateOf(0L) }

    // Hierarchical Back Handling
    BackHandler(enabled = isMoreSleepTimerOpen) { isMoreSleepTimerOpen = false }
    BackHandler(enabled = isMoreEqualizerOpen) { isMoreEqualizerOpen = false }
    BackHandler(enabled = isFavoritesOpen) { isFavoritesOpen = false }
    BackHandler(enabled = isPlaylistsOpen) { isPlaylistsOpen = false }

    BackHandler(enabled = !hasAnyOverlayOpen && destinationStack.size > 1) {
        if (destinationStack.size > 1) {
            destinationStack.removeAt(destinationStack.lastIndex)
        }
    }

    BackHandler(enabled = !hasAnyOverlayOpen && destinationStack.size <= 1) {
        val currentTime = SystemClock.elapsedRealtime()
        if (currentTime - lastBackPressTime < 2000L) {
            context.findActivity()?.finish()
        } else {
            lastBackPressTime = currentTime
            toastState.show("Press back again to exit")
        }
    }

    val currentSong by playbackRepository.currentSong.collectAsStateWithLifecycle()
    val isPlaying by playbackRepository.isPlaying.collectAsStateWithLifecycle()
    val currentPositionMs by playbackRepository.currentPositionMs.collectAsStateWithLifecycle()
    val durationMs by playbackRepository.durationMs.collectAsStateWithLifecycle()

    val homeViewModel: HomeViewModel = hiltViewModel()
    val libraryViewModel: LibraryViewModel = hiltViewModel()
    val searchViewModel: SearchViewModel = hiltViewModel()
    val nowPlayingViewModel: NowPlayingViewModel = hiltViewModel()
    val moreViewModel: MoreViewModel = hiltViewModel()

    val scanStatus by homeViewModel.scanStatus.collectAsStateWithLifecycle()
    val isScanning = scanStatus is ScanStatus.Scanning
    LaunchedEffect(scanStatus) {
        val message = when (val result = scanStatus) {
            is ScanStatus.Completed -> if (result.addedCount > 0) "Library updated · ${result.addedCount} new tracks" else "Library scan complete"
            is ScanStatus.Error -> result.message
            else -> null
        }
        if (message != null) toastState.show(message)
    }

    val updateState by otaUpdateManager.state.collectAsStateWithLifecycle()
    val betaChannel by otaUpdateManager.betaChannel.collectAsStateWithLifecycle(initialValue = false)
    val isCheckingUpdate = updateState is UpdateState.Checking
    val eqUiState by equalizerController.uiState.collectAsStateWithLifecycle()
    val sleepTimerState by sleepTimerManager.timerState.collectAsStateWithLifecycle()
    val eqStateLabel = if (eqUiState.isEnabled) eqUiState.currentPreset else "Off"
    val sleepTimerLabel = when (val st = sleepTimerState) {
        is SleepTimerState.Active -> if (st.stopAtEndOfTrack) {
            "Track end"
        } else {
            val mins = st.remainingSeconds / 60L
            val secs = st.remainingSeconds % 60L
            "%d:%02d".format(mins, secs)
        }
        else -> "Off"
    }
    LaunchedEffect(updateState) {
        when (val st = updateState) {
            is UpdateState.UpToDate -> {
                toastState.show("You're up to date (v${st.currentVersion})")
                otaUpdateManager.dismiss()
            }
            is UpdateState.Error -> if (st.isManualCheck && st.release == null) {
                toastState.show(st.message)
                otaUpdateManager.dismiss()
            }
            else -> Unit
        }
    }

    fun browseSongs() {
        isFavoritesOpen = false
        isPlaylistsOpen = false
        libraryViewModel.selectPlaylist(null)
        libraryViewModel.selectAlbum(null)
        libraryViewModel.selectArtist(null)
        libraryViewModel.selectTab(LibraryTab.SONGS)
        navigateTo(NavigationDestination.LIBRARY)
    }

    CompositionLocalProvider(LocalFlacifyToast provides toastState) {
    Box(modifier = modifier.fillMaxSize().background(FlacifyTheme.colors.background)) {
        FlacifyAuraBackdrop()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val motion = FlacifyTheme.motion
                val reducedMotion = com.flacify.music.core.designsystem.theme.LocalReducedMotion.current
                AnimatedContent(
                    targetState = currentDestination,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(motion.durationFast, easing = motion.easeOut)) togetherWith
                            fadeOut(animationSpec = tween(motion.durationMicroExit, easing = motion.easeOut))
                    },
                    contentAlignment = Alignment.TopCenter,
                    label = "ScreenTransition",
                    modifier = Modifier.fillMaxSize()
                ) { destination ->
                    when (destination) {
                        NavigationDestination.HOME -> HomeScreen(
                            viewModel = homeViewModel,
                            onNavigateToSearch = { navigateTo(NavigationDestination.SEARCH) },
                            onNavigateToSettings = { navigateTo(NavigationDestination.MORE) },
                            onNavigateToSongs = ::browseSongs,
                            onNavigateToAlbums = {
                                libraryViewModel.selectTab(LibraryTab.ALBUMS)
                                libraryViewModel.selectAlbum(null)
                                libraryViewModel.selectArtist(null)
                                libraryViewModel.selectPlaylist(null)
                                navigateTo(NavigationDestination.LIBRARY)
                            },
                            onNavigateToArtists = {
                                libraryViewModel.selectTab(LibraryTab.ARTISTS)
                                libraryViewModel.selectAlbum(null)
                                libraryViewModel.selectArtist(null)
                                libraryViewModel.selectPlaylist(null)
                                navigateTo(NavigationDestination.LIBRARY)
                            },
                            onGoToAlbum = { albumId ->
                                val album = libraryViewModel.albums.value.find { it.id == albumId }
                                if (album != null) {
                                    libraryViewModel.selectTab(LibraryTab.ALBUMS)
                                    libraryViewModel.selectArtist(null)
                                    libraryViewModel.selectPlaylist(null)
                                    libraryViewModel.selectAlbum(album)
                                    navigateTo(NavigationDestination.LIBRARY)
                                }
                            },
                            onGoToArtist = { artistId ->
                                val artist = libraryViewModel.artists.value.find { it.id == artistId }
                                if (artist != null) {
                                    libraryViewModel.selectTab(LibraryTab.ARTISTS)
                                    libraryViewModel.selectAlbum(null)
                                    libraryViewModel.selectPlaylist(null)
                                    libraryViewModel.selectArtist(artist)
                                    navigateTo(NavigationDestination.LIBRARY)
                                }
                            }
                        )
                        NavigationDestination.LIBRARY -> LibraryScreen(
                            viewModel = libraryViewModel,
                            onScanLibrary = homeViewModel::scanLibrary,
                            isScanning = isScanning,
                            onNavigateToSearch = { navigateTo(NavigationDestination.SEARCH) },
                            onFavoritesClick = { isFavoritesOpen = true },
                            onPlaylistsClick = { isPlaylistsOpen = true }
                        )
                        NavigationDestination.SEARCH -> SearchScreen(
                            viewModel = searchViewModel
                        )
                        NavigationDestination.MORE -> MoreScreen(
                            viewModel = moreViewModel,
                            isScanning = isScanning,
                            scanStatus = scanStatus,
                            onRescanClick = { homeViewModel.scanLibrary() },
                            onEqualizerClick = { isMoreEqualizerOpen = true },
                            onSleepTimerClick = { isMoreSleepTimerOpen = true },
                            eqStateLabel = eqStateLabel,
                            isEqActive = eqUiState.isEnabled,
                            sleepTimerLabel = sleepTimerLabel,
                            isSleepTimerActive = sleepTimerState is SleepTimerState.Active,
                            isCheckingUpdate = isCheckingUpdate,
                            betaChannel = betaChannel,
                            onCheckForUpdatesClick = { otaUpdateManager.checkForUpdates(manual = true) },
                            onToggleBetaChannel = { otaUpdateManager.setBetaChannel(!betaChannel) },
                            hasActiveTrack = (currentSong != null)
                        )
                    }
                }
            }
        }

        // Unified Floating Dock pinned to bottom (CLS = 0 invariant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            UnifiedFloatingDock(
                currentSong = currentSong,
                isPlaying = isPlaying,
                currentDestination = currentDestination,
                onDestinationSelected = ::navigateTo,
                onPlayPauseClick = {
                    if (isPlaying) playbackRepository.pause() else playbackRepository.resume()
                },
                onSkipNextClick = { playbackRepository.skipToNext() },
                onMiniPlayerClick = { isNowPlayingOpen = true },
                currentPositionMs = currentPositionMs,
                durationMs = durationMs
            )
        }

        // Editorial Full Screen Now Playing Overlay (asymmetric faster exit + Reduce Motion aware)
        val motion = FlacifyTheme.motion
        val reducedMotion = com.flacify.music.core.designsystem.theme.LocalReducedMotion.current
        AnimatedVisibility(
            visible = isNowPlayingOpen,
            enter = if (reducedMotion) {
                androidx.compose.animation.fadeIn(tween(motion.durationMicro, easing = motion.easeOut))
            } else {
                slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            },
            exit = if (reducedMotion) {
                androidx.compose.animation.fadeOut(tween(motion.durationMicroExit, easing = motion.easeOut))
            } else {
                slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(durationMillis = motion.durationOverlayExit, easing = motion.easeOut)
                )
            }
        ) {
            NowPlayingScreen(
                viewModel = nowPlayingViewModel,
                sleepTimerManager = sleepTimerManager,
                equalizerController = equalizerController,
                playlistRepository = playlistRepository,
                onDismiss = { isNowPlayingOpen = false },
                onGoToAlbum = { albumId ->
                    val album = libraryViewModel.albums.value.find { it.id == albumId }
                    if (album != null) {
                        libraryViewModel.selectTab(LibraryTab.ALBUMS)
                        libraryViewModel.selectAlbum(album)
                        navigateTo(NavigationDestination.LIBRARY)
                        isNowPlayingOpen = false
                    }
                },
                onGoToArtist = { artistId ->
                    val artist = libraryViewModel.artists.value.find { it.id == artistId }
                    if (artist != null) {
                        libraryViewModel.selectTab(LibraryTab.ARTISTS)
                        libraryViewModel.selectArtist(artist)
                        navigateTo(NavigationDestination.LIBRARY)
                        isNowPlayingOpen = false
                    }
                }
            )
        }

        if (isMoreSleepTimerOpen) {
            SleepTimerSheet(
                timerManager = sleepTimerManager,
                onDismiss = { isMoreSleepTimerOpen = false }
            )
        }

        if (isMoreEqualizerOpen) {
            EqualizerSheet(
                equalizerController = equalizerController,
                onDismiss = { isMoreEqualizerOpen = false }
            )
        }

        if (isFavoritesOpen) {
            FavoritesSheet(
                songRepository = songRepository,
                playbackRepository = playbackRepository,
                onBrowseSongs = ::browseSongs,
                onDismiss = { isFavoritesOpen = false }
            )
        }

        if (isPlaylistsOpen) {
            PlaylistsSheet(
                playlistRepository = playlistRepository,
                playbackRepository = playbackRepository,
                onBrowseSongs = ::browseSongs,
                onDismiss = { isPlaylistsOpen = false }
            )
        }

        // Global full-canvas OTA update overlay
        val showUpdatePanel = when (val st = updateState) {
            is UpdateState.UpdateAvailable,
            is UpdateState.Downloading,
            is UpdateState.Verifying,
            is UpdateState.PermissionRequired,
            is UpdateState.ReadyToInstall -> true
            is UpdateState.Error -> st.release != null
            else -> false
        }
        if (showUpdatePanel) {
            UpdatePanel(
                state = updateState,
                onStartDownload = otaUpdateManager::startDownload,
                onCancelDownload = otaUpdateManager::cancelDownload,
                onInstall = { otaUpdateManager.installUpdate(context) },
                onSnooze = otaUpdateManager::snooze,
                onSkip = otaUpdateManager::skipVersion,
                onRetryCheck = { otaUpdateManager.checkForUpdates(manual = true) },
                onDismiss = otaUpdateManager::dismiss
            )
        }

        // Editorial in-app toast anchored cleanly above the floating dock
        FlacifyToastHost(
            state = toastState,
            hasActiveTrack = (currentSong != null),
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
