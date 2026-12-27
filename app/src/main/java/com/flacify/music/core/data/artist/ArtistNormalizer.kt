package com.flacify.music.core.data.artist

import java.text.BreakIterator
import java.text.Normalizer
import java.util.Locale

/**
 * Deterministic, Unicode-aware artist name normalization and display selection.
 *
 * Keeps a strict separation between:
 * - Display names (NFC-normalized, original casing & meaningful punctuation preserved)
 * - Normalized lookup keys (NFKC, lowercased, space/punctuation/initial canonicalized)
 *
 * Never transliterates non-Latin scripts and never performs aggressive fuzzy matching.
 */
object ArtistNormalizer {

    const val UNKNOWN_ARTIST_KEY = "__flacify_unknown_artist__"
    const val UNKNOWN_ARTIST_DISPLAY_NAME = "Unknown Artist"

    private val UNKNOWN_MARKERS = setOf(
        "",
        "<unknown>",
        "unknown",
        "unknown artist",
        "various",
        "none",
        "n/a",
        "na",
        "null",
        "undefined",
        "untitled artist",
        "no artist"
    )

    private val COMPILATION_LABELS = setOf(
        "various artists",
        "various",
        "original soundtrack",
        "soundtrack",
        "ost",
        "original motion picture soundtrack",
        "compilation",
        "va",
        "v/a",
        "multi artists",
        "multiple artists"
    )

    // Invisible formatting characters safe to remove without breaking Indic/Malayalam ligatures.
    // Intentionally retains U+200C (ZWNJ) and U+200D (ZWJ) for multilingual script correctness.
    private val INVISIBLE_SAFE_TO_STRIP = Regex("""[\uFEFF\u00AD\u200B\u200E\u200F\u202A-\u202E\u2060\u2066-\u2069\uFFFC]""")

    private val WHITESPACE_VARIANTS = Regex("""[\u00A0\u1680\u2000-\u200A\u202F\u205F\u3000\t\r\n]+""")
    private val REPEATED_SPACES = Regex("""\s{2,}""")

    // Single ASCII initial followed by period at start of string or after whitespace.
    // Iterated until fixed-point so "A.R.Rahman" -> "a r.rahman" -> "a r rahman" while "will.i.am" stays intact.
    private val INITIAL_WITH_DOT_REGEX = Regex("""(?<=^|\s)([a-z])\.(?=[a-z]|\s|$)""")
    private val INITIAL_CLUSTER_REGEX = Regex("""(?<=^|\s)([a-z](?:\s+[a-z])+)(?=\s+[a-z]{2,}|\s*$)""")
    private val SURROUNDING_EDGE_PUNCT = Regex("""^[\s,;:\-–—/|]+|[\s,;:\-–—/|]+$""")

