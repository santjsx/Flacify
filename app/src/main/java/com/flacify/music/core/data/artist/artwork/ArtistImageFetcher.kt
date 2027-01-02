package com.flacify.music.core.data.artist.artwork

import com.flacify.music.BuildConfig
import com.flacify.music.core.data.artist.ArtistNormalizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

/**
 * Outcome of an online artist artwork lookup.
 */
sealed interface ArtistArtworkFetchResult {
    data class Found(
        val imageBytes: ByteArray,
        val contentType: String,
        val musicBrainzId: String?,
        val wikidataId: String?,
        val source: String,
        val author: String?,
        val license: String?,
        val licenseUrl: String?,
        val pageUrl: String?,
        val attribution: String?
    ) : ArtistArtworkFetchResult

    /** Confirmed no unambiguous portrait or compatible license exists. Cache negatively (7-14d). */
    data class NotFound(val reason: String) : ArtistArtworkFetchResult

    /** Rate-limited by upstream API. Honor [retryAfterMs] without marking as missing. */
    data class RateLimited(val retryAfterMs: Long) : ArtistArtworkFetchResult

    /** Transient network/server failure. Retry with bounded backoff; never cache as permanent missing. */
    data class TransientError(val message: String, val httpCode: Int? = null) : ArtistArtworkFetchResult
}

interface ArtistImageFetcher {
    suspend fun fetchArtistImage(
        artistName: String,
        existingMusicBrainzId: String?,
        existingWikidataId: String?,
        targetWidthPx: Int = 512
    ): ArtistArtworkFetchResult
}

/**
 * Official API client for MusicBrainz -> Wikidata (P18) -> Wikimedia Commons.
 *
 * Compliance & accuracy safeguards:
 * - Meaningful User-Agent including app version and project URL.
 * - Strict global MusicBrainz rate limit (<= 1 request / second across the entire app).
 * - Honors HTTP 429 / 503 and Retry-After headers with bounded exponential backoff + jitter.
 * - Conservative matching: requires high confidence and rejects ambiguous multi-candidate results.
 * - Verifies Wikimedia license metadata before accepting any image.
 * - Never sends audio files, local paths, playlists, or Unknown Artist.
 */
@Singleton
class MusicBrainzWikimediaFetcher @Inject constructor() : ArtistImageFetcher {

    private val musicBrainzMutex = Mutex()
    @Volatile private var lastMusicBrainzCallMs = 0L

    private val userAgent = "Flacify/${BuildConfig.VERSION_NAME} ( https://github.com/santhoshh-r/Flacify )"

