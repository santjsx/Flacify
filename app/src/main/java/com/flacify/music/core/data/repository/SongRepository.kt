package com.flacify.music.core.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.flacify.music.core.data.artist.ArtistIndexManager
import com.flacify.music.core.data.artist.ArtistNormalizer
import com.flacify.music.core.data.scanner.MediaStoreScanner
import com.flacify.music.core.data.scanner.ScanStatus
import com.flacify.music.core.database.dao.ArtistDao
import com.flacify.music.core.database.dao.SongDao
import com.flacify.music.core.model.Album
import com.flacify.music.core.model.Artist
import com.flacify.music.core.model.Song
import com.flacify.music.core.model.SortOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface SongRepository {
    fun getSongsPaged(sortOption: SortOption): Flow<PagingData<Song>>
    fun getSongCount(): Flow<Int>
    fun getAlbumCount(): Flow<Int>
    fun getArtistCount(): Flow<Int>
    fun getAllAlbums(): Flow<List<Album>>
    fun getAllArtists(): Flow<List<Artist>>
    fun observeArtistById(artistId: Long): Flow<Artist?>
    fun getSongsByAlbum(albumId: Long): Flow<List<Song>>
    fun getSongsByArtist(artistId: Long): Flow<List<Song>>
    suspend fun getAllSongsByArtistOnce(artistId: Long): List<Song>
    suspend fun getPrimaryArtistIdForSong(songId: Long): Long?
    fun getRecentlyAddedSongs(): Flow<List<Song>>
    fun getMostPlayedSongs(): Flow<List<Song>>
    fun getFavoriteSongs(): Flow<List<Song>>
    fun isFavoriteFlow(songId: Long): Flow<Boolean>
    suspend fun setFavorite(songId: Long, isFavorite: Boolean)
    suspend fun recordPlayback(songId: Long)
    suspend fun searchSongs(query: String): List<Song>
    suspend fun searchArtists(query: String): List<Artist>
    suspend fun scanLibrary(): ScanStatus
    suspend fun ensureArtistIndexUpToDate()
}

