package com.flacify.music.core.data.artist.artwork

import android.content.Context
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.flacify.music.core.data.repository.UserPreferencesRepository
import com.flacify.music.core.database.dao.ArtistDao
import com.flacify.music.core.model.ArtistImageCredit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline-first artist artwork coordinator.
 *
 * Priority order:
 * 1. User-selected artist image (stored locally in app files dir — no broad permissions needed).
 * 2. Verified cached artist portrait.
 * 3. Opt-in online portrait (MusicBrainz -> Wikidata -> Wikimedia Commons).
 * 4. Deterministic local album artwork fallback.
 * 5. Neutral square initials placeholder.
 */
@Singleton
class ArtistArtworkManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val artistDao: ArtistDao,
    private val fetcher: ArtistImageFetcher,
    private val userPreferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightJobs = ConcurrentHashMap<Long, Job>()

    private val artworkDir: File
        get() = File(context.filesDir, ARTWORK_DIR_NAME).apply { mkdirs() }

    val imageCredits: Flow<List<ArtistImageCredit>> = artistDao.getArtistsWithImageCredits().map { list ->
        list.map { entity ->
            ArtistImageCredit(
                artistId = entity.id,
                artistName = entity.displayName,
                source = entity.artworkSource ?: "wikimedia",
                author = entity.artworkAuthor,
                license = entity.artworkLicense,
                licenseUrl = entity.artworkLicenseUrl,
                pageUrl = entity.artworkPageUrl,
                attribution = entity.artworkAttribution
            )
        }
    }

    init {
        // Immediately cancel all active online requests if the user disables online downloads
        scope.launch {
            userPreferencesRepository.downloadArtistImagesEnabled.collect { enabled ->
                if (!enabled) {
                    cancelAllActiveDownloads()
                }
            }
        }
    }

    fun cancelAllActiveDownloads() {
        val iterator = inFlightJobs.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            entry.value.cancel()
            iterator.remove()
        }
    }

    /**
     * Requests a background portrait fetch only when opt-in downloads are enabled,
     * network conditions satisfy Wi-Fi preference, and the artist needs a refresh.
     * Never blocks UI or launches duplicate requests for the same artist.
     */
    fun requestArtworkIfEligible(artistId: Long, forceRefresh: Boolean = false, targetWidthPx: Int = 512) {
        if (artistId <= 0L) return
        if (!forceRefresh && inFlightJobs.containsKey(artistId)) return

        val job = scope.launch {
            try {
                val enabled = userPreferencesRepository.downloadArtistImagesEnabled.first()
                if (!enabled) return@launch

                val wifiOnly = userPreferencesRepository.artistImagesWifiOnly.first()
                if (!isNetworkAllowed(wifiOnly)) return@launch

                val artist = artistDao.getArtistEntityById(artistId) ?: return@launch
                if (artist.isUnknown) return@launch
                if (!artist.userImageUri.isNullOrBlank()) return@launch // User custom image always wins

                val now = System.currentTimeMillis()
                if (!forceRefresh) {
                    val hasValidCachedFile = !artist.cachedImagePath.isNullOrBlank() && File(artist.cachedImagePath).exists()
                    if (hasValidCachedFile && (now - artist.artworkUpdatedAt) < SUCCESS_TTL_MS) {
                        return@launch
                    }
                    if (artist.artworkNextRetryAt > now) {
                        return@launch
                    }
                }

                val result = fetcher.fetchArtistImage(
                    artistName = artist.displayName,
                    existingMusicBrainzId = artist.musicBrainzId,
                    existingWikidataId = artist.wikidataId,
                    targetWidthPx = targetWidthPx
                )

                // Re-verify privacy setting & custom override before committing anything to disk/DB
                if (!userPreferencesRepository.downloadArtistImagesEnabled.first()) return@launch
                val fresh = artistDao.getArtistEntityById(artistId) ?: return@launch
                if (!fresh.userImageUri.isNullOrBlank()) return@launch

                when (result) {
                    is ArtistArtworkFetchResult.Found -> {
                        if (!isValidImageBytes(result.imageBytes)) {
                            artistDao.markArtworkLookupDeferred(
                                artistId = artistId,
                                source = "error",
                                nextRetryAt = now + TRANSIENT_ERROR_BACKOFF_MS,
                                updatedAt = now
                            )
                            return@launch
                        }
                        val targetFile = savePortraitFile(artistId, result.imageBytes, now)
                        if (targetFile != null) {
                            // Remove old cached file after new file is safely written
                            val oldPath = fresh.cachedImagePath
                            if (!oldPath.isNullOrBlank() && oldPath != targetFile.absolutePath) {
                                runCatching { File(oldPath).delete() }
                            }
                            artistDao.updateDownloadedArtworkIfNoUserOverride(
                                artistId = artistId,
                                cachedPath = targetFile.absolutePath,
                                musicBrainzId = result.musicBrainzId,
                                wikidataId = result.wikidataId,
                                source = result.source,
                                author = result.author,
                                license = result.license,
                                licenseUrl = result.licenseUrl,
                                pageUrl = result.pageUrl,
                                attribution = result.attribution,
                                updatedAt = now,
                                nextRetryAt = now + SUCCESS_TTL_MS
                            )
                        }
                    }
                    is ArtistArtworkFetchResult.NotFound -> {
                        // Preserve any valid stale cached portrait while deferring next retry
                        artistDao.markArtworkLookupDeferred(
                            artistId = artistId,
                            source = if (!fresh.cachedImagePath.isNullOrBlank() && File(fresh.cachedImagePath).exists()) {
                                fresh.artworkSource ?: "wikimedia"
                            } else {
                                "none"
                            },
                            nextRetryAt = now + NEGATIVE_CACHE_TTL_MS,
                            updatedAt = now
                        )
                    }
                    is ArtistArtworkFetchResult.RateLimited -> {
                        artistDao.markArtworkLookupDeferred(
                            artistId = artistId,
                            source = if (!fresh.cachedImagePath.isNullOrBlank() && File(fresh.cachedImagePath).exists()) {
                                fresh.artworkSource ?: "wikimedia"
                            } else {
                                "none"
                            },
                            nextRetryAt = now + result.retryAfterMs,
                            updatedAt = now
                        )
                    }
                    is ArtistArtworkFetchResult.TransientError -> {
                        artistDao.markArtworkLookupDeferred(
                            artistId = artistId,
                            source = if (!fresh.cachedImagePath.isNullOrBlank() && File(fresh.cachedImagePath).exists()) {
                                fresh.artworkSource ?: "wikimedia"
                            } else {
                                "none"
                            },
                            nextRetryAt = now + TRANSIENT_ERROR_BACKOFF_MS,
                            updatedAt = now
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Swallow unexpected I/O issues cleanly so background art never crashes playback
            } finally {
                inFlightJobs.remove(artistId)
            }
        }

        val previous = inFlightJobs.put(artistId, job)
        if (forceRefresh) {
            previous?.cancel()
        }
    }

    /**
     * Copies a user-selected photo URI into app-private storage so custom artist artwork
     * persists safely across restarts without requiring broad storage permissions.
     * Cancels any active online lookup for this artist immediately.
     */
    suspend fun setCustomArtistImage(artistId: Long, sourceUri: Uri): Boolean = withContext(Dispatchers.IO) {
        inFlightJobs.remove(artistId)?.cancel()
        try {
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                input.readBytes()
            } ?: return@withContext false

            if (!isValidImageBytes(bytes)) return@withContext false

            val now = System.currentTimeMillis()
            val targetFile = File(artworkDir, "user_${artistId}_$now.img")
            FileOutputStream(targetFile).use { out ->
                out.write(bytes)
                out.fd.sync()
            }

            // Delete previous custom image file if stored inside our artwork directory
            val existing = artistDao.getArtistEntityById(artistId)
            existing?.userImageUri?.let { oldUri ->
                if (oldUri.startsWith(artworkDir.absolutePath)) {
                    runCatching { File(oldUri).delete() }
                }
            }

            artistDao.setUserImageUri(
                artistId = artistId,
                uri = targetFile.absolutePath,
                source = "user",
                updatedAt = now
            )
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Clears any custom or downloaded image for a single artist and resets retry timing.
     */
    suspend fun resetArtistImage(artistId: Long) = withContext(Dispatchers.IO) {
        inFlightJobs.remove(artistId)?.cancel()
        val existing = artistDao.getArtistEntityById(artistId) ?: return@withContext
        existing.userImageUri?.let { path ->
            if (path.startsWith(artworkDir.absolutePath)) runCatching { File(path).delete() }
        }
        existing.cachedImagePath?.let { path ->
            runCatching { File(path).delete() }
        }
        artistDao.setUserImageUri(artistId, null, null, System.currentTimeMillis())
        artistDao.clearDownloadedArtworkForArtist(artistId)
    }

    /**
     * Deletes all downloaded artist portraits while preserving user-selected custom photos.
     */
    suspend fun clearAllDownloadedArtwork() = withContext(Dispatchers.IO) {
        cancelAllActiveDownloads()
        val paths = artistDao.getAllCachedImagePaths()
        paths.forEach { path ->
            runCatching { File(path).delete() }
        }
        artistDao.clearAllDownloadedArtwork()
    }

    private fun savePortraitFile(artistId: Long, bytes: ByteArray, timestamp: Long): File? {
        return try {
            val file = File(artworkDir, "mb_${artistId}_$timestamp.img")
            FileOutputStream(file).use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            file
        } catch (_: Exception) {
            null
        }
    }

    private fun isValidImageBytes(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            opts.outWidth > 0 && opts.outHeight > 0
        } catch (_: Exception) {
            false
        }
    }

    private fun isNetworkAllowed(wifiOnly: Boolean): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        if (!hasInternet) return false
        if (wifiOnly) {
            return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        }
        return true
    }

    companion object {
        private const val ARTWORK_DIR_NAME = "artist_artwork"
        private const val SUCCESS_TTL_MS = 60L * 24 * 60 * 60_000L       // 60 days
        private const val NEGATIVE_CACHE_TTL_MS = 10L * 24 * 60 * 60_000L // 10 days
        private const val TRANSIENT_ERROR_BACKOFF_MS = 30L * 60_000L      // 30 minutes
    }
}
