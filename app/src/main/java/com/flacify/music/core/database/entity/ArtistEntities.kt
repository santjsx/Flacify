package com.flacify.music.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Canonical resolved artist identity, completely decoupled from raw MediaStore ARTIST_ID strings.
 * Preserves artwork source/license attribution and user-selected custom photo overrides.
 */
@Entity(
    tableName = "artists",
    indices = [
        Index(value = ["normalized_key"]),
        Index(value = ["musicbrainz_id"], unique = true),
        Index(value = ["is_unknown", "display_name"])
    ]
)
data class ArtistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "normalized_key")
    val normalizedKey: String,
    @ColumnInfo(name = "is_unknown")
    val isUnknown: Boolean = false,
    @ColumnInfo(name = "musicbrainz_id")
    val musicBrainzId: String? = null,
    @ColumnInfo(name = "wikidata_id")
    val wikidataId: String? = null,
    @ColumnInfo(name = "external_id")
    val externalId: String? = null,
    @ColumnInfo(name = "user_image_uri")
    val userImageUri: String? = null,
    @ColumnInfo(name = "cached_image_path")
    val cachedImagePath: String? = null,
    @ColumnInfo(name = "artwork_source")
    val artworkSource: String? = null,
    @ColumnInfo(name = "artwork_author")
    val artworkAuthor: String? = null,
    @ColumnInfo(name = "artwork_license")
    val artworkLicense: String? = null,
    @ColumnInfo(name = "artwork_license_url")
    val artworkLicenseUrl: String? = null,
    @ColumnInfo(name = "artwork_page_url")
    val artworkPageUrl: String? = null,
    @ColumnInfo(name = "artwork_attribution")
    val artworkAttribution: String? = null,
    @ColumnInfo(name = "artwork_updated_at")
    val artworkUpdatedAt: Long = 0L,
    @ColumnInfo(name = "artwork_next_retry_at")
    val artworkNextRetryAt: Long = 0L,
    @ColumnInfo(name = "fallback_album_id")
    val fallbackAlbumId: Long = 0L,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = 0L,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = 0L
)

/**
 * Unique many-to-many link between a song and each of its resolved individual artists.
 * The composite primary key (song_id, artist_id) guarantees a song appears at most once
 * on any given artist's detail page without duplicating the underlying song record.
 */
@Entity(
    tableName = "song_artist_cross_ref",
    primaryKeys = ["song_id", "artist_id"],
    foreignKeys = [
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ArtistEntity::class,
            parentColumns = ["id"],
            childColumns = ["artist_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["artist_id", "song_id"]),
        Index(value = ["song_id"])
    ]
)
data class SongArtistCrossRef(
    @ColumnInfo(name = "song_id")
    val songId: Long,
    @ColumnInfo(name = "artist_id")
    val artistId: Long,
    @ColumnInfo(name = "credit_order")
    val creditOrder: Int = 0,
    @ColumnInfo(name = "credit_role")
    val creditRole: String = "primary"
)

/**
 * Verified alias mapping from an alternate normalized lookup key to a canonical artist ID.
 */
@Entity(
    tableName = "artist_aliases",
    foreignKeys = [
        ForeignKey(
            entity = ArtistEntity::class,
            parentColumns = ["id"],
            childColumns = ["artist_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["artist_id"])
    ]
)
data class ArtistAliasEntity(
    @PrimaryKey
    @ColumnInfo(name = "alias_key")
    val aliasKey: String,
    @ColumnInfo(name = "artist_id")
    val artistId: Long,
    val source: String = "local",
    val confidence: Float = 1.0f
)

/**
 * Singleton progress marker enabling resumable, idempotent artist index backfills
 * across process death and preventing full rebuilds on every app launch.
 */
@Entity(tableName = "artist_index_state")
data class ArtistIndexStateEntity(
    @PrimaryKey
    val id: Int = 1,
    @ColumnInfo(name = "index_version")
    val indexVersion: Int = 0,
    @ColumnInfo(name = "last_processed_song_id")
    val lastProcessedSongId: Long = 0L,
    @ColumnInfo(name = "is_complete")
    val isComplete: Boolean = false,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = 0L
)
