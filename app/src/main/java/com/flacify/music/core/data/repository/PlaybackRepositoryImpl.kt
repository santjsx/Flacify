package com.flacify.music.core.data.repository

import androidx.media3.common.PlaybackException
import android.content.ComponentName
import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.flacify.music.core.audio.service.FlacifyPlaybackService
import com.flacify.music.core.audio.shuffle.FeistelShuffleEngine
import com.flacify.music.core.model.PlaybackState
import com.flacify.music.core.model.RepeatMode
import com.flacify.music.core.model.ShuffleMode
import com.flacify.music.core.model.Song
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@UnstableApi
@Singleton
class PlaybackRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : PlaybackRepository {

    private val scope = CoroutineScope(Dispatchers.Main.immediate + Job())
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val _currentSong = MutableStateFlow<Song?>(null)
    override val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    override val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    override val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    override val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    override val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _shuffleMode = MutableStateFlow(ShuffleMode.OFF)
    override val shuffleMode: StateFlow<ShuffleMode> = _shuffleMode.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    override val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    /** Zero-memory O(1) bijective Feistel shuffle engine — single source of truth for shuffle order. */
    private val shuffleEngine = FeistelShuffleEngine()

    @Volatile
    private var internalShuffleJump: Boolean = false

    private var positionTrackerJob: Job? = null

    init {
        initializeController()
    }

    private fun initializeController() {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, FlacifyPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future

        future.addListener({
            try {
                val controller = future.get()
                mediaController = controller
                setupPlayerListener(controller)
                syncInitialState(controller)
            } catch (e: Exception) {
                _playbackState.value = PlaybackState.Error("Failed to connect to audio service", e)
            }
        }, MoreExecutors.directExecutor())
    }

