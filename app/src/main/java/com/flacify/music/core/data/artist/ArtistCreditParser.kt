package com.flacify.music.core.data.artist

/**
 * Role of an individual artist credit within a single song.
 */
object ArtistCreditRole {
    const val PRIMARY = "primary"
    const val FEATURED = "featured"
}

/**
 * A single parsed, deduplicated artist credit belonging to a track.
 */
data class ParsedArtistCredit(
    val displayName: String,
    val normalizedKey: String,
    val creditOrder: Int,
    val creditRole: String = ArtistCreditRole.PRIMARY,
    val isUnknown: Boolean = false,
    val musicBrainzId: String? = null
)

/**
 * Structured metadata input for [ArtistCreditParser].
 * Prefers structured multi-value tags and embedded MusicBrainz IDs over heuristic parsing.
 */
data class ArtistCreditInput(
    val rawArtist: String?,
    val structuredArtists: List<String> = emptyList(),
    val albumArtist: String? = null,
    val musicBrainzArtistIds: List<String> = emptyList()
)

/**
 * Conservative, multilingual music metadata parser that extracts individual artist
 * identities from collaboration strings without splitting protected band/artist names.
 */
object ArtistCreditParser {

    /**
     * Curated protected artist and band identities containing punctuation that
     * resembles collaboration separators (`&`, `,`, `+`, `/`, `.`, `!`, `the xx`, etc.).
     *
     * Matched longest-first with case-insensitive word boundaries so protected groups
     * stay intact even inside longer collaboration credits such as
     * "Earth, Wind & Fire feat. Another Artist".
     */
    val DEFAULT_PROTECTED_ARTISTS: List<String> = listOf(
        "Crosby, Stills, Nash & Young",
        "Edward Sharpe & The Magnetic Zeros",
        "Emerson, Lake & Palmer",
        "Crosby, Stills & Nash",
        "Earth, Wind & Fire",
        "Florence + The Machine",
        "Macklemore & Ryan Lewis",
        "Tom Petty and the Heartbreakers",
        "Patti LaBelle and the Bluebelles",
        "Me First and the Gimme Gimmes",
        "Bob Marley & The Wailers",
        "Nick Cave & The Bad Seeds",
        "Gladys Knight & the Pips",
        "Selena Gomez & The Scene",
        "Sly & The Family Stone",
        "The Mamas & the Papas",
        "Hootie & the Blowfish",
        "Siouxsie and the Banshees",
        "Echo & the Bunnymen",
        "Daryl Hall & John Oates",
        "Huey Lewis & The News",
        "Marina and the Diamonds",
        "Marky Mark and the Funky Bunch",
        "Angus & Julia Stone",
        "Blood, Sweat & Tears",
        "Captain & Tennille",
        "Ike & Tina Turner",
        "Mike + The Mechanics",
        "Panic! At The Disco",
        "Peter, Paul and Mary",
        "Simon & Garfunkel",
        "Tyler, The Creator",
        "Ashford & Simpson",
        "Brooks & Dunn",
        "Chase & Status",
        "Above & Beyond",
        "Kool & The Gang",
        "Mumford & Sons",
        "Tegan and Sara",
        "Hall & Oates",
        "Guns N' Roses",
        "Iron & Wine",
        "Sonny & Cher",
        "Sam & Dave",
        "Penn & Teller",
        "Anderson .Paak",
        "Shankar-Ehsaan-Loy",
        "Vishal & Shekhar",
        "Salim-Sulaiman",
        "Salim–Sulaiman",
        "Laxmikant-Pyarelal",
        "Nadeem-Shravan",
        "Kalyanji-Anandji",
        "Sachin-Jigar",
        "Sajid-Wajid",
        "Jatin-Lalit",
        "Ajay-Atul",
        "AC/DC",
        "The xx",
        "will.i.am",
        "N.W.A",
        "M.I.A.",
        "B.B. King",
        "J.J. Cale"
    ).sortedByDescending { it.length }

    private val PLACEHOLDER_OPEN = '\uE000'
    private val PLACEHOLDER_CLOSE = '\uE001'

    // Parenthetical/bracketed collaboration clauses, e.g. "Arijit Singh (feat. Shreya Ghoshal)"
    private val PAREN_FEAT_REGEX = Regex(
        """[\(\[]\s*(?:feat\.?|featuring|ft\.?|with)\s+([^\)\]]+?)\s*[\)\]]""",
        RegexOption.IGNORE_CASE
    )

