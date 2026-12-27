package com.flacify.music.core.data.repository

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.flacify.music.core.data.lyrics.LrcParser
import com.flacify.music.core.data.lyrics.Lyrics
import com.flacify.music.core.database.dao.LyricsDao
import com.flacify.music.core.database.entity.SongLyricsEntity
import com.flacify.music.core.model.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val lyricsDao: LyricsDao
) : LyricsRepository {

    override fun getLyrics(song: Song): Flow<LyricsResult> = flow {
        emit(LyricsResult.Loading)

        // Tier 1: Room cache
        val cached = lyricsDao.getLyrics(song.id)
        if (cached != null) {
            if (cached.isInstrumental) {
                emit(LyricsResult.Success(Lyrics(emptyList(), isSynchronized = false), isInstrumental = true, source = cached.source))
                return@flow
            }
            val raw = cached.syncedLyrics ?: cached.plainLyrics
            if (!raw.isNullOrBlank()) {
                val parsed = LrcParser.parse(raw)
                if (parsed.lines.isNotEmpty()) {
                    emit(LyricsResult.Success(parsed, isInstrumental = false, source = cached.source))
                    return@flow
                }
            }
        }

        // Tier 2: Local sidecar (.lrc / .txt)
        val localFileLyrics = findLocalSidecarLyrics(song)
        if (localFileLyrics != null) {
            val parsed = LrcParser.parse(localFileLyrics)
            if (parsed.lines.isNotEmpty()) {
                lyricsDao.upsertLyrics(
                    SongLyricsEntity(
                        songId = song.id,
                        syncedLyrics = if (parsed.isSynchronized) localFileLyrics else null,
                        plainLyrics = if (!parsed.isSynchronized) localFileLyrics else null,
                        isInstrumental = false,
                        source = "local_sidecar"
                    )
                )
                emit(LyricsResult.Success(parsed, isInstrumental = false, source = "local_sidecar"))
                return@flow
            }
        }

        emit(LyricsResult.Empty("No local lyrics found for \"${song.title}\""))
    }.flowOn(Dispatchers.IO)

    override suspend fun importLyrics(songId: Long, lrcContent: String): LyricsResult = withContext(Dispatchers.IO) {
        try {
            val parsed = LrcParser.parse(lrcContent)
            if (parsed.lines.isEmpty()) {
                return@withContext LyricsResult.Empty("Imported file contains no valid lyric lines")
            }
            lyricsDao.upsertLyrics(
                SongLyricsEntity(
                    songId = songId,
                    syncedLyrics = if (parsed.isSynchronized) lrcContent else null,
                    plainLyrics = if (!parsed.isSynchronized) lrcContent else null,
                    isInstrumental = false,
                    source = "user_import"
                )
            )
            LyricsResult.Success(parsed, isInstrumental = false, source = "user_import")
        } catch (e: Exception) {
            LyricsResult.Empty(e.message ?: "Failed to parse imported lyrics")
        }
    }

    private fun findLocalSidecarLyrics(song: Song): String? {
        try {
            val audioPath = resolveFilePath(song.mediaUri) ?: return null
            val audioFile = File(audioPath)
            if (!audioFile.exists()) return null

            val parentDir = audioFile.parentFile ?: return null

            val sidecarLrc = File(parentDir, "${audioFile.nameWithoutExtension}.lrc")
            if (sidecarLrc.exists() && sidecarLrc.canRead()) {
                val text = sidecarLrc.readText()
                if (text.isNotBlank()) return text
            }

            val sidecarTxt = File(parentDir, "${audioFile.nameWithoutExtension}.txt")
            if (sidecarTxt.exists() && sidecarTxt.canRead()) {
                val text = sidecarTxt.readText()
                if (text.isNotBlank()) return text
            }

            val titleLrc = File(parentDir, "${song.title}.lrc")
            if (titleLrc.exists() && titleLrc.canRead()) {
                val text = titleLrc.readText()
                if (text.isNotBlank()) return text
            }

            val siblingFiles = parentDir.listFiles() ?: emptyArray()
            val targetBaseNames = setOf(
                audioFile.nameWithoutExtension.lowercase(),
                song.title.lowercase().trim()
            )
            for (file in siblingFiles) {
                if (file.isFile && (file.extension.equals("lrc", ignoreCase = true) || file.extension.equals("txt", ignoreCase = true))) {
                    if (targetBaseNames.contains(file.nameWithoutExtension.lowercase())) {
                        val text = file.readText()
                        if (text.isNotBlank()) return text
                    }
                }
            }
        } catch (_: Exception) {
            // Ignore filesystem access exceptions
        }
        return null
    }

    private fun resolveFilePath(mediaUriString: String): String? {
        try {
            val uri = Uri.parse(mediaUriString)
            if (uri.scheme == "file") {
                return uri.path
            }
            if (uri.scheme == "content") {
                val projection = arrayOf(MediaStore.Audio.Media.DATA)
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    if (dataCol != -1 && cursor.moveToFirst()) {
                        return cursor.getString(dataCol)
                    }
                }
            }
        } catch (_: Exception) {
            // ContentResolver query failed
        }
        return null
    }
}
