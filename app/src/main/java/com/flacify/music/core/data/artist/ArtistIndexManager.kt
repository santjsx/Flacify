package com.flacify.music.core.data.artist

import androidx.room.withTransaction
import com.flacify.music.core.database.FlacifyDatabase
import com.flacify.music.core.database.dao.ArtistDao
import com.flacify.music.core.database.entity.ArtistIndexStateEntity
import com.flacify.music.core.database.entity.SongArtistCrossRef
import com.flacify.music.core.database.entity.SongEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates safe, idempotent, resumable artist relationship indexing.
 *
 * - Backfills existing songs in bounded batches (`BATCH_SIZE = 250`) after DB migration.
 * - Persists resume cursor in `artist_index_state` so process death recovers cleanly.
 * - Skips rebuilds on subsequent launches when `index_version` matches and `is_complete = true`.
 * - Supports incremental single-song / batch updates and orphan pruning after confirmed deletion.
 * - Never blocks main thread or interrupts active playback.
 */
@Singleton
class ArtistIndexManager @Inject constructor(
    private val database: FlacifyDatabase,
    private val artistDao: ArtistDao,
    private val identityResolver: ArtistIdentityResolver
) {
    private val indexMutex = Mutex()

    private val _isIndexing = MutableStateFlow(false)
    val isIndexing: StateFlow<Boolean> = _isIndexing.asStateFlow()

    /**
     * Ensures the canonical artist index matches [CURRENT_INDEX_VERSION].
     * Resumes from the last committed song ID if a prior run was interrupted.
     */
    suspend fun ensureIndexUpToDate() = withContext(Dispatchers.IO) {
        indexMutex.withLock {
            val state = artistDao.getIndexState()
            if (state != null && state.indexVersion == CURRENT_INDEX_VERSION && state.isComplete) {
                return@withLock
            }

            _isIndexing.value = true
            try {
                var cursorSongId = if (state != null && state.indexVersion == CURRENT_INDEX_VERSION) {
                    state.lastProcessedSongId
                } else {
                    0L
                }

                // Persist starting state so interruption resumes from cursor
                artistDao.upsertIndexState(
                    ArtistIndexStateEntity(
                        id = 1,
                        indexVersion = CURRENT_INDEX_VERSION,
                        lastProcessedSongId = cursorSongId,
                        isComplete = false,
                        updatedAt = System.currentTimeMillis()
                    )
                )

                while (true) {
                    val batch = artistDao.getSongsBatchAfter(cursorSongId, BATCH_SIZE)
                    if (batch.isEmpty()) break

                    val lastIdInBatch = batch.last().id
                    val now = System.currentTimeMillis()

                    database.withTransaction {
                        indexSongsInCurrentTransaction(batch, now)
                        artistDao.upsertIndexState(
                            ArtistIndexStateEntity(
                                id = 1,
                                indexVersion = CURRENT_INDEX_VERSION,
                                lastProcessedSongId = lastIdInBatch,
                                isComplete = false,
                                updatedAt = now
                            )
                        )
                    }
                    cursorSongId = lastIdInBatch
                }

                database.withTransaction {
                    artistDao.pruneOrphanedArtists()
                    artistDao.upsertIndexState(
                        ArtistIndexStateEntity(
                            id = 1,
                            indexVersion = CURRENT_INDEX_VERSION,
                            lastProcessedSongId = cursorSongId,
                            isComplete = true,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            } finally {
                _isIndexing.value = false
            }
        }
    }

    /**
     * Incrementally updates artist relationships for songs added or modified during scanning.
     * Unchanged artists and unrelated songs are preserved.
     */
    suspend fun indexSongs(songs: List<SongEntity>) = withContext(Dispatchers.IO) {
        if (songs.isEmpty()) return@withContext
        indexMutex.withLock {
            val now = System.currentTimeMillis()
            songs.chunked(BATCH_SIZE).forEach { batch ->
                database.withTransaction {
                    indexSongsInCurrentTransaction(batch, now)
                }
            }
            // Mark index complete if this ran on a freshly initialized DB
            val state = artistDao.getIndexState()
            if (state == null || (state.indexVersion == CURRENT_INDEX_VERSION && !state.isComplete)) {
                val maxId = songs.maxOf { it.id }
                if (state == null) {
                    artistDao.upsertIndexState(
                        ArtistIndexStateEntity(
                            id = 1,
                            indexVersion = CURRENT_INDEX_VERSION,
                            lastProcessedSongId = maxId,
                            isComplete = true,
                            updatedAt = now
                        )
                    )
                }
            }
        }
    }

    /**
     * Removes cross-references for confirmed deleted song IDs and prunes empty artist rows
     * (retaining any artist that still holds user-selected custom artwork).
     */
    suspend fun handleSongsDeleted(deletedSongIds: List<Long>) = withContext(Dispatchers.IO) {
        if (deletedSongIds.isEmpty()) return@withContext
        indexMutex.withLock {
            database.withTransaction {
                deletedSongIds.chunked(500).forEach { batch ->
                    artistDao.deleteCrossRefsForSongs(batch)
                }
                artistDao.pruneOrphanedArtists()
            }
        }
    }

    private suspend fun indexSongsInCurrentTransaction(songs: List<SongEntity>, nowMs: Long) {
        for (song in songs) {
            val parsed = ArtistCreditParser.parse(rawArtist = song.artistName)
            val refs = mutableListOf<SongArtistCrossRef>()
            val seenArtistIds = hashSetOf<Long>()

            for (credit in parsed) {
                val artistId = identityResolver.resolveArtistId(credit, nowMs)
                if (seenArtistIds.add(artistId)) {
                    refs.add(
                        SongArtistCrossRef(
                            songId = song.id,
                            artistId = artistId,
                            creditOrder = refs.size,
                            creditRole = credit.creditRole
                        )
                    )
                }
            }

            // Avoid unnecessary writes when relationships haven't changed
            val existing = artistDao.getCrossRefsForSong(song.id)
            val unchanged = existing.size == refs.size && existing.all { old ->
                refs.any { new ->
                    new.artistId == old.artistId &&
                        new.creditOrder == old.creditOrder &&
                        new.creditRole == old.creditRole
                }
            }
            if (!unchanged) {
                artistDao.replaceSongRelationships(song.id, refs, song.albumId)
            } else if (song.albumId > 0L) {
                refs.forEach { artistDao.setFallbackAlbumIfMissing(it.artistId, song.albumId) }
            }
        }
    }

    companion object {
        const val CURRENT_INDEX_VERSION = 1
        private const val BATCH_SIZE = 250
    }
}