    override suspend fun fetchArtistImage(
        artistName: String,
        existingMusicBrainzId: String?,
        existingWikidataId: String?,
        targetWidthPx: Int
    ): ArtistArtworkFetchResult {
        if (ArtistNormalizer.isUnknownMarker(artistName)) {
            return ArtistArtworkFetchResult.NotFound("unknown_artist")
        }

        val canonicalName = ArtistNormalizer.cleanDisplayName(artistName)
        val normalizedTarget = ArtistNormalizer.toNormalizedKey(canonicalName)
        var resolvedMbid = existingMusicBrainzId?.takeIf { it.isNotBlank() }
        var resolvedWikidataId = existingWikidataId?.takeIf { it.isNotBlank() }

        // Step 1: Resolve Wikidata QID via MusicBrainz (preferred), falling back conservatively
        // to Wikidata entity search if MusicBrainz is unavailable/rate-limited (e.g. HTTP 503/429).
        var mbFailure: ArtistArtworkFetchResult? = null
        if (resolvedWikidataId == null) {
            if (resolvedMbid == null) {
                when (val searchResult = searchMusicBrainzArtist(canonicalName, normalizedTarget)) {
                    is MbLookupResult.FoundId -> resolvedMbid = searchResult.id
                    is MbLookupResult.NotFound -> {
                        if (searchResult.reason == "ambiguous_artist") {
                            return ArtistArtworkFetchResult.NotFound(searchResult.reason)
                        }
                        mbFailure = ArtistArtworkFetchResult.NotFound(searchResult.reason)
                    }
                    is MbLookupResult.RateLimited -> {
                        mbFailure = ArtistArtworkFetchResult.RateLimited(searchResult.retryAfterMs)
                    }
                    is MbLookupResult.Error -> {
                        mbFailure = ArtistArtworkFetchResult.TransientError(searchResult.message, searchResult.code)
                    }
                }
            }

            if (resolvedMbid != null) {
                when (val relResult = fetchWikidataIdFromMusicBrainz(resolvedMbid)) {
                    is MbLookupResult.FoundId -> resolvedWikidataId = relResult.id
                    is MbLookupResult.NotFound -> mbFailure = ArtistArtworkFetchResult.NotFound(relResult.reason)
                    is MbLookupResult.RateLimited -> mbFailure = ArtistArtworkFetchResult.RateLimited(relResult.retryAfterMs)
                    is MbLookupResult.Error -> mbFailure = ArtistArtworkFetchResult.TransientError(relResult.message, relResult.code)
                }
            }

            // Conservative Wikidata fallback when MusicBrainz is temporarily down or lacked a link
            if (resolvedWikidataId == null) {
                when (val wdSearch = searchWikidataMusicArtist(canonicalName, normalizedTarget)) {
                    is MbLookupResult.FoundId -> resolvedWikidataId = wdSearch.id
                    is MbLookupResult.NotFound -> {
                        return mbFailure ?: ArtistArtworkFetchResult.NotFound(wdSearch.reason)
                    }
                    is MbLookupResult.RateLimited -> {
                        return ArtistArtworkFetchResult.RateLimited(wdSearch.retryAfterMs)
                    }
                    is MbLookupResult.Error -> {
                        return mbFailure ?: ArtistArtworkFetchResult.TransientError(wdSearch.message, wdSearch.code)
                    }
                }
            }
        }

        // Step 2: Resolve P18 image filename from Wikidata entity JSON
        val fileName = when (val wdResult = fetchWikidataImageFilename(resolvedWikidataId)) {
            is MbLookupResult.FoundId -> wdResult.id
            is MbLookupResult.NotFound -> return ArtistArtworkFetchResult.NotFound(wdResult.reason)
            is MbLookupResult.RateLimited -> return ArtistArtworkFetchResult.RateLimited(wdResult.retryAfterMs)
            is MbLookupResult.Error -> return ArtistArtworkFetchResult.TransientError(wdResult.message, wdResult.code)
        }

        // Step 3: Fetch thumbnail URL & license metadata from Wikimedia Commons
        val commonsInfo = when (val infoResult = fetchCommonsImageInfo(fileName, targetWidthPx.coerceIn(160, 768))) {
            is CommonsInfoResult.Success -> infoResult
            is CommonsInfoResult.NotFound -> return ArtistArtworkFetchResult.NotFound(infoResult.reason)
            is CommonsInfoResult.RateLimited -> return ArtistArtworkFetchResult.RateLimited(infoResult.retryAfterMs)
            is CommonsInfoResult.Error -> return ArtistArtworkFetchResult.TransientError(infoResult.message, infoResult.code)
        }

        // Require verified license name before accepting any third-party photograph
        if (commonsInfo.license.isNullOrBlank()) {
            return ArtistArtworkFetchResult.NotFound("missing_license_metadata")
        }

        // Step 4: Download & validate image bytes
        return downloadImage(
            imageUrl = commonsInfo.thumbUrl,
            musicBrainzId = resolvedMbid,
            wikidataId = resolvedWikidataId,
            commonsInfo = commonsInfo
        )
    }