    // Inline collaboration keyword separators requiring word boundaries
    private val KEYWORD_SEPARATOR_REGEX = Regex(
        """(?<=[^\s])\s+(?:feat\.?|featuring|ft\.?|with|vs\.?)\s+(?=[^\s])|(?<=\s)(?:feat\.?|featuring|ft\.?|with|vs\.?)(?=\s)""",
        RegexOption.IGNORE_CASE
    )

    // Leading keyword inside a split clause (e.g. after comma: "A, feat. B")
    private val LEADING_KEYWORD_REGEX = Regex(
        """^(?:feat\.?|featuring|ft\.?|with|vs\.?)\s+""",
        RegexOption.IGNORE_CASE
    )

    // Punctuation separators: semicolon, ampersand, comma, Unicode multiplication sign (×)
    private val PUNCT_SEPARATOR_REGEX = Regex("""\s*[;&,×]\s*""")

    // Letter "x" / "X" ONLY when surrounded by whitespace and flanked by real tokens
    // Never splits "The xx", "Alex", "Max", "Xscape", or "X Ambassadors".
    private val COLLAB_X_REGEX = Regex("""\s+[xX]\s+""")

    // Safe cleanup of trailing dangling punctuation on a parsed token
    private val EDGE_CLEANUP_REGEX = Regex("""^[\s,;:\u0000&×]+|[\s,;:\u0000&×]+$""")

    private val PROTECTED_REGEX_CACHE: List<Pair<String, Regex>> =
        DEFAULT_PROTECTED_ARTISTS.map { canonical ->
            canonical to Regex(
                """(?<![\p{L}\p{N}])${Regex.escape(canonical)}(?![\p{L}\p{N}])""",
                RegexOption.IGNORE_CASE
            )
        }

    /**
     * Convenience overload for simple raw artist + optional album artist inputs.
     */
    fun parse(
        rawArtist: String?,
        albumArtist: String? = null,
        extraProtectedArtists: List<String> = emptyList()
    ): List<ParsedArtistCredit> = parse(
        ArtistCreditInput(
            rawArtist = rawArtist,
            albumArtist = albumArtist
        ),
        extraProtectedArtists = extraProtectedArtists
    )

    /**
     * Parses [input] into an ordered, deduplicated list of [ParsedArtistCredit].
     * Always returns at least one entry (falling back to Unknown Artist when no valid
     * artist metadata is available).
     */
    fun parse(
        input: ArtistCreditInput,
        extraProtectedArtists: List<String> = emptyList()
    ): List<ParsedArtistCredit> {
        val protectedEntries = buildProtectedMatchers(extraProtectedArtists)

        // 1. Prefer structured multi-value tags when present (e.g. Vorbis multi-ARTIST or ID3v2.4 null-separated)
        val structuredCandidates = input.structuredArtists
            .flatMap { it.split('\u0000') }
            .map { ArtistNormalizer.cleanDisplayName(it) }
            .filter { it.isNotEmpty() && !ArtistNormalizer.isUnknownMarker(it) }

        val rawCandidates: List<Pair<String, String>> = when {
            structuredCandidates.isNotEmpty() -> {
                // If a single structured entry still holds an unparsed collaboration string, parse it safely;
                // otherwise trust each structured element directly without heuristic over-splitting.
                if (structuredCandidates.size == 1) {
                    parseSingleRawString(structuredCandidates.first(), protectedEntries)
                } else {
                    structuredCandidates.map { it to ArtistCreditRole.PRIMARY }
                }
            }
            else -> {
                val raw = input.rawArtist.orEmpty()
                val nullSplit = raw.split('\u0000')
                    .map { ArtistNormalizer.cleanDisplayName(it) }
                    .filter { it.isNotEmpty() }

                when {
                    nullSplit.size > 1 -> {
                        nullSplit
                            .filter { !ArtistNormalizer.isUnknownMarker(it) }
                            .map { it to ArtistCreditRole.PRIMARY }
                    }
                    nullSplit.size == 1 && !ArtistNormalizer.isUnknownMarker(nullSplit.first()) -> {
                        parseSingleRawString(nullSplit.first(), protectedEntries)
                    }
                    else -> emptyList()
                }
            }
        }

        val validCredits = deduplicateAndFilter(rawCandidates, input.musicBrainzArtistIds)
        if (validCredits.isNotEmpty()) {
            return validCredits
        }

        // 2. Fallback to album artist only if track artist was missing/unknown and album artist is not a compilation label
        val cleanAlbumArtist = ArtistNormalizer.cleanDisplayName(input.albumArtist)
        if (cleanAlbumArtist.isNotEmpty() &&
            !ArtistNormalizer.isUnknownMarker(cleanAlbumArtist) &&
            !ArtistNormalizer.isCompilationLabel(cleanAlbumArtist)
        ) {
            val albumCredits = deduplicateAndFilter(
                parseSingleRawString(cleanAlbumArtist, protectedEntries),
                emptyList()
            )
            if (albumCredits.isNotEmpty()) {
                return albumCredits
            }
        }

        // 3. Canonical localized Unknown Artist fallback
        return listOf(
            ParsedArtistCredit(
                displayName = ArtistNormalizer.UNKNOWN_ARTIST_DISPLAY_NAME,
                normalizedKey = ArtistNormalizer.UNKNOWN_ARTIST_KEY,
                creditOrder = 0,
                creditRole = ArtistCreditRole.PRIMARY,
                isUnknown = true
            )
        )
    }

