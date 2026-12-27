package com.flacify.music.feature.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.flacify.music.core.data.artist.artwork.ArtistArtworkManager
import com.flacify.music.core.data.repository.PlaybackRepository
import com.flacify.music.core.data.repository.PlaylistRepository
import com.flacify.music.core.data.repository.SongRepository
import com.flacify.music.core.data.repository.UserPreferencesRepository
import com.flacify.music.core.model.Album
import com.flacify.music.core.model.AlbumSortOption
import com.flacify.music.core.model.Artist
import com.flacify.music.core.model.ArtistDetailSortOption
import com.flacify.music.core.model.Playlist
import com.flacify.music.core.model.Song
import com.flacify.music.core.model.SortOption
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryTab(val title: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists")
}

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val songRepository: SongRepository,
    private val playbackRepository: PlaybackRepository,
    private val playlistRepository: PlaylistRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val artistArtworkManager: ArtistArtworkManager
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(LibraryTab.SONGS)
    val selectedTab: StateFlow<LibraryTab> = _selectedTab.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.TITLE_ASC)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    val albumSortOption: StateFlow<AlbumSortOption> = userPreferencesRepository.albumSortOption
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AlbumSortOption.TITLE_ASC)

    val artistDetailSortOption: StateFlow<ArtistDetailSortOption> = userPreferencesRepository.artistDetailSortOption
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ArtistDetailSortOption.TITLE)

    val downloadArtistImagesEnabled: StateFlow<Boolean> = userPreferencesRepository.downloadArtistImagesEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val songCount = songRepository.getSongCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val albumCount = songRepository.getAlbumCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val artistCount = songRepository.getArtistCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val albums: StateFlow<List<Album>> = combine(
        songRepository.getAllAlbums(),
        albumSortOption
    ) { albumList, sort ->
        when (sort) {
            AlbumSortOption.TITLE_ASC -> albumList.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            AlbumSortOption.TITLE_DESC -> albumList.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.title })
            AlbumSortOption.ARTIST -> albumList.sortedWith(
                compareBy<Album, String>(String.CASE_INSENSITIVE_ORDER) { it.artistName }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
            AlbumSortOption.YEAR_DESC -> albumList.sortedWith(
                compareByDescending<Album> { it.year }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
            AlbumSortOption.TRACK_COUNT_DESC -> albumList.sortedWith(
                compareByDescending<Album> { it.trackCount }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<Artist>> = songRepository.getAllArtists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> = playlistRepository.getAllPlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistCount = playlists.map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val favoriteCount: StateFlow<Int> = songRepository.getFavoriteSongs()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _selectedAlbum = MutableStateFlow<Album?>(null)
    val selectedAlbum: StateFlow<Album?> = _selectedAlbum.asStateFlow()

    val selectedAlbumSongs: StateFlow<List<Song>> = _selectedAlbum
        .flatMapLatest { album ->
            if (album != null) songRepository.getSongsByAlbum(album.id)
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedArtistId = MutableStateFlow<Long?>(null)

    private val _selectedArtistFallback = MutableStateFlow<Artist?>(null)

    val selectedArtist: StateFlow<Artist?> = _selectedArtistId
        .flatMapLatest { artistId ->
            if (artistId != null) {
                songRepository.observeArtistById(artistId)
                    .map { live -> live ?: _selectedArtistFallback.value?.takeIf { it.id == artistId } }
            } else {
                flowOf(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val selectedArtistSongs: StateFlow<List<Song>> = combine(
        _selectedArtistId.flatMapLatest { artistId ->
            if (artistId != null) songRepository.getSongsByArtist(artistId)
            else flowOf(emptyList())
        },
        artistDetailSortOption
    ) { songs, sort ->
        sortArtistSongs(songs, sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPlaylist = MutableStateFlow<Playlist?>(null)
    val selectedPlaylist: StateFlow<Playlist?> = _selectedPlaylist.asStateFlow()

    val selectedPlaylistSongs: StateFlow<List<Song>> = _selectedPlaylist
        .flatMapLatest { playlist ->
            if (playlist != null) playlistRepository.getSongsForPlaylist(playlist.id)
            else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentPlayingSong = playbackRepository.currentSong
    val isPlaying = playbackRepository.isPlaying

    val pagedSongs: Flow<PagingData<Song>> = _sortOption
        .flatMapLatest { sort ->
            songRepository.getSongsPaged(sort)
        }
        .cachedIn(viewModelScope)

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
    }

    fun selectSortOption(sort: SortOption) {
        _sortOption.value = sort
    }

    fun selectAlbumSortOption(sort: AlbumSortOption) {
        viewModelScope.launch {
            userPreferencesRepository.setAlbumSortOption(sort)
        }
    }

    fun selectArtistDetailSortOption(sort: ArtistDetailSortOption) {
        viewModelScope.launch {
            userPreferencesRepository.setArtistDetailSortOption(sort)
        }
    }

    fun selectAlbum(album: Album?) {
        _selectedAlbum.value = album
    }

    fun selectArtist(artist: Artist?) {
        _selectedArtistFallback.value = artist
        _selectedArtistId.value = artist?.id
        if (artist != null && !artist.isUnknown) {
            artistArtworkManager.requestArtworkIfEligible(artist.id, targetWidthPx = 640)
        }
    }

    fun openArtistForSong(songId: Long) {
        viewModelScope.launch {
            val canonicalArtistId = songRepository.getPrimaryArtistIdForSong(songId) ?: return@launch
            val artist = artists.value.find { it.id == canonicalArtistId }
                ?: Artist(id = canonicalArtistId, name = "", trackCount = 0, albumCount = 0)
            selectPlaylist(null)
            selectAlbum(null)
            selectTab(LibraryTab.ARTISTS)
            selectArtist(artist)
        }
    }

    fun openArtistById(artistId: Long, fallback: Artist? = null) {
        val artist = artists.value.find { it.id == artistId } ?: fallback ?: return
        selectPlaylist(null)
        selectAlbum(null)
        selectTab(LibraryTab.ARTISTS)
        selectArtist(artist)
    }

    fun requestArtistThumbnail(artist: Artist) {
        if (!artist.isUnknown) {
            artistArtworkManager.requestArtworkIfEligible(artist.id, targetWidthPx = 256)
        }
    }

    fun refreshArtistArtwork(artistId: Long) {
        artistArtworkManager.requestArtworkIfEligible(artistId, forceRefresh = true, targetWidthPx = 640)
    }

    suspend fun setCustomArtistImage(artistId: Long, uri: Uri): Boolean {
        return artistArtworkManager.setCustomArtistImage(artistId, uri)
    }

    suspend fun resetArtistImage(artistId: Long) {
        artistArtworkManager.resetArtistImage(artistId)
    }

    fun playAllForArtist(artistId: Long, shuffle: Boolean = false) {
        viewModelScope.launch {
            val loaded = selectedArtistSongs.value
            val fullList = if (loaded.isNotEmpty() && _selectedArtistId.value == artistId) {
                loaded
            } else {
                sortArtistSongs(songRepository.getAllSongsByArtistOnce(artistId), artistDetailSortOption.value)
            }
            val deduped = fullList.distinctBy { it.id }
            if (deduped.isEmpty()) return@launch
            val queue = if (shuffle) deduped.shuffled() else deduped
            playbackRepository.playSong(queue.first(), queue)
        }
    }

    fun selectPlaylist(playlist: Playlist?) {
        _selectedPlaylist.value = playlist
    }

    suspend fun createPlaylist(name: String, songIdToAdd: Long? = null) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) playlistRepository.createPlaylist(trimmed, songIdToAdd)
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
            if (_selectedPlaylist.value?.id == playlistId) {
                _selectedPlaylist.value = null
            }
        }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch {
            playlistRepository.removeSongFromPlaylist(playlistId, songId)
        }
    }

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) {
        playlistRepository.addSongToPlaylist(playlistId, songId)
    }

    fun playSong(song: Song, songs: List<Song> = emptyList()) {
        val deduped = if (songs.isNotEmpty()) songs.distinctBy { it.id } else emptyList()
        val startIndex = deduped.indexOfFirst { it.id == song.id }
        if (startIndex >= 0) {
            playbackRepository.playQueue(deduped, startIndex)
        } else {
            // Paging may have refreshed between displaying the row and handling the tap.
            playbackRepository.playSong(song)
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0) {
        val deduped = songs.distinctBy { it.id }
        if (deduped.isNotEmpty()) {
            val songToPlay = deduped.getOrElse(startIndex) { deduped.first() }
            playbackRepository.playSong(songToPlay, deduped)
        }
    }

    fun toggleFavorite(song: Song) {
        val newFav = !song.isFavorite
        playbackRepository.updateFavoriteStatus(song.id, newFav)
        viewModelScope.launch {
            songRepository.setFavorite(song.id, newFav)
        }
    }

    fun playNext(song: Song) {
        playbackRepository.playNext(song)
    }

    fun addToQueue(song: Song) {
        playbackRepository.addToQueue(song)
    }

    private fun sortArtistSongs(songs: List<Song>, sort: ArtistDetailSortOption): List<Song> {
        val deduped = songs.distinctBy { it.id }
        return when (sort) {
            ArtistDetailSortOption.TITLE -> deduped.sortedWith(
                compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
            ArtistDetailSortOption.ALBUM -> deduped.sortedWith(
                compareBy<Song, String>(String.CASE_INSENSITIVE_ORDER) { it.albumTitle }
                    .thenBy { it.discNumber }
                    .thenBy { it.trackNumber }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
            ArtistDetailSortOption.DATE_ADDED -> deduped.sortedWith(
                compareByDescending<Song> { it.dateAdded }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
            ArtistDetailSortOption.YEAR -> deduped.sortedWith(
                compareByDescending<Song> { it.year }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.albumTitle }
                    .thenBy { it.trackNumber }
            )
            ArtistDetailSortOption.DURATION -> deduped.sortedWith(
                compareByDescending<Song> { it.durationMs }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
        }
    }
}

