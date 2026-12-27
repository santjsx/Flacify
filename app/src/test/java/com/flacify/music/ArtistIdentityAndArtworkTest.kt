package com.flacify.music

import com.flacify.music.core.data.artist.ArtistCreditRole
import com.flacify.music.core.data.artist.ArtistIdentityResolver
import com.flacify.music.core.data.artist.ArtistNormalizer
import com.flacify.music.core.data.artist.ParsedArtistCredit
import com.flacify.music.core.data.artist.artwork.MusicBrainzWikimediaFetcher
import com.flacify.music.core.data.repository.PlaybackRepository
import com.flacify.music.core.data.repository.PlaylistRepository
import com.flacify.music.core.data.repository.SongRepository
import com.flacify.music.core.data.repository.UserPreferencesRepository
import com.flacify.music.core.data.artist.artwork.ArtistArtworkManager
import com.flacify.music.core.database.dao.ArtistDao
import com.flacify.music.core.database.entity.ArtistEntity
import com.flacify.music.core.model.ArtistDetailSortOption
import com.flacify.music.core.model.Song
import com.flacify.music.feature.library.LibraryViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ArtistIdentityAndArtworkTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // TEST 20: Two unrelated artists share the same name but have different verified external IDs
    @Test
    fun distinctMusicBrainzIdsPreserveHomonymsAsSeparateArtists() = runTest(testDispatcher) {
        val dao = mockk<ArtistDao>(relaxed = true)
        val existingA = ArtistEntity(
            id = 1L,
            displayName = "Karthik",
            normalizedKey = "karthik",
            musicBrainzId = "mbid-tamil-karthik"
        )
        coEvery { dao.findByMusicBrainzId("mbid-tamil-karthik") } returns existingA
        coEvery { dao.findByMusicBrainzId("mbid-other-karthik") } returns null
        coEvery { dao.findUnlinkedByNormalizedKey("karthik") } returns null
        coEvery { dao.insertArtist(any()) } returns 2L

        val resolver = ArtistIdentityResolver(dao)
        val idA = resolver.resolveArtistId(
            ParsedArtistCredit("Karthik", "karthik", 0, ArtistCreditRole.PRIMARY, false, "mbid-tamil-karthik")
        )
        val idB = resolver.resolveArtistId(
            ParsedArtistCredit("Karthik", "karthik", 0, ArtistCreditRole.PRIMARY, false, "mbid-other-karthik")
        )

        assertEquals(1L, idA)
        assertEquals(2L, idB)
        assertNotEquals(idA, idB)
        coVerify(exactly = 1) { dao.insertArtist(match { it.musicBrainzId == "mbid-other-karthik" }) }
    }

    @Test
    fun aliasLookupResolvesToCanonicalArtist() = runTest(testDispatcher) {
        val dao = mockk<ArtistDao>(relaxed = true)
        coEvery { dao.findArtistIdByAlias("anirudh") } returns 42L

        val resolver = ArtistIdentityResolver(dao)
        val id = resolver.resolveArtistId(
            ParsedArtistCredit("Anirudh", "anirudh", 0)
        )
        assertEquals(42L, id)
        coVerify(exactly = 0) { dao.insertArtist(any()) }
    }

    @Test
    fun unknownArtistUsesSingleUnknownEntry() = runTest(testDispatcher) {
        val dao = mockk<ArtistDao>(relaxed = true)
        coEvery { dao.findUnknownArtist() } returns ArtistEntity(
            id = 99L,
            displayName = ArtistNormalizer.UNKNOWN_ARTIST_DISPLAY_NAME,
            normalizedKey = ArtistNormalizer.UNKNOWN_ARTIST_KEY,
            isUnknown = true
        )
        val resolver = ArtistIdentityResolver(dao)
        val id = resolver.resolveArtistId(
            ParsedArtistCredit(
                displayName = ArtistNormalizer.UNKNOWN_ARTIST_DISPLAY_NAME,
                normalizedKey = ArtistNormalizer.UNKNOWN_ARTIST_KEY,
                creditOrder = 0,
                isUnknown = true
            )
        )
        assertEquals(99L, id)
    }

    // TEST 15/18/ambiguous matching: MusicBrainz conservative candidate matching
    @Test
    fun musicBrainzParserRejectsAmbiguousCandidatesAndAcceptsExactMatch() {
        val ambiguousJson = """
            {
              "artists": [
                {"id": "id-1", "name": "Karthik", "sort-name": "Karthik", "score": 100},
                {"id": "id-2", "name": "Karthik", "sort-name": "Karthik", "score": 100}
              ]
            }
        """.trimIndent()
        val ambiguous = MusicBrainzWikimediaFetcher.parseBestMusicBrainzArtistId(ambiguousJson, "karthik")
        assertTrue(ambiguous.toString().contains("ambiguous"))

        val clearJson = """
            {
              "artists": [
                {"id": "mbid-arr", "name": "A.R. Rahman", "sort-name": "Rahman, A.R.", "score": 100}
              ]
            }
        """.trimIndent()
        val found = MusicBrainzWikimediaFetcher.parseBestMusicBrainzArtistId(clearJson, "ar rahman")
        assertTrue(found.toString().contains("mbid-arr"))
    }

    @Test
    fun wikidataAndCommonsParsersExtractP18AndLicenseMetadata() {
        val relJson = """
            {
              "relations": [
                {"type": "wikidata", "url": {"resource": "https://www.wikidata.org/wiki/Q105485"}}
              ]
            }
        """.trimIndent()
        val wd = MusicBrainzWikimediaFetcher.parseWikidataIdFromMbRelations(relJson)
        assertTrue(wd.toString().contains("Q105485"))

        val p18Json = """
            {
              "claims": {
                "P18": [
                  {"mainsnak": {"datavalue": {"value": "A._R._Rahman_2022.jpg"}}}
                ]
              }
            }
        """.trimIndent()
        val file = MusicBrainzWikimediaFetcher.parseWikidataP18(p18Json)
        assertTrue(file.toString().contains("A._R._Rahman_2022.jpg"))

        val commonsJson = """
            {
              "query": {
                "pages": {
                  "12345": {
                    "imageinfo": [
                      {
                        "thumburl": "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Rahman.jpg/512px-Rahman.jpg",
                        "descriptionurl": "https://commons.wikimedia.org/wiki/File:Rahman.jpg",
                        "mime": "image/jpeg",
                        "extmetadata": {
                          "Artist": {"value": "<a>Bollywood Hungama</a>"},
                          "LicenseShortName": {"value": "CC BY 3.0"},
                          "LicenseUrl": {"value": "https://creativecommons.org/licenses/by/3.0"}
                        }
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()
        val info = MusicBrainzWikimediaFetcher.parseCommonsImageInfo(commonsJson)
        assertTrue(info.toString().contains("CC BY 3.0"))
        assertTrue(info.toString().contains("Bollywood Hungama"))
        assertTrue(info.toString().contains("512px-Rahman.jpg"))
    }

    @Test
    fun wikidataSearchFallbackRequiresMusicRoleAndRejectsAmbiguity() {
        val rahmanJson = """
            {
              "search": [
                {"id": "Q108560", "label": "A. R. Rahman", "description": "Indian composer and musician"},
                {"id": "Q123314441", "label": "A.R. Rahman and the aesthetic transformation of Indian film scores", "description": "scientific article published in 2017"}
              ]
            }
        """.trimIndent()
        val found = MusicBrainzWikimediaFetcher.parseBestWikidataArtistId(rahmanJson, "ar rahman")
        assertTrue(found.toString().contains("Q108560"))

        val nonMusicJson = """
            {
              "search": [
                {"id": "Q999", "label": "Karthik", "description": "village in India"}
              ]
            }
        """.trimIndent()
        val rejected = MusicBrainzWikimediaFetcher.parseBestWikidataArtistId(nonMusicJson, "karthik")
        assertTrue(rejected.toString().contains("wd_no_confident_match"))

        val ambiguousMusicJson = """
            {
              "search": [
                {"id": "Q1", "label": "Arjun", "description": "Indian playback singer"},
                {"id": "Q2", "label": "Arjun", "description": "Sri Lankan singer and songwriter"}
              ]
            }
        """.trimIndent()
        val ambiguous = MusicBrainzWikimediaFetcher.parseBestWikidataArtistId(ambiguousMusicJson, "arjun")
        assertTrue(ambiguous.toString().contains("ambiguous"))
    }

    // TEST 29: Play All includes the complete unpaginated collection without duplicates
    @Test
    fun playAllForArtistQueuesCompleteDeduplicatedCollection() = runTest(testDispatcher) {
        val songRepo = mockk<SongRepository>(relaxed = true)
        val playbackRepo = mockk<PlaybackRepository>(relaxed = true)
        val playlistRepo = mockk<PlaylistRepository>(relaxed = true)
        val prefs = mockk<UserPreferencesRepository>(relaxed = true)
        val artManager = mockk<ArtistArtworkManager>(relaxed = true)

        val fullSongs = (1L..150L).map { id ->
            Song(
                id = id,
                mediaUri = "content://media/$id",
                title = "Track $id",
                artistId = 999L,
                artistName = "Anirudh Ravichander & Guest",
                albumId = 10L,
                albumTitle = "OST",
                durationMs = 180_000L
            )
        }
        // Include a duplicate entry to verify queue deduplication
        coEvery { songRepo.getAllSongsByArtistOnce(7L) } returns (fullSongs + fullSongs.first())
        coEvery { songRepo.getSongCount() } returns flowOf(150)
        coEvery { songRepo.getAlbumCount() } returns flowOf(1)
        coEvery { songRepo.getArtistCount() } returns flowOf(2)
        coEvery { songRepo.getAllAlbums() } returns flowOf(emptyList())
        coEvery { songRepo.getAllArtists() } returns flowOf(emptyList())
        coEvery { songRepo.getFavoriteSongs() } returns flowOf(emptyList())
        coEvery { playlistRepo.getAllPlaylists() } returns flowOf(emptyList())
        coEvery { playbackRepo.currentSong } returns MutableStateFlow(null)
        coEvery { playbackRepo.isPlaying } returns MutableStateFlow(false)
        coEvery { prefs.albumSortOption } returns MutableStateFlow(com.flacify.music.core.model.AlbumSortOption.TITLE_ASC)
        coEvery { prefs.artistDetailSortOption } returns MutableStateFlow(ArtistDetailSortOption.TITLE)
        coEvery { prefs.downloadArtistImagesEnabled } returns MutableStateFlow(false)

        val vm = LibraryViewModel(songRepo, playbackRepo, playlistRepo, prefs, artManager)
        vm.playAllForArtist(artistId = 7L, shuffle = false)
        advanceUntilIdle()

        coVerify(exactly = 1) {
            playbackRepo.playSong(any(), match { queue -> queue.size == 150 && queue.map { it.id }.distinct().size == 150 })
        }
    }
}