    private fun buildProtectedMatchers(extraProtectedArtists: List<String>): List<Pair<String, Regex>> {
        if (extraProtectedArtists.isEmpty()) return PROTECTED_REGEX_CACHE
        val extras = extraProtectedArtists
            .map { ArtistNormalizer.cleanDisplayName(it) }
            .filter { it.isNotEmpty() }
            .sortedByDescending { it.length }
            .map { canonical ->
                canonical to Regex(
                    """(?<![\p{L}\p{N}])${Regex.escape(canonical)}(?![\p{L}\p{N}])""",
                    RegexOption.IGNORE_CASE
                )
            }
        return (extras + PROTECTED_REGEX_CACHE).sortedByDescending { it.first.length }
    }

    private fun parseSingleRawString(
        raw: String,
        protectedMatchers: List<Pair<String, Regex>>
    ): List<Pair<String, String>> {
        val cleaned = ArtistNormalizer.cleanDisplayName(raw)
        if (cleaned.isEmpty() || ArtistNormalizer.isUnknownMarker(cleaned)) return emptyList()

        // Step A: Protect known band/artist names with unique opaque sentinel tokens
        val protectedTokens = mutableListOf<String>()
        var working = cleaned
        for ((canonical, regex) in protectedMatchers) {
            if (regex.containsMatchIn(working)) {
                working = regex.replace(working) {
                    val token = "${PLACEHOLDER_OPEN}${protectedTokens.size}${PLACEHOLDER_CLOSE}"
                    protectedTokens.add(canonical)
                    token
                }
            }
        }

        // If the entire string is a single protected artist, return immediately
        if (protectedTokens.size == 1 &&
            working.trim() == "${PLACEHOLDER_OPEN}0${PLACEHOLDER_CLOSE}"
        ) {
            return listOf(protectedTokens[0] to ArtistCreditRole.PRIMARY)
        }

        // Step B: Extract parenthetical/bracketed featured credits first (e.g. "A (feat. B & C)")
        val featuredSegments = mutableListOf<String>()
        working = PAREN_FEAT_REGEX.replace(working) { match ->
            val inner = match.groupValues[1].trim()
            if (inner.isNotEmpty()) featuredSegments.add(inner)
            " "
        }

        val results = mutableListOf<Pair<String, String>>()

        // Step C: Split primary portion by keyword separators first to track featured role cleanly
        val keywordSegments = splitByFeaturingKeywords(working)
        for ((segment, role) in keywordSegments) {
            splitByPunctuationAndCollabX(segment).forEach { part ->
                val restored = restoreProtectedTokens(part, protectedTokens)
                if (restored.isNotEmpty()) {
                    results.add(restored to role)
                }
            }
        }

        // Step D: Parse extracted parenthetical featured clauses
        for (feat in featuredSegments) {
            val featParts = splitByFeaturingKeywords(feat)
            for ((segment, _) in featParts) {
                splitByPunctuationAndCollabX(segment).forEach { part ->
                    val restored = restoreProtectedTokens(part, protectedTokens)
                    if (restored.isNotEmpty()) {
                        results.add(restored to ArtistCreditRole.FEATURED)
                    }
                }
            }
        }

        return results
    }