    /**
     * Cleans visible display text while preserving original capitalization,
     * meaningful punctuation, and non-Latin Unicode scripts.
     */
    fun cleanDisplayName(raw: String?): String {
        if (raw == null) return ""
        val nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)
        return nfc
            .replace(INVISIBLE_SAFE_TO_STRIP, "")
            .replace(WHITESPACE_VARIANTS, " ")
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .replace('\uFF06', '&')
            .replace('\uFF0C', ',')
            .replace('\uFF1B', ';')
            .replace(REPEATED_SPACES, " ")
            .trim()
    }

    /**
     * Produces a deterministic comparison key for identity resolution and indexing.
     * Returns [UNKNOWN_ARTIST_KEY] for empty/unknown placeholder values.
     */
    fun toNormalizedKey(raw: String?): String {
        val cleaned = cleanDisplayName(raw)
        if (cleaned.isEmpty() || isUnknownMarker(cleaned)) {
            return UNKNOWN_ARTIST_KEY
        }

        val nfkc = Normalizer.normalize(cleaned, Normalizer.Form.NFKC)
            .replace(INVISIBLE_SAFE_TO_STRIP, "")
            .replace(WHITESPACE_VARIANTS, " ")
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .replace('\u2013', '-')
            .replace('\u2014', '-')
            .replace(SURROUNDING_EDGE_PUNCT, "")
            .replace(REPEATED_SPACES, " ")
            .trim()
            .lowercase(Locale.ROOT)

        if (nfkc.isEmpty() || isUnknownMarker(nfkc)) {
            return UNKNOWN_ARTIST_KEY
        }

        // Canonicalize ASCII initial clusters (e.g. "A.R. Rahman" / "A. R. Rahman" / "AR Rahman" -> "ar rahman").
        // Only operates on ASCII single letters so regional Unicode scripts remain completely untouched.
        val expandedInitials = expandInitials(nfkc)
        val collapsedInitials = INITIAL_CLUSTER_REGEX.replace(expandedInitials) { match ->
            match.value.replace(" ", "")
        }

        val finalKey = collapsedInitials
            .replace(REPEATED_SPACES, " ")
            .trim()

        return if (finalKey.isEmpty() || isUnknownMarker(finalKey)) UNKNOWN_ARTIST_KEY else finalKey
    }

    private fun expandInitials(input: String): String {
        var current = input
        repeat(4) {
            val next = INITIAL_WITH_DOT_REGEX.replace(current) { match ->
                "${match.groupValues[1]} "
            }
            if (next == current) return current
            current = next
        }
        return current
    }

    /**
     * Returns true when [raw] represents missing/placeholder artist metadata
     * such as `<unknown>`, `Unknown Artist`, empty strings, or MediaStore sentinels.
     */
    fun isUnknownMarker(raw: String?): Boolean {
        if (raw == null) return true
        val cleaned = cleanDisplayName(raw).lowercase(Locale.ROOT)
        if (cleaned.isEmpty()) return true
        if (cleaned in UNKNOWN_MARKERS) return true
        return cleaned.startsWith("<unknown") && cleaned.endsWith(">")
    }

    /**
     * Returns true for generic compilation labels that should not be attributed
     * as individual performers during album-artist fallback.
     */
    fun isCompilationLabel(raw: String?): Boolean {
        if (raw == null) return false
        val cleaned = cleanDisplayName(raw).lowercase(Locale.ROOT)
        return cleaned in COMPILATION_LABELS
    }

    /**
     * Deterministically selects the preferred visible display spelling between two
     * representations that resolve to the same artist identity.
     *
     * Prefers:
     * 1. Verified dotted initials spelling (e.g. "A.R. Rahman" over "AR Rahman" or "A. R. Rahman")
     * 2. Mixed/Title capitalization over all-lowercase or ALL-CAPS
     * 3. Compact dotted initials over spaced initials
     * 4. Lexicographic stability on ties so repeated rescans never oscillate
     */
    fun choosePreferredDisplayName(existing: String, candidate: String): String {
        val cleanExisting = cleanDisplayName(existing)
        val cleanCandidate = cleanDisplayName(candidate)
        if (cleanExisting.isEmpty()) return cleanCandidate
        if (cleanCandidate.isEmpty()) return cleanExisting
        if (cleanExisting == cleanCandidate) return cleanExisting

        if (isUnknownMarker(cleanExisting) && !isUnknownMarker(cleanCandidate)) return cleanCandidate
        if (isUnknownMarker(cleanCandidate)) return cleanExisting

        val existingScore = displayNameQualityScore(cleanExisting)
        val candidateScore = displayNameQualityScore(cleanCandidate)
        return when {
            candidateScore > existingScore -> cleanCandidate
            existingScore > candidateScore -> cleanExisting
            else -> minOf(cleanExisting, cleanCandidate)
        }
    }

    private fun displayNameQualityScore(name: String): Int {
        var score = 0
        val hasUpper = name.any { it.isUpperCase() }
        val hasLower = name.any { it.isLowerCase() }
        val isAsciiLetters = name.any { it in 'A'..'Z' || it in 'a'..'z' }

        if (isAsciiLetters) {
            if (hasUpper && hasLower) score += 20 // Mixed case preferred over lower or ALL CAPS
            else if (hasUpper) score += 8
        } else {
            score += 20 // Non-Latin scripts have no case distinction
        }

        // Strongly prefer compact dotted initials like "A.R. Rahman" / "S.P. Balasubrahmanyam"
        val compactDottedInitials = Regex("""^(?:[A-Z]\.){2,}\s+\S+""")
        val spacedDottedInitials = Regex("""^(?:[A-Z]\.\s+){2,}\S+""")
        val singleDottedInitial = Regex("""^[A-Z]\.\s+\S+""")
        when {
            compactDottedInitials.containsMatchIn(name) -> score += 15
            spacedDottedInitials.containsMatchIn(name) -> score += 10
            singleDottedInitial.containsMatchIn(name) -> score += 8
        }

        // Prefer names without leading/trailing noise punctuation
        if (name.first().isLetterOrDigit() && name.last().isLetterOrDigit()) score += 2
        return score
    }

    /**
     * Extracts 1 or 2 Unicode grapheme-cluster-safe initials for the square placeholder.
     * Supports English, Telugu, Tamil, Hindi, Kannada, Malayalam, and other scripts.
     */
    fun extractInitials(displayName: String, isUnknown: Boolean = false): String {
        if (isUnknown || isUnknownMarker(displayName)) return "?"
        val cleaned = cleanDisplayName(displayName)
        if (cleaned.isEmpty()) return "?"

        val words = cleaned
            .split(Regex("""[\s&,/]+"""))
            .map { it.trim().trimStart('\'', '"', '(', '[', '.') }
            .filter { it.isNotEmpty() && !it.equals("the", ignoreCase = true) }

        val effectiveWords = if (words.isNotEmpty()) words else listOf(cleaned)
        return if (effectiveWords.size >= 2) {
            val first = firstGrapheme(effectiveWords[0])
            val second = firstGrapheme(effectiveWords[1])
            (first + second).uppercase(Locale.ROOT)
        } else {
            firstGrapheme(effectiveWords[0]).uppercase(Locale.ROOT)
        }
    }

    private fun firstGrapheme(word: String): String {
        val iterator = BreakIterator.getCharacterInstance(Locale.ROOT)
        iterator.setText(word)
        val end = iterator.next()
        return if (end == BreakIterator.DONE || end <= 0) word.take(1) else word.substring(0, end)
    }
}