    private suspend fun searchMusicBrainzArtist(
        canonicalName: String,
        normalizedTarget: String
    ): MbLookupResult {
        val encoded = URLEncoder.encode("""artist:"$canonicalName"""", Charsets.UTF_8.name())
        val url = "https://musicbrainz.org/ws/2/artist/?query=$encoded&fmt=json&limit=5"
        val response = executeMusicBrainzGet(url)
        return when (response) {
            is HttpOutcome.Ok -> parseBestMusicBrainzArtistId(response.body, normalizedTarget)
            is HttpOutcome.NotFound -> MbLookupResult.NotFound("mb_not_found")
            is HttpOutcome.RateLimited -> MbLookupResult.RateLimited(response.retryAfterMs)
            is HttpOutcome.Error -> MbLookupResult.Error(response.message, response.httpCode)
        }
    }

    private suspend fun fetchWikidataIdFromMusicBrainz(mbid: String): MbLookupResult {
        val encoded = URLEncoder.encode(mbid, Charsets.UTF_8.name())
        val url = "https://musicbrainz.org/ws/2/artist/$encoded?inc=url-rels&fmt=json"
        return when (val response = executeMusicBrainzGet(url)) {
            is HttpOutcome.Ok -> parseWikidataIdFromMbRelations(response.body)
            is HttpOutcome.NotFound -> MbLookupResult.NotFound("mb_artist_not_found")
            is HttpOutcome.RateLimited -> MbLookupResult.RateLimited(response.retryAfterMs)
            is HttpOutcome.Error -> MbLookupResult.Error(response.message, response.httpCode)
        }
    }

    private fun fetchWikidataImageFilename(wikidataId: String): MbLookupResult {
        val safeId = wikidataId.trim().uppercase()
        if (!Regex("""^Q\d+$""").matches(safeId)) {
            return MbLookupResult.NotFound("invalid_wikidata_id")
        }
        val url = "https://www.wikidata.org/w/api.php?action=wbgetclaims&entity=$safeId&property=P18&format=json"
        return when (val response = executeGet(url)) {
            is HttpOutcome.Ok -> parseWikidataP18(response.body)
            is HttpOutcome.NotFound -> MbLookupResult.NotFound("wikidata_not_found")
            is HttpOutcome.RateLimited -> MbLookupResult.RateLimited(response.retryAfterMs)
            is HttpOutcome.Error -> MbLookupResult.Error(response.message, response.httpCode)
        }
    }

    private fun searchWikidataMusicArtist(
        canonicalName: String,
        normalizedTarget: String
    ): MbLookupResult {
        val encoded = URLEncoder.encode(canonicalName, Charsets.UTF_8.name())
        val url = "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=$encoded&language=en&format=json&limit=5"
        return when (val response = executeGet(url)) {
            is HttpOutcome.Ok -> parseBestWikidataArtistId(response.body, normalizedTarget)
            is HttpOutcome.NotFound -> MbLookupResult.NotFound("wd_not_found")
            is HttpOutcome.RateLimited -> MbLookupResult.RateLimited(response.retryAfterMs)
            is HttpOutcome.Error -> MbLookupResult.Error(response.message, response.httpCode)
        }
    }

    private suspend fun fetchCommonsImageInfo(
        fileName: String,
        widthPx: Int
    ): CommonsInfoResult {
        val titleParam = URLEncoder.encode("File:$fileName", Charsets.UTF_8.name())
        val url = "https://commons.wikimedia.org/w/api.php?action=query&titles=$titleParam" +
            "&prop=imageinfo&iiprop=url|mime|size|extmetadata&iiurlwidth=$widthPx&format=json"
        return when (val response = executeGet(url)) {
            is HttpOutcome.Ok -> parseCommonsImageInfo(response.body)
            is HttpOutcome.NotFound -> CommonsInfoResult.NotFound("commons_not_found")
            is HttpOutcome.RateLimited -> CommonsInfoResult.RateLimited(response.retryAfterMs)
            is HttpOutcome.Error -> CommonsInfoResult.Error(response.message, response.httpCode)
        }
    }

    private fun downloadImage(
        imageUrl: String,
        musicBrainzId: String?,
        wikidataId: String?,
        commonsInfo: CommonsInfoResult.Success
    ): ArtistArtworkFetchResult {
        if (!imageUrl.startsWith("https://")) {
            return ArtistArtworkFetchResult.NotFound("non_https_image_url")
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", userAgent)
                instanceFollowRedirects = true
            }
            val code = conn.responseCode
            when {
                code == 429 || code == 503 -> {
                    ArtistArtworkFetchResult.RateLimited(parseRetryAfterMs(conn.getHeaderField("Retry-After")))
                }
                code == HttpURLConnection.HTTP_NOT_FOUND -> {
                    ArtistArtworkFetchResult.NotFound("image_http_404")
                }
                code !in 200..299 -> {
                    ArtistArtworkFetchResult.TransientError("Image HTTP $code", code)
                }
                else -> {
                    val mime = conn.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
                    if (!mime.startsWith("image/") || mime == "image/svg+xml" || mime == "image/gif") {
                        return ArtistArtworkFetchResult.NotFound("unsupported_mime_$mime")
                    }
                    val bytes = readBounded(conn.inputStream, MAX_IMAGE_BYTES)
                        ?: return ArtistArtworkFetchResult.TransientError("Image exceeded size limit")
                    if (bytes.size < 256) {
                        return ArtistArtworkFetchResult.TransientError("Image payload too small")
                    }
                    ArtistArtworkFetchResult.Found(
                        imageBytes = bytes,
                        contentType = mime,
                        musicBrainzId = musicBrainzId,
                        wikidataId = wikidataId,
                        source = "wikimedia",
                        author = commonsInfo.author,
                        license = commonsInfo.license,
                        licenseUrl = commonsInfo.licenseUrl,
                        pageUrl = commonsInfo.pageUrl,
                        attribution = commonsInfo.attribution
                    )
                }
            }
        } catch (e: IOException) {
            ArtistArtworkFetchResult.TransientError(e.message ?: "Network error")
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun executeMusicBrainzGet(url: String): HttpOutcome {
        return musicBrainzMutex.withLock {
            val now = System.currentTimeMillis()
            val elapsed = now - lastMusicBrainzCallMs
            if (elapsed < MUSICBRAINZ_MIN_INTERVAL_MS) {
                val jitter = Random.nextLong(50L, 180L)
                delay((MUSICBRAINZ_MIN_INTERVAL_MS - elapsed) + jitter)
            }
            val result = executeGet(url)
            lastMusicBrainzCallMs = System.currentTimeMillis()
            result
        }
    }

    private fun executeGet(url: String): HttpOutcome {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            when {
                code in 200..299 -> {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    HttpOutcome.Ok(body)
                }
                code == HttpURLConnection.HTTP_NOT_FOUND -> HttpOutcome.NotFound
                code == 429 || code == 503 -> {
                    HttpOutcome.RateLimited(parseRetryAfterMs(conn.getHeaderField("Retry-After")))
                }
                else -> HttpOutcome.Error("HTTP $code", code)
            }
        } catch (e: IOException) {
            HttpOutcome.Error(e.message ?: "Network error", null)
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseRetryAfterMs(header: String?): Long {
        val seconds = header?.trim()?.toLongOrNull()
        if (seconds != null && seconds > 0L) {
            return (seconds * 1000L).coerceIn(5_000L, MAX_RETRY_AFTER_MS)
        }
        return DEFAULT_RATE_LIMIT_BACKOFF_MS + Random.nextLong(0L, 30_000L)
    }

    private fun readBounded(stream: InputStream, maxBytes: Int): ByteArray? {
        val buffer = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        stream.use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) return null
                out.write(buffer, 0, read)
            }
        }
        return out.toByteArray()
    }

