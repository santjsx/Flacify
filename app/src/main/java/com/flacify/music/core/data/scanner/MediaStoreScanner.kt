package com.flacify.music.core.data.scanner

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.flacify.music.core.data.artist.ArtistIndexManager
import com.flacify.music.core.database.dao.SongDao
import com.flacify.music.core.database.entity.SongEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ScanStatus {
    data object Idle : ScanStatus
    data class Scanning(val progress: Int, val total: Int) : ScanStatus
    data class Completed(val addedCount: Int, val deletedCount: Int) : ScanStatus
    data class Error(val message: String) : ScanStatus
}

@Singleton
class MediaStoreScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val songDao: SongDao,
    private val artistIndexManager: ArtistIndexManager
) {
    private val _scanStatus = MutableStateFlow<ScanStatus>(ScanStatus.Idle)
    val scanStatus: Flow<ScanStatus> = _scanStatus.asStateFlow()

    suspend fun scanLibrary(minDurationMs: Long = 15000L): ScanStatus = withContext(Dispatchers.IO) {
        try {
            _scanStatus.value = ScanStatus.Scanning(0, 0)

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST_ID,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.DATE_ADDED,
                MediaStore.Audio.Media.DATE_MODIFIED,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE
            )

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
            val selectionArgs = arrayOf(minDurationMs.toString())
            val sortOrder = "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"

            val existingIds = songDao.getAllSongIds().toHashSet()
            val existingMetadataMap = songDao.getAllUserMetadata().associateBy { it.id }
            val discoveredIds = hashSetOf<Long>()
            val discoveredSongs = mutableListOf<SongEntity>()

            val cursor = context.contentResolver.query(
                collection,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )

            // Guard against null cursor (e.g., revoked permission / MediaStore unavailable / unmounted SD card)
            if (cursor == null) {
                val error = ScanStatus.Error("Storage unavailable — existing library preserved")
                _scanStatus.value = error
                return@withContext error
            }

            cursor.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val trackCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val dateAddedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val dateModifiedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

                val total = c.count
                var processed = 0

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    discoveredIds.add(id)

                    val uri: Uri = ContentUris.withAppendedId(collection, id)
                    val rawTrack = c.getInt(trackCol)
                    val trackNumber = if (rawTrack >= 1000) rawTrack % 1000 else rawTrack
                    val discNumber = if (rawTrack >= 1000) rawTrack / 1000 else 1
                    val existingMeta = existingMetadataMap[id]

                    val song = SongEntity(
                        id = id,
                        mediaUri = uri.toString(),
                        title = c.getString(titleCol) ?: "Unknown Title",
                        artistId = c.getLong(artistIdCol),
                        artistName = c.getString(artistCol) ?: "",
                        albumId = c.getLong(albumIdCol),
                        albumTitle = c.getString(albumCol) ?: "Unknown Album",
                        durationMs = c.getLong(durationCol),
                        trackNumber = trackNumber,
                        discNumber = discNumber,
                        year = c.getInt(yearCol),
                        dateAdded = c.getLong(dateAddedCol),
                        dateModified = c.getLong(dateModifiedCol),
                        fileSize = c.getLong(sizeCol),
                        mimeType = c.getString(mimeCol) ?: "",
                        playCount = existingMeta?.playCount ?: 0,
                        lastPlayedTimestamp = existingMeta?.lastPlayedTimestamp ?: 0L,
                        isFavorite = existingMeta?.isFavorite ?: false
                    )
                    discoveredSongs.add(song)
                    processed++

                    if (processed % 250 == 0 || processed == total) {
                        _scanStatus.value = ScanStatus.Scanning(processed, total)
                    }
                }
            }

            // Batch upsert in chunks of 500 to keep SQLite transaction buffer bounded
            discoveredSongs.chunked(500).forEach { batch ->
                songDao.upsertSongs(batch)
            }

            // Incrementally resolve canonical artist relationships for added/updated tracks
            if (discoveredSongs.isNotEmpty()) {
                artistIndexManager.indexSongs(discoveredSongs)
            }

            // Identify and prune deleted tracks safely (skip mass wipe if MediaStore unexpectedly returned 0 while library had songs)
            val removedIds = if (discoveredIds.isEmpty() && existingIds.isNotEmpty()) {
                emptyList()
            } else {
                existingIds.filter { !discoveredIds.contains(it) }
            }
            if (removedIds.isNotEmpty()) {
                removedIds.chunked(500).forEach { batch ->
                    songDao.deleteSongsByIds(batch)
                }
                artistIndexManager.handleSongsDeleted(removedIds)
            }

            val addedCount = discoveredSongs.count { !existingIds.contains(it.id) }
            val completed = ScanStatus.Completed(addedCount = addedCount, deletedCount = removedIds.size)
            _scanStatus.value = completed
            completed
        } catch (e: SecurityException) {
            val error = ScanStatus.Error("Audio permission required — existing library preserved")
            _scanStatus.value = error
            error
        } catch (e: Exception) {
            val error = ScanStatus.Error(e.message ?: "Failed to scan media store")
            _scanStatus.value = error
            error
        }
    }
}

