package com.flacify.music.core.model

import androidx.compose.runtime.Immutable

@Immutable
data class Album(
    val id: Long,
    val title: String,
    val artistId: Long,
    val artistName: String,
    val trackCount: Int,
    val year: Int = 0,
    val artworkUri: String? = null
)

@Immutable
data class Artist(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val totalDurationMs: Long = 0L,
    val isUnknown: Boolean = false,
    val musicBrainzId: String? = null,
    val wikidataId: String? = null,
    val userImageUri: String? = null,
    val cachedImagePath: String? = null,
    val artworkSource: String? = null,
    val artworkAuthor: String? = null,
    val artworkLicense: String? = null,
    val artworkLicenseUrl: String? = null,
    val artworkPageUrl: String? = null,
    val artworkAttribution: String? = null,
    val artworkUpdatedAt: Long = 0L,
    val fallbackAlbumId: Long = 0L
) {
    /** Deterministic local album art fallback URI (never mislabeled as a portrait). */
    val fallbackAlbumArtUri: String?
        get() = if (fallbackAlbumId > 0L) "content://media/external/audio/albumart/$fallbackAlbumId" else null

    /** Stable identity-based key for Coil caching. */
    val artworkCacheKey: String
        get() = when {
            !userImageUri.isNullOrBlank() -> "artist_user_${id}_${artworkUpdatedAt}"
            !cachedImagePath.isNullOrBlank() -> "artist_cached_${id}_${artworkUpdatedAt}"
            fallbackAlbumId > 0L -> "artist_album_${fallbackAlbumId}"
            else -> "artist_initials_$id"
        }

    val formattedTotalDuration: String
        get() {
            if (totalDurationMs <= 0L) return ""
            val totalMinutes = totalDurationMs / 60_000L
            val hours = totalMinutes / 60L
            val minutes = totalMinutes % 60L
            return when {
                hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
                hours > 0 -> "${hours}h"
                totalMinutes > 0 -> "${totalMinutes} min"
                else -> "${(totalDurationMs / 1000L).coerceAtLeast(1)}s"
            }
        }
}

enum class ArtistDetailSortOption(val displayName: String) {
    TITLE("Title"),
    ALBUM("Album"),
    DATE_ADDED("Date added"),
    YEAR("Year"),
    DURATION("Duration")
}

@Immutable
data class ArtistImageCredit(
    val artistId: Long,
    val artistName: String,
    val source: String,
    val author: String?,
    val license: String?,
    val licenseUrl: String?,
    val pageUrl: String?,
    val attribution: String?
)

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val createdAt: Long,
    val updatedAt: Long
)