    private fun splitByFeaturingKeywords(input: String): List<Pair<String, String>> {
        val matches = KEYWORD_SEPARATOR_REGEX.findAll(input).toList()
        if (matches.isEmpty()) {
            return listOf(input.trim() to ArtistCreditRole.PRIMARY)
        }
        val segments = mutableListOf<Pair<String, String>>()
        var cursor = 0
        var nextRole = ArtistCreditRole.PRIMARY
        for (match in matches) {
            val piece = input.substring(cursor, match.range.first).trim()
            if (piece.isNotEmpty()) {
                segments.add(piece to nextRole)
            }
            nextRole = ArtistCreditRole.FEATURED
            cursor = match.range.last + 1
        }
        val tail = input.substring(cursor).trim()
        if (tail.isNotEmpty()) {
            segments.add(tail to nextRole)
        }
        return segments
    }

    private fun splitByPunctuationAndCollabX(input: String): List<String> {
        val punctParts = input.split(PUNCT_SEPARATOR_REGEX)
        val out = mutableListOf<String>()
        for (part in punctParts) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            val xParts = splitOnCollabX(trimmed)
            for (xp in xParts) {
                val cleaned = xp
                    .replace(LEADING_KEYWORD_REGEX, "")
                    .replace(EDGE_CLEANUP_REGEX, "")
                    .trim()
                if (cleaned.isNotEmpty()) {
                    out.add(cleaned)
                }
            }
        }
        return out
    }

    /**
     * Splits on ` x ` / ` X ` only when both sides look like real artist names
     * (at least 2 chars or a protected placeholder token).
     */
    private fun splitOnCollabX(input: String): List<String> {
        val matches = COLLAB_X_REGEX.findAll(input).toList()
        if (matches.isEmpty()) return listOf(input)

        val segments = mutableListOf<String>()
        var cursor = 0
        for (match in matches) {
            val left = input.substring(cursor, match.range.first).trim()
            val right = input.substring(match.range.last + 1).trim()
            if (looksLikeArtistFragment(left) && looksLikeArtistFragment(right)) {
                segments.add(left)
                cursor = match.range.last + 1
            }
        }
        segments.add(input.substring(cursor).trim())
        return segments
    }

    private fun looksLikeArtistFragment(text: String): Boolean {
        if (text.isEmpty()) return false
        if (text.contains(PLACEHOLDER_OPEN)) return true
        return text.length >= 2 && text.any { it.isLetterOrDigit() }
    }

    private fun restoreProtectedTokens(text: String, protectedTokens: List<String>): String {
        if (protectedTokens.isEmpty() || !text.contains(PLACEHOLDER_OPEN)) {
            return ArtistNormalizer.cleanDisplayName(text)
        }
        val restored = Regex("""$PLACEHOLDER_OPEN(\d+)$PLACEHOLDER_CLOSE""").replace(text) { match ->
            val index = match.groupValues[1].toIntOrNull()
            if (index != null && index in protectedTokens.indices) protectedTokens[index] else ""
        }
        return ArtistNormalizer.cleanDisplayName(restored)
    }

    private fun deduplicateAndFilter(
        rawCandidates: List<Pair<String, String>>,
        musicBrainzIds: List<String>
    ): List<ParsedArtistCredit> {
        val validIds = musicBrainzIds.map { it.trim() }.filter { it.isNotEmpty() }
        val seenKeys = linkedSetOf<String>()
        val result = mutableListOf<ParsedArtistCredit>()
        val assignMbidByIndex = validIds.size == rawCandidates.size

        rawCandidates.forEachIndexed { index, (displayRaw, role) ->
            val cleaned = ArtistNormalizer.cleanDisplayName(displayRaw)
            if (cleaned.isEmpty() || ArtistNormalizer.isUnknownMarker(cleaned)) return@forEachIndexed

            val key = ArtistNormalizer.toNormalizedKey(cleaned)
            if (key == ArtistNormalizer.UNKNOWN_ARTIST_KEY) return@forEachIndexed

            val mbid = if (assignMbidByIndex) validIds[index] else null
            // Allow distinct homonyms ONLY when backed by different verified MusicBrainz IDs
            val dedupKey = if (mbid != null) "$key|$mbid" else key
            if (!seenKeys.add(dedupKey)) return@forEachIndexed

            result.add(
                ParsedArtistCredit(
                    displayName = cleaned,
                    normalizedKey = key,
                    creditOrder = result.size,
                    creditRole = role,
                    isUnknown = false,
                    musicBrainzId = mbid
                )
            )
        }
        return result
    }
}