@Singleton
class SongRepositoryImpl @Inject constructor(
    private val songDao: SongDao,
    private val artistDao: ArtistDao,
    private val artistIndexManager: ArtistIndexManager,
    private val scanner: MediaStoreScanner,
    private val userPreferencesRepository: UserPreferencesRepository
) : SongRepository {

    override fun getSongsPaged(sortOption: SortOption): Flow<PagingData<Song>> {
        return Pager(
            config = PagingConfig(
                pageSize = 50,
                prefetchDistance = 50,
                enablePlaceholders = false,
                maxSize = 1000 // Bounded memory buffer preventing page eviction churn
            ),
            pagingSourceFactory = {
                when (sortOption) {
                    SortOption.TITLE_ASC -> songDao.getSongsPagedByTitleAsc()
                    SortOption.TITLE_DESC -> songDao.getSongsPagedByTitleDesc()
                    SortOption.ARTIST -> songDao.getSongsPagedByArtist()
                    SortOption.ALBUM -> songDao.getSongsPagedByAlbum()
                    SortOption.DURATION -> songDao.getSongsPagedByDuration()
                    SortOption.DATE_ADDED -> songDao.getSongsPagedByDateAdded()
                    SortOption.PLAY_COUNT -> songDao.getSongsPagedByPlayCount()
                }
            }
        ).flow.map { pagingData ->
            pagingData.map { it.toDomain() }
        }
    }

    override fun getSongCount(): Flow<Int> = songDao.getSongCount()

    override fun getAlbumCount(): Flow<Int> = songDao.getAlbumCount()

    override fun getArtistCount(): Flow<Int> = artistDao.getArtistCount()

    override fun getAllAlbums(): Flow<List<Album>> =
        songDao.getAllAlbums().map { list -> list.map { it.toDomain() } }

    override fun getAllArtists(): Flow<List<Artist>> =
        artistDao.getAllArtists().map { list -> list.map { it.toDomain() } }

    override fun observeArtistById(artistId: Long): Flow<Artist?> =
        artistDao.observeArtistById(artistId).map { it?.toDomain() }

    override fun getSongsByAlbum(albumId: Long): Flow<List<Song>> =
        songDao.getSongsByAlbum(albumId).map { list -> list.map { it.toDomain() } }

    override fun getSongsByArtist(artistId: Long): Flow<List<Song>> =
        artistDao.getSongsByArtist(artistId).map { list -> list.map { it.toDomain() } }

    override suspend fun getAllSongsByArtistOnce(artistId: Long): List<Song> =
        artistDao.getAllSongsByArtistOnce(artistId).map { it.toDomain() }

    override suspend fun getPrimaryArtistIdForSong(songId: Long): Long? =
        artistDao.getPrimaryArtistIdForSong(songId)

    override fun getRecentlyAddedSongs(): Flow<List<Song>> =
        songDao.getRecentlyAddedSongs().map { list -> list.map { it.toDomain() } }

    override fun getMostPlayedSongs(): Flow<List<Song>> =
        songDao.getMostPlayedSongs().map { list -> list.map { it.toDomain() } }

    override fun getFavoriteSongs(): Flow<List<Song>> =
        songDao.getFavoriteSongs().map { list -> list.map { it.toDomain() } }

    override fun isFavoriteFlow(songId: Long): Flow<Boolean> =
        songDao.isFavoriteFlow(songId).map { it ?: false }

    override suspend fun setFavorite(songId: Long, isFavorite: Boolean) {
        songDao.setFavorite(songId, isFavorite)
    }

    override suspend fun recordPlayback(songId: Long) {
        songDao.incrementPlayCount(songId, System.currentTimeMillis())
    }

    override suspend fun searchSongs(query: String): List<Song> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val ftsQuery = sanitizeFtsPrefixQuery(trimmed)
        val normalizedArtistQuery = ArtistNormalizer.toNormalizedKey(trimmed)

        val directHits = if (ftsQuery.isNotEmpty()) {
            runCatching { songDao.searchSongsFts(ftsQuery, pageSize = 50) }
                .getOrDefault(emptyList())
                .ifEmpty { songDao.searchSongs(trimmed) }
        } else {
            songDao.searchSongs(trimmed)
        }

        val canonicalArtistHits = if (normalizedArtistQuery != ArtistNormalizer.UNKNOWN_ARTIST_KEY) {
            runCatching { artistDao.searchSongsByCanonicalArtist(normalizedArtistQuery) }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }

        // Merge preserving original order and deduplicating by stable song ID
        val merged = LinkedHashMap<Long, Song>(directHits.size + canonicalArtistHits.size)
        directHits.forEach { merged[it.id] = it.toDomain() }
        canonicalArtistHits.forEach { merged.putIfAbsent(it.id, it.toDomain()) }
        return merged.values.take(50).toList()
    }

    override suspend fun searchArtists(query: String): List<Artist> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val normalized = ArtistNormalizer.toNormalizedKey(trimmed)
        val effectiveNormalized = if (normalized == ArtistNormalizer.UNKNOWN_ARTIST_KEY) {
            trimmed.lowercase()
        } else {
            normalized
        }
        return artistDao.searchArtists(trimmed, effectiveNormalized).map { it.toDomain() }
    }

    private fun sanitizeFtsPrefixQuery(raw: String): String = raw
        .split(Regex("""\s+"""))
        .map { token -> token.replace(Regex("""[^\p{L}\p{N}]"""), "") }
        .filter { it.isNotEmpty() }
        .joinToString(" ") { "$it*" }

    override suspend fun scanLibrary(): ScanStatus {
        val minSec = userPreferencesRepository.minTrackDurationSec.first()
        return scanner.scanLibrary(minDurationMs = minSec * 1000L)
    }

    override suspend fun ensureArtistIndexUpToDate() {
        artistIndexManager.ensureIndexUpToDate()
    }
}