    private sealed interface HttpOutcome {
        data class Ok(val body: String) : HttpOutcome
        data object NotFound : HttpOutcome
        data class RateLimited(val retryAfterMs: Long) : HttpOutcome
        data class Error(val message: String, val httpCode: Int?) : HttpOutcome
    }

    internal sealed interface MbLookupResult {
        data class FoundId(val id: String) : MbLookupResult
        data class NotFound(val reason: String) : MbLookupResult
        data class RateLimited(val retryAfterMs: Long) : MbLookupResult
        data class Error(val message: String, val code: Int?) : MbLookupResult
    }

    internal sealed interface CommonsInfoResult {
        data class Success(
            val thumbUrl: String,
            val author: String?,
            val license: String?,
            val licenseUrl: String?,
            val pageUrl: String?,
            val attribution: String?
        ) : CommonsInfoResult

        data class NotFound(val reason: String) : CommonsInfoResult
        data class RateLimited(val retryAfterMs: Long) : CommonsInfoResult
        data class Error(val message: String, val code: Int?) : CommonsInfoResult
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val MUSICBRAINZ_MIN_INTERVAL_MS = 1_100L
        private const val MAX_IMAGE_BYTES = 3 * 1024 * 1024 // 3 MB cap per artist portrait
        private const val DEFAULT_RATE_LIMIT_BACKOFF_MS = 15 * 60_000L
        private const val MAX_RETRY_AFTER_MS = 24 * 60 * 60_000L

