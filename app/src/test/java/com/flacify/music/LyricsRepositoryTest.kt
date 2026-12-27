package com.flacify.music

import android.content.Context
import com.flacify.music.core.data.repository.LyricsRepositoryImpl
import com.flacify.music.core.data.repository.LyricsResult
import com.flacify.music.core.database.dao.LyricsDao
import com.flacify.music.core.database.entity.SongLyricsEntity
import com.flacify.music.core.model.Song
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsRepositoryTest {

    private val context: Context = mockk(relaxed = true)
    private val lyricsDao: LyricsDao = mockk(relaxed = true)

    private val repository = LyricsRepositoryImpl(
        context = context,
        lyricsDao = lyricsDao
    )

    private val testSong = Song(
        id = 101L,
        mediaUri = "content://media/external/audio/media/101",
        title = "Yellow",
        artistId = 1L,
        artistName = "Coldplay",
        albumId = 2L,
        albumTitle = "Parachutes",
        durationMs = 267000L
    )

    @Test
    fun getLyrics_whenCachedInRoom_emitsCached() = runTest {
        coEvery { lyricsDao.getLyrics(101L) } returns SongLyricsEntity(
            songId = 101L,
            syncedLyrics = "[00:10.00]Look at the stars\n[00:15.00]Look how they shine",
            source = "room_cache"
        )

        val emissions = repository.getLyrics(testSong).toList()

        assertEquals(2, emissions.size)
        assertTrue(emissions[0] is LyricsResult.Loading)
        val success = emissions[1] as LyricsResult.Success
        assertEquals(2, success.lyrics.lines.size)
        assertEquals("Look at the stars", success.lyrics.lines[0].text)
    }

    @Test
    fun getLyrics_whenInstrumentalCached_emitsInstrumentalSuccess() = runTest {
        coEvery { lyricsDao.getLyrics(101L) } returns SongLyricsEntity(
            songId = 101L,
            isInstrumental = true,
            source = "user_import"
        )

        val emissions = repository.getLyrics(testSong).toList()

        val success = emissions[1] as LyricsResult.Success
        assertTrue(success.isInstrumental)
        assertEquals(0, success.lyrics.lines.size)
    }

    @Test
    fun getLyrics_whenMissing_emitsEmpty() = runTest {
        coEvery { lyricsDao.getLyrics(101L) } returns null

        val emissions = repository.getLyrics(testSong).toList()

        assertTrue(emissions[0] is LyricsResult.Loading)
        assertTrue(emissions[1] is LyricsResult.Empty)
    }

    @Test
    fun importLyrics_parsesAndSavesToRoom() = runTest {
        val lrc = "[00:01.00]Custom user lyrics"
        val result = repository.importLyrics(101L, lrc)

        assertTrue(result is LyricsResult.Success)
        val success = result as LyricsResult.Success
        assertEquals(1, success.lyrics.lines.size)
        assertEquals("Custom user lyrics", success.lyrics.lines[0].text)

        coVerify(exactly = 1) {
            lyricsDao.upsertLyrics(
                match { it.songId == 101L && it.source == "user_import" }
            )
        }
    }
}