    private fun setupPlayerListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem == null) {
                    if (_queue.value.isEmpty()) {
                        _currentSong.value = null
                    }
                    return
                }
                if (internalShuffleJump) {
                    internalShuffleJump = false
                } else if (
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                    _shuffleMode.value == ShuffleMode.ON &&
                    _repeatMode.value != RepeatMode.ONE &&
                    _queue.value.size > 1
                ) {
                    val tracks = _queue.value
                    if (_repeatMode.value == RepeatMode.OFF && shuffleEngine.cursor >= tracks.lastIndex.toLong()) {
                        controller.pause()
                        return
                    }
                    val nextIndex = shuffleEngine.next().toInt()
                    val nextSong = tracks.getOrNull(nextIndex)
                    if (nextSong != null) {
                        internalShuffleJump = true
                        pendingSeekPositionMs = null
                        _currentSong.value = nextSong
                        _durationMs.value = nextSong.durationMs
                        _currentPositionMs.value = 0L
                        controller.seekToDefaultPosition(nextIndex)
                        return
                    }
                }
                val songId = mediaItem.mediaId.toLongOrNull()
                val activeSong = _queue.value.find { it.id == songId }
                if (activeSong != null) {
                    _currentSong.value = activeSong
                    val resolvedDuration = if (controller.duration > 0L) {
                        controller.duration
                    } else {
                        activeSong.durationMs
                    }
                    _durationMs.value = resolvedDuration.coerceAtLeast(0L)
                }
                _currentPositionMs.value = controller.currentPosition.coerceAtLeast(0L)
            }

            override fun onPlayerError(error: PlaybackException) {
                _playbackState.value = PlaybackState.Error(error.errorCodeName, error)
                _isPlaying.value = false
                stopPositionTracking()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                _isPlaying.value = resolveIntendedPlaying(controller)
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (controller.playerError != null && state == Player.STATE_IDLE) return
                _playbackState.value = when (state) {
                    Player.STATE_IDLE -> PlaybackState.Idle
                    Player.STATE_BUFFERING -> PlaybackState.Buffering
                    Player.STATE_READY -> if (controller.isPlaying) PlaybackState.Playing else PlaybackState.Paused
                    Player.STATE_ENDED -> PlaybackState.Ended
                    else -> PlaybackState.Idle
                }
                _isPlaying.value = resolveIntendedPlaying(controller)
                val resolvedDuration = if (controller.duration > 0L) {
                    controller.duration
                } else {
                    _currentSong.value?.durationMs ?: 0L
                }
                _durationMs.value = resolvedDuration.coerceAtLeast(0L)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // Keep UI Play/Pause intent stable across brief STATE_BUFFERING dips during
                // Next/Prev skips while tying position polling strictly to active audio output.
                _isPlaying.value = resolveIntendedPlaying(controller)
                if (isPlaying) {
                    _playbackState.value = PlaybackState.Playing
                    startPositionTracking()
                } else {
                    if (controller.playbackState == Player.STATE_READY) {
                        _playbackState.value = PlaybackState.Paused
                    }
                    stopPositionTracking()
                }
            }

            override fun onRepeatModeChanged(repeatModeInt: Int) {
                _repeatMode.value = when (repeatModeInt) {
                    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                    else -> RepeatMode.OFF
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                // Shuffle state is owned by FeistelShuffleEngine; keep ExoPlayer shuffle disabled
                // so MediaController never applies a competing random order.
                if (shuffleModeEnabled) {
                    controller.shuffleModeEnabled = false
                }
            }
        })
    }

    private fun resolveIntendedPlaying(controller: MediaController): Boolean =
        controller.playWhenReady &&
            controller.playerError == null &&
            controller.playbackState != Player.STATE_IDLE &&
            controller.playbackState != Player.STATE_ENDED

    private fun syncInitialState(controller: MediaController) {
        _isPlaying.value = resolveIntendedPlaying(controller)
        _durationMs.value = controller.duration.coerceAtLeast(0L)
        _currentPositionMs.value = controller.currentPosition.coerceAtLeast(0L)
        _repeatMode.value = when (controller.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }
        // Keep ExoPlayer shuffle off so FeistelShuffleEngine owns shuffle ordering cleanly
        if (controller.shuffleModeEnabled) controller.shuffleModeEnabled = false
    }

    private fun startPositionTracking() {
        stopPositionTracking()
        positionTrackerJob = scope.launch {
            while (isActive) {
                mediaController?.let { controller ->
                    if (controller.isPlaying) {
                        val pos = controller.currentPosition.coerceAtLeast(0L)
                        val target = pendingSeekPositionMs
                        val stillSettling = target != null &&
                            System.nanoTime() < pendingSeekUntilNanos &&
                            kotlin.math.abs(pos - target) > 750L
                        if (!stillSettling) {
                            if (target != null) pendingSeekPositionMs = null
                            _currentPositionMs.value = pos
                        }
                    }
                }
                delay(250) // 4 updates/sec for smooth non-janky scrubber updates
            }
        }
    }

    @Volatile
    private var pendingSeekPositionMs: Long? = null

    @Volatile
    private var pendingSeekUntilNanos: Long = 0L

    private fun stopPositionTracking() {
        positionTrackerJob?.cancel()
        positionTrackerJob = null
    }

    override fun playSong(song: Song, newQueue: List<Song>) {
        val tracks = if (newQueue.isNotEmpty()) newQueue else listOf(song)
        val startIndex = tracks.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        _currentSong.value = song
        _durationMs.value = song.durationMs
        _currentPositionMs.value = 0L
        playQueue(tracks, startIndex)
    }

    override fun playQueue(songs: List<Song>, startIndex: Int) {
        _queue.value = songs
        shuffleEngine.updateCount(
            newCount = songs.size.toLong(),
            currentSongIndex = startIndex.toLong().takeIf { it in songs.indices }
        )
        val targetSong = songs.getOrNull(startIndex)
        if (targetSong != null) {
            pendingSeekPositionMs = null
            _currentSong.value = targetSong
            _durationMs.value = targetSong.durationMs
            _currentPositionMs.value = 0L
        }
        val controller = mediaController ?: return

        val mediaItems = songs.map { it.toMediaItem() }
        controller.shuffleModeEnabled = false
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()
    }

    override fun pause() {
        mediaController?.pause()
    }

    override fun resume() {
        mediaController?.play()
    }

    override fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        pendingSeekPositionMs = clamped
        pendingSeekUntilNanos = System.nanoTime() + 600_000_000L
        _currentPositionMs.value = clamped
        mediaController?.seekTo(clamped)
    }

    override fun skipToNext() {
        mediaController?.let { controller ->
            val tracks = _queue.value
            if (_shuffleMode.value == ShuffleMode.ON && tracks.size > 1) {
                if (_repeatMode.value == RepeatMode.OFF && shuffleEngine.cursor >= tracks.lastIndex.toLong()) {
                    return
                }
                val nextIndex = shuffleEngine.next().toInt()
                val nextSong = tracks.getOrNull(nextIndex) ?: return
                pendingSeekPositionMs = null
                _currentSong.value = nextSong
                _durationMs.value = nextSong.durationMs
                _currentPositionMs.value = 0L
                internalShuffleJump = true
                controller.seekToDefaultPosition(nextIndex)
                return
            }
            if (controller.hasNextMediaItem()) {
                val nextIndex = controller.nextMediaItemIndex
                val nextSong = tracks.getOrNull(nextIndex)
                if (nextSong != null) {
                    pendingSeekPositionMs = null
                    _currentSong.value = nextSong
                    _durationMs.value = nextSong.durationMs
                    _currentPositionMs.value = 0L
                }
                controller.seekToNextMediaItem()
            }
        }
    }

    override fun skipToPrevious() {
        mediaController?.let { controller ->
            val tracks = _queue.value
            if (controller.currentPosition > 3000L || tracks.isEmpty()) {
                _currentPositionMs.value = 0L
                controller.seekTo(0L)
                return
            }
            if (_shuffleMode.value == ShuffleMode.ON && tracks.size > 1) {
                val prevIndex = shuffleEngine.previous().toInt()
                val prevSong = tracks.getOrNull(prevIndex) ?: return
                pendingSeekPositionMs = null
                _currentSong.value = prevSong
                _durationMs.value = prevSong.durationMs
                _currentPositionMs.value = 0L
                internalShuffleJump = true
                controller.seekToDefaultPosition(prevIndex)
                return
            }
            if (!controller.hasPreviousMediaItem()) {
                _currentPositionMs.value = 0L
                controller.seekTo(0L)
            } else {
                val prevIndex = controller.previousMediaItemIndex
                val prevSong = tracks.getOrNull(prevIndex)
                if (prevSong != null) {
                    pendingSeekPositionMs = null
                    _currentSong.value = prevSong
                    _durationMs.value = prevSong.durationMs
                    _currentPositionMs.value = 0L
                }
                controller.seekToPreviousMediaItem()
            }
        }
    }

    override fun toggleRepeatMode() {
        val nextMode = _repeatMode.value.next()
        _repeatMode.value = nextMode
        mediaController?.repeatMode = when (nextMode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    override fun toggleShuffleMode() {
        val nextMode = _shuffleMode.value.toggle()
        _shuffleMode.value = nextMode
        val tracks = _queue.value
        val activeIndex = _currentSong.value?.let { active -> tracks.indexOfFirst { it.id == active.id } }
            ?.takeIf { it in tracks.indices }
            ?: mediaController?.currentMediaItemIndex?.takeIf { it in tracks.indices }
        shuffleEngine.updateCount(tracks.size.toLong(), currentSongIndex = activeIndex?.toLong())
        if (nextMode == ShuffleMode.ON) {
            shuffleEngine.reshuffle(currentSongIndex = activeIndex?.toLong())
        }
        mediaController?.shuffleModeEnabled = false
    }

    override fun removeFromQueue(index: Int) {
        val current = _queue.value.toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            _queue.value = current
            val activeIndex = _currentSong.value?.let { active -> current.indexOfFirst { it.id == active.id } }
                ?.takeIf { it in current.indices }
            shuffleEngine.updateCount(current.size.toLong(), currentSongIndex = activeIndex?.toLong())
            mediaController?.removeMediaItem(index)
        }
    }

    override fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _queue.value.toMutableList()
        if (fromIndex in current.indices && toIndex in current.indices) {
            val item = current.removeAt(fromIndex)
            current.add(toIndex, item)
            _queue.value = current
            mediaController?.moveMediaItem(fromIndex, toIndex)
        }
    }

    override fun playNext(song: Song) {
        val controller = mediaController
        val currentQueue = _queue.value.toMutableList()
        if (currentQueue.isEmpty() || controller == null || controller.mediaItemCount == 0) {
            playSong(song)
            return
        }
        val currentIndex = controller.currentMediaItemIndex
            .takeIf { it in currentQueue.indices }
            ?: _currentSong.value?.let { active -> currentQueue.indexOfFirst { it.id == active.id } }
            ?: -1
        val insertIndex = (currentIndex + 1).coerceIn(0, currentQueue.size)
        currentQueue.add(insertIndex, song)
        _queue.value = currentQueue
        shuffleEngine.updateCount(currentQueue.size.toLong(), currentSongIndex = currentIndex.takeIf { it >= 0 }?.toLong())
        controller.addMediaItem(insertIndex.coerceIn(0, controller.mediaItemCount), song.toMediaItem())
    }

    override fun addToQueue(song: Song) {
        val controller = mediaController
        val currentQueue = _queue.value.toMutableList()
        if (currentQueue.isEmpty() || controller == null || controller.mediaItemCount == 0) {
            playSong(song)
            return
        }
        currentQueue.add(song)
        _queue.value = currentQueue
        val activeIndex = _currentSong.value?.let { active -> currentQueue.indexOfFirst { it.id == active.id } }
            ?.takeIf { it in currentQueue.indices }
        shuffleEngine.updateCount(currentQueue.size.toLong(), currentSongIndex = activeIndex?.toLong())
        controller.addMediaItem(song.toMediaItem())
    }

    override fun clearQueue() {
        _queue.value = emptyList()
        shuffleEngine.updateCount(0L)
        mediaController?.clearMediaItems()
        _currentSong.value = null
        _isPlaying.value = false
        _currentPositionMs.value = 0L
    }

    override fun updateFavoriteStatus(songId: Long, isFavorite: Boolean) {
        if (_currentSong.value?.id == songId) {
            _currentSong.value = _currentSong.value?.copy(isFavorite = isFavorite)
        }
        _queue.value = _queue.value.map {
            if (it.id == songId) it.copy(isFavorite = isFavorite) else it
        }
    }

    private fun Song.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artistName)
            .setAlbumTitle(albumTitle)
            .setArtworkUri(artworkUri.takeIf { it.isNotBlank() }?.toUri())
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(mediaUri)
            .setMediaMetadata(metadata)
            .build()
    }
}

