package com.flacify.music

import com.flacify.music.core.data.artist.ArtistCreditInput
import com.flacify.music.core.data.artist.ArtistCreditParser
import com.flacify.music.core.data.artist.ArtistCreditRole
import com.flacify.music.core.data.artist.ArtistNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistCreditParserTest {

    // TEST 01: A & B
    @Test
    fun parsesAmpersandCollaboration() {
        val credits = ArtistCreditParser.parse("Anirudh Ravichander & Dhanush")
        assertEquals(listOf("Anirudh Ravichander", "Dhanush"), credits.map { it.displayName })
    }

    // TEST 02: A, B & C
    @Test
    fun parsesMixedCommaAndAmpersandCollaboration() {
        val credits = ArtistCreditParser.parse("Anirudh Ravichander, Vedan & Heisenberg")
        assertEquals(
            listOf("Anirudh Ravichander", "Vedan", "Heisenberg"),
            credits.map { it.displayName }
        )
        assertEquals(listOf(0, 1, 2), credits.map { it.creditOrder })
    }

    @Test
    fun parsesCommaWithoutSpaceAndSemicolonAndUnicodeX() {
        assertEquals(
            listOf("Anirudh Ravichander", "Dhanush"),
            ArtistCreditParser.parse("Anirudh Ravichander,Dhanush").map { it.displayName }
        )
        assertEquals(
            listOf("Anirudh Ravichander", "Dhanush"),
            ArtistCreditParser.parse("Anirudh Ravichander ; Dhanush").map { it.displayName }
        )
        assertEquals(
            listOf("Anirudh Ravichander", "Dhanush"),
            ArtistCreditParser.parse("Anirudh Ravichander × Dhanush").map { it.displayName }
        )
        assertEquals(
            listOf("Anirudh Ravichander", "Dhanush"),
            ArtistCreditParser.parse("Anirudh Ravichander x Dhanush").map { it.displayName }
        )
    }

    // TEST 03: A feat. B (+ featuring, ft., ft, parenthetical)
    @Test
    fun parsesFeaturingFormatsAndRoles() {
        val cases = listOf(
            "Anirudh Ravichander feat. Dhanush",
            "Anirudh Ravichander ft Dhanush",
            "Anirudh Ravichander featuring Dhanush",
            "Anirudh Ravichander (feat. Dhanush)",
            "Anirudh Ravichander [ft. Dhanush]"
        )
        cases.forEach { input ->
            val credits = ArtistCreditParser.parse(input)
            assertEquals("Failed for: $input", listOf("Anirudh Ravichander", "Dhanush"), credits.map { it.displayName })
            assertEquals("Failed role for: $input", ArtistCreditRole.PRIMARY, credits[0].creditRole)
            assertEquals("Failed role for: $input", ArtistCreditRole.FEATURED, credits[1].creditRole)
        }
    }

    @Test
    fun parsesRealWorldExampleDatasetCounts() {
        val tracks = listOf(
            "Anirudh Ravichander",
            "Anirudh Ravichander & Dhanush",
            "Anirudh Ravichander & Arivu",
            "Anirudh Ravichander, Vedan & Heisenberg",
            "Dhanush & Anirudh Ravichander"
        )
        val counts = mutableMapOf<String, Int>()
        tracks.forEach { raw ->
            ArtistCreditParser.parse(raw).forEach { credit ->
                counts[credit.displayName] = (counts[credit.displayName] ?: 0) + 1
            }
        }
        assertEquals(5, counts["Anirudh Ravichander"])
        assertEquals(2, counts["Dhanush"])
        assertEquals(1, counts["Arivu"])
        assertEquals(1, counts["Heisenberg"])
        assertEquals(1, counts["Vedan"])
    }

    // TEST 04: A & A
    @Test
    fun deduplicatesRepeatedArtistInSameTrack() {
        val credits = ArtistCreditParser.parse("Anirudh Ravichander & Anirudh Ravichander")
        assertEquals(listOf("Anirudh Ravichander"), credits.map { it.displayName })
    }

    // TEST 05: A, A & B
    @Test
    fun deduplicatesPartialRepeatsInSameTrack() {
        val credits = ArtistCreditParser.parse("A.R. Rahman, A. R. Rahman & Shreya Ghoshal")
        assertEquals(2, credits.size)
        assertEquals("shreya ghoshal", credits[1].normalizedKey)
    }

    // TEST 06: A.R. Rahman normalization variants
    @Test
    fun normalizesInitialsDeterministically() {
        val variants = listOf(
            "A.R. Rahman",
            "A. R. Rahman",
            "A.R.Rahman",
            "AR Rahman",
            "A R Rahman",
            "a.r. rahman"
        )
        val keys = variants.map { ArtistNormalizer.toNormalizedKey(it) }.toSet()
        assertEquals(1, keys.size)
        assertEquals("ar rahman", keys.first())

        val spVariants = listOf(
            "S.P. Balasubrahmanyam",
            "S. P. Balasubrahmanyam",
            "SP Balasubrahmanyam"
        )
        assertEquals(1, spVariants.map { ArtistNormalizer.toNormalizedKey(it) }.toSet().size)

        // Preferred display name picks properly punctuated form regardless of input order
        assertEquals(
            "A.R. Rahman",
            ArtistNormalizer.choosePreferredDisplayName("a.r. rahman", "A.R. Rahman")
        )
        assertEquals(
            "A.R. Rahman",
            ArtistNormalizer.choosePreferredDisplayName("AR Rahman", "A.R. Rahman")
        )
        assertEquals(
            "A.R. Rahman",
            ArtistNormalizer.choosePreferredDisplayName("A.R. Rahman", "A. R. Rahman")
        )
    }

    @Test
    fun doesNotOverMergeSimilarDistinctArtists() {
        assertNotEquals(
            ArtistNormalizer.toNormalizedKey("Anirudh"),
            ArtistNormalizer.toNormalizedKey("Anirudh Ravichander")
        )
        assertNotEquals(
            ArtistNormalizer.toNormalizedKey("Arjun"),
            ArtistNormalizer.toNormalizedKey("Arjun Janya")
        )
        assertNotEquals(
            ArtistNormalizer.toNormalizedKey("Karthik"),
            ArtistNormalizer.toNormalizedKey("Karthik Raja")
        )
        assertNotEquals(
            ArtistNormalizer.toNormalizedKey("Rahman"),
            ArtistNormalizer.toNormalizedKey("A.R. Rahman")
        )
        assertNotEquals(
            ArtistNormalizer.toNormalizedKey("will.i.am"),
            ArtistNormalizer.toNormalizedKey("william")
        )
        assertEquals("anderson .paak", ArtistNormalizer.toNormalizedKey("Anderson .Paak"))
    }

    // TEST 07, 08, 09: Protected bands & punctuation-bearing artists
    @Test
    fun preservesProtectedBandAndArtistNames() {
        val protectedNames = listOf(
            "Earth, Wind & Fire",
            "AC/DC",
            "Tyler, The Creator",
            "Guns N' Roses",
            "Simon & Garfunkel",
            "Florence + The Machine",
            "Chase & Status",
            "Above & Beyond",
            "Macklemore & Ryan Lewis",
            "Crosby, Stills & Nash",
            "Panic! At The Disco",
            "The xx",
            "will.i.am",
            "Anderson .Paak"
        )
        protectedNames.forEach { name ->
            val credits = ArtistCreditParser.parse(name)
            assertEquals("Expected single identity for $name", 1, credits.size)
            assertEquals(name, credits[0].displayName)
        }
    }

    @Test
    fun preservesProtectedBandInsideLongerCollaboration() {
        val credits = ArtistCreditParser.parse("Earth, Wind & Fire feat. Another Artist")
        assertEquals(listOf("Earth, Wind & Fire", "Another Artist"), credits.map { it.displayName })
        assertEquals(ArtistCreditRole.FEATURED, credits[1].creditRole)
    }

    // TEST 10: Unknown metadata
    @Test
    fun mapsUnknownMarkersToSingleCanonicalUnknownArtist() {
        listOf(null, "", "   ", "<unknown>", "Unknown Artist", "unknown").forEach { raw ->
            val credits = ArtistCreditParser.parse(raw)
            assertEquals(1, credits.size)
            assertTrue(credits[0].isUnknown)
            assertEquals(ArtistNormalizer.UNKNOWN_ARTIST_DISPLAY_NAME, credits[0].displayName)
            assertEquals(ArtistNormalizer.UNKNOWN_ARTIST_KEY, credits[0].normalizedKey)
        }
    }

    // TEST 11: Valid Artist & <unknown>
    @Test
    fun discardsUnknownPlaceholderAlongsideValidArtist() {
        val credits = ArtistCreditParser.parse("Anirudh Ravichander & <unknown>")
        assertEquals(listOf("Anirudh Ravichander"), credits.map { it.displayName })
    }

    @Test
    fun fallsBackToAlbumArtistOnlyWhenValidAndNotCompilation() {
        val fromAlbum = ArtistCreditParser.parse(rawArtist = "<unknown>", albumArtist = "Ilaiyaraaja")
        assertEquals(listOf("Ilaiyaraaja"), fromAlbum.map { it.displayName })

        val fromCompilation = ArtistCreditParser.parse(rawArtist = "<unknown>", albumArtist = "Various Artists")
        assertTrue(fromCompilation.single().isUnknown)

        val fromOst = ArtistCreditParser.parse(rawArtist = "", albumArtist = "Original Soundtrack")
        assertTrue(fromOst.single().isUnknown)
    }

    @Test
    fun prefersStructuredAndNullSeparatedMetadata() {
        val nullSeparated = ArtistCreditParser.parse("Earth, Wind & Fire\u0000Daft Punk")
        assertEquals(listOf("Earth, Wind & Fire", "Daft Punk"), nullSeparated.map { it.displayName })

        val structured = ArtistCreditParser.parse(
            ArtistCreditInput(
                rawArtist = "Bad/Raw String",
                structuredArtists = listOf("Artist One", "Artist Two"),
                musicBrainzArtistIds = listOf("mbid-1", "mbid-2")
            )
        )
        assertEquals(listOf("Artist One", "Artist Two"), structured.map { it.displayName })
        assertEquals(listOf("mbid-1", "mbid-2"), structured.map { it.musicBrainzId })
    }

    // TEST 28: Mixed multilingual scripts (English, Telugu, Tamil, Hindi, Kannada, Malayalam)
    @Test
    fun preservesMultilingualUnicodeScriptsAndInitials() {
        val telugu = "ఎం. ఎం. కీరవాణి"
        val tamil = "ஏ. ஆர். ரஹ்மான்"
        val hindi = "अरिजीत सिंह"
        val kannada = "ಅರ್ಜುನ್ ಜನ್ಯ"
        val malayalam = "വിദ്യാസാഗർ"

        val mixed = "$telugu, $tamil & $hindi"
        val parsed = ArtistCreditParser.parse(mixed)
        assertEquals(listOf(telugu, tamil, hindi), parsed.map { it.displayName })

        val kannadaParsed = ArtistCreditParser.parse("$kannada & $malayalam")
        assertEquals(listOf(kannada, malayalam), kannadaParsed.map { it.displayName })

        // None of these collapse into each other
        val distinctKeys = listOf(telugu, tamil, hindi, kannada, malayalam)
            .map { ArtistNormalizer.toNormalizedKey(it) }
            .toSet()
        assertEquals(5, distinctKeys.size)

        // Grapheme-safe initials never split surrogates or combining marks
        assertEquals("AR", ArtistNormalizer.extractInitials("A.R. Rahman"))
        assertEquals("EW", ArtistNormalizer.extractInitials("Earth, Wind & Fire"))
        assertEquals("?", ArtistNormalizer.extractInitials("Unknown Artist", isUnknown = true))
        assertTrue(ArtistNormalizer.extractInitials(hindi).isNotEmpty())
        assertTrue(ArtistNormalizer.extractInitials(tamil).isNotEmpty())
    }
}