        private val MUSIC_ROLE_REGEX = Regex(
            """\b(singer|composer|musician|music|band|rapper|songwriter|producer|vocalist|guitarist|drummer|violinist|pianist|playback|lyricist|dj|orchestra|rock|pop|hip[- ]hop|duo|trio|quartet|choir|rap)\b""",
            RegexOption.IGNORE_CASE
        )

        /**
         * Conservative Wikidata fallback matcher:
         * - Exact normalized label match only.
         * - Description must explicitly indicate a music/performer identity.
         * - Rejects ambiguous cases with multiple matching music entities.
         */
        internal fun parseBestWikidataArtistId(json: String, normalizedTarget: String): MbLookupResult {
            return try {
                val results = JSONObject(json).optJSONArray("search")
                    ?: return MbLookupResult.NotFound("wd_no_candidates")
                val matches = mutableListOf<String>()

                for (i in 0 until results.length()) {
                    val obj = results.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (!Regex("""^Q\d+$""").matches(id)) continue
                    val labelKey = ArtistNormalizer.toNormalizedKey(obj.optString("label"))
                    val description = obj.optString("description")
                    if (labelKey == normalizedTarget && MUSIC_ROLE_REGEX.containsMatchIn(description)) {
                        matches.add(id)
                    }
                }

                when {
                    matches.isEmpty() -> MbLookupResult.NotFound("wd_no_confident_match")
                    matches.size == 1 -> MbLookupResult.FoundId(matches[0])
                    else -> MbLookupResult.NotFound("ambiguous_artist")
                }
            } catch (e: Exception) {
                MbLookupResult.Error("Invalid Wikidata search JSON", null)
            }
        }

        /**
         * Conservative MusicBrainz candidate selection:
         * - Only accepts candidates scoring >= 95 whose normalized name or verified alias matches exactly.
         * - If multiple distinct high-confidence candidates remain, refuses to guess (returns NotFound("ambiguous")).
         */
        internal fun parseBestMusicBrainzArtistId(json: String, normalizedTarget: String): MbLookupResult {
            return try {
                val root = JSONObject(json)
                val artists = root.optJSONArray("artists") ?: return MbLookupResult.NotFound("no_candidates")
                val strongMatches = mutableListOf<Pair<String, Int>>()

                for (i in 0 until artists.length()) {
                    val obj = artists.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isEmpty()) continue
                    val score = obj.optInt("score", 0)
                    if (score < 95) continue

                    val nameKey = ArtistNormalizer.toNormalizedKey(obj.optString("name"))
                    val sortNameKey = ArtistNormalizer.toNormalizedKey(obj.optString("sort-name"))
                    val aliasMatch = hasExactAliasMatch(obj.optJSONArray("aliases"), normalizedTarget)

                    if (nameKey == normalizedTarget || sortNameKey == normalizedTarget || aliasMatch) {
                        strongMatches.add(id to score)
                    }
                }

                when {
                    strongMatches.isEmpty() -> MbLookupResult.NotFound("no_confident_match")
                    strongMatches.size == 1 -> MbLookupResult.FoundId(strongMatches[0].first)
                    else -> {
                        // Only accept if one candidate clearly outscores all others; otherwise bail out safely
                        val sorted = strongMatches.sortedByDescending { it.second }
                        if (sorted[0].second >= 100 && sorted[1].second <= 95) {
                            MbLookupResult.FoundId(sorted[0].first)
                        } else {
                            MbLookupResult.NotFound("ambiguous_artist")
                        }
                    }
                }
            } catch (e: Exception) {
                MbLookupResult.Error("Invalid MusicBrainz JSON", null)
            }
        }

        private fun hasExactAliasMatch(aliases: JSONArray?, normalizedTarget: String): Boolean {
            if (aliases == null) return false
            for (i in 0 until aliases.length()) {
                val alias = aliases.optJSONObject(i) ?: continue
                if (ArtistNormalizer.toNormalizedKey(alias.optString("name")) == normalizedTarget) {
                    return true
                }
            }
            return false
        }

        internal fun parseWikidataIdFromMbRelations(json: String): MbLookupResult {
            return try {
                val root = JSONObject(json)
                val relations = root.optJSONArray("relations") ?: return MbLookupResult.NotFound("no_relations")
                for (i in 0 until relations.length()) {
                    val rel = relations.optJSONObject(i) ?: continue
                    if (rel.optString("type").equals("wikidata", ignoreCase = true)) {
                        val resource = rel.optJSONObject("url")?.optString("resource").orEmpty()
                        val qid = Regex("""(Q\d+)$""").find(resource)?.groupValues?.get(1)
                        if (qid != null) return MbLookupResult.FoundId(qid)
                    }
                }
                MbLookupResult.NotFound("no_wikidata_link")
            } catch (e: Exception) {
                MbLookupResult.Error("Invalid MusicBrainz relations JSON", null)
            }
        }

        internal fun parseWikidataP18(json: String): MbLookupResult {
            return try {
                val root = JSONObject(json)
                val p18 = root.optJSONObject("claims")?.optJSONArray("P18")
                    ?: return MbLookupResult.NotFound("no_p18_image")
                for (i in 0 until p18.length()) {
                    val claim = p18.optJSONObject(i) ?: continue
                    val value = claim
                        .optJSONObject("mainsnak")
                        ?.optJSONObject("datavalue")
                        ?.optString("value")
                        ?.trim()
                    if (!value.isNullOrEmpty()) return MbLookupResult.FoundId(value)
                }
                MbLookupResult.NotFound("empty_p18_image")
            } catch (e: Exception) {
                MbLookupResult.Error("Invalid Wikidata JSON", null)
            }
        }

        internal fun parseCommonsImageInfo(json: String): CommonsInfoResult {
            return try {
                val pages = JSONObject(json).optJSONObject("query")?.optJSONObject("pages")
                    ?: return CommonsInfoResult.NotFound("no_commons_pages")
                val keys = pages.keys()
                if (!keys.hasNext()) return CommonsInfoResult.NotFound("empty_commons_pages")
                val page = pages.optJSONObject(keys.next()) ?: return CommonsInfoResult.NotFound("invalid_page")
                val info = page.optJSONArray("imageinfo")?.optJSONObject(0)
                    ?: return CommonsInfoResult.NotFound("no_imageinfo")

                val thumbUrl = info.optString("thumburl").ifBlank { info.optString("url") }.trim()
                if (thumbUrl.isEmpty()) return CommonsInfoResult.NotFound("no_thumb_url")

                val mime = info.optString("mime").lowercase()
                if (mime.isNotEmpty() && (!mime.startsWith("image/") || mime == "image/svg+xml" || mime == "image/gif")) {
                    return CommonsInfoResult.NotFound("unsupported_commons_mime")
                }

                val ext = info.optJSONObject("extmetadata")
                val author = stripHtml(ext?.optJSONObject("Artist")?.optString("value"))
                val license = stripHtml(ext?.optJSONObject("LicenseShortName")?.optString("value"))
                val licenseUrl = ext?.optJSONObject("LicenseUrl")?.optString("value")?.trim()?.takeIf { it.isNotEmpty() }
                val attribution = stripHtml(ext?.optJSONObject("Credit")?.optString("value"))
                val pageUrl = info.optString("descriptionurl").trim().takeIf { it.isNotEmpty() }

                CommonsInfoResult.Success(
                    thumbUrl = thumbUrl,
                    author = author,
                    license = license,
                    licenseUrl = licenseUrl,
                    pageUrl = pageUrl,
                    attribution = attribution
                )
            } catch (e: Exception) {
                CommonsInfoResult.Error("Invalid Wikimedia Commons JSON", null)
            }
        }

        private fun stripHtml(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val cleaned = raw
                .replace(Regex("""<[^>]+>"""), " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace(Regex("""\s{2,}"""), " ")
                .trim()
            return cleaned.takeIf { it.isNotEmpty() }
        }
    }
}
