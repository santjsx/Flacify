package com.flacify.music.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.flacify.music.core.database.entity.ArtistAliasEntity
import com.flacify.music.core.database.entity.ArtistEntity
import com.flacify.music.core.database.entity.ArtistIndexStateEntity
import com.flacify.music.core.database.entity.SongArtistCrossRef
import com.flacify.music.core.database.entity.SongEntity
import com.flacify.music.core.model.Artist
import kotlinx.coroutines.flow.Flow

data class CanonicalArtistProjection(
    val id: Long,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "normalized_key") val normalizedKey: String,
    @ColumnInfo(name = "is_unknown") val isUnknown: Boolean,
    @ColumnInfo(name = "track_count") val trackCount: Int,
    @ColumnInfo(name = "album_count") val albumCount: Int,
    @ColumnInfo(name = "total_duration_ms") val totalDurationMs: Long,
    @ColumnInfo(name = "musicbrainz_id") val musicBrainzId: String?,
    @ColumnInfo(name = "wikidata_id") val wikidataId: String?,
    @ColumnInfo(name = "user_image_uri") val userImageUri: String?,
    @ColumnInfo(name = "cached_image_path") val cachedImagePath: String?,
    @ColumnInfo(name = "artwork_source") val artworkSource: String?,
    @ColumnInfo(name = "artwork_author") val artworkAuthor: String?,
    @ColumnInfo(name = "artwork_license") val artworkLicense: String?,
    @ColumnInfo(name = "artwork_license_url") val artworkLicenseUrl: String?,
    @ColumnInfo(name = "artwork_page_url") val artworkPageUrl: String?,
    @ColumnInfo(name = "artwork_attribution") val artworkAttribution: String?,
    @ColumnInfo(name = "artwork_updated_at") val artworkUpdatedAt: Long,
    @ColumnInfo(name = "artwork_next_retry_at") val artworkNextRetryAt: Long,
    @ColumnInfo(name = "fallback_album_id") val fallbackAlbumId: Long
) {
    fun toDomain(): Artist = Artist(
        id = id,
        name = displayName,
        trackCount = trackCount,
        albumCount = albumCount,
        totalDurationMs = totalDurationMs,
        isUnknown = isUnknown,
        musicBrainzId = musicBrainzId,
        wikidataId = wikidataId,
        userImageUri = userImageUri,
        cachedImagePath = cachedImagePath,
        artworkSource = artworkSource,
        artworkAuthor = artworkAuthor,
        artworkLicense = artworkLicense,
        artworkLicenseUrl = artworkLicenseUrl,
        artworkPageUrl = artworkPageUrl,
        artworkAttribution = artworkAttribution,
        artworkUpdatedAt = artworkUpdatedAt,
        fallbackAlbumId = fallbackAlbumId
    )
}

@Dao
interface ArtistDao {

    // ---- Reactive Library Queries ----

    @Query("""
        SELECT COUNT(DISTINCT a.id)
        FROM artists a
        INNER JOIN song_artist_cross_ref ref ON a.id = ref.artist_id
    """)
    fun getArtistCount(): Flow<Int>

    @Query("""
        SELECT
            a.id,
            a.display_name,
            a.normalized_key,
            a.is_unknown,
            COUNT(DISTINCT ref.song_id) AS track_count,
            COUNT(DISTINCT CASE WHEN s.album_id > 0 THEN s.album_id ELSE NULL END) AS album_count,
            COALESCE(SUM(s.duration_ms), 0) AS total_duration_ms,
            a.musicbrainz_id,
            a.wikidata_id,
            a.user_image_uri,
            a.cached_image_path,
            a.artwork_source,
            a.artwork_author,
            a.artwork_license,
            a.artwork_license_url,
            a.artwork_page_url,
            a.artwork_attribution,
            a.artwork_updated_at,
            a.artwork_next_retry_at,
            CASE WHEN a.fallback_album_id > 0 THEN a.fallback_album_id ELSE COALESCE(MIN(CASE WHEN s.album_id > 0 THEN s.album_id ELSE NULL END), 0) END AS fallback_album_id
        FROM artists a
        INNER JOIN song_artist_cross_ref ref ON a.id = ref.artist_id
        INNER JOIN songs s ON s.id = ref.song_id
        GROUP BY a.id
        ORDER BY a.is_unknown ASC, a.display_name COLLATE NOCASE ASC, a.id ASC
    """)
    fun getAllArtists(): Flow<List<CanonicalArtistProjection>>

    @Query("""
        SELECT
            a.id,
            a.display_name,
            a.normalized_key,
            a.is_unknown,
            COUNT(DISTINCT ref.song_id) AS track_count,
            COUNT(DISTINCT CASE WHEN s.album_id > 0 THEN s.album_id ELSE NULL END) AS album_count,
            COALESCE(SUM(s.duration_ms), 0) AS total_duration_ms,
            a.musicbrainz_id,
            a.wikidata_id,
            a.user_image_uri,
            a.cached_image_path,
            a.artwork_source,
            a.artwork_author,
            a.artwork_license,
            a.artwork_license_url,
            a.artwork_page_url,
            a.artwork_attribution,
            a.artwork_updated_at,
            a.artwork_next_retry_at,
            CASE WHEN a.fallback_album_id > 0 THEN a.fallback_album_id ELSE COALESCE(MIN(CASE WHEN s.album_id > 0 THEN s.album_id ELSE NULL END), 0) END AS fallback_album_id
        FROM artists a
        INNER JOIN song_artist_cross_ref ref ON a.id = ref.artist_id
        INNER JOIN songs s ON s.id = ref.song_id
        WHERE a.id = :artistId
        GROUP BY a.id
        LIMIT 1
    """)
    fun observeArtistById(artistId: Long): Flow<CanonicalArtistProjection?>

    @Query("""
        SELECT DISTINCT s.*
        FROM songs s
        INNER JOIN song_artist_cross_ref ref ON s.id = ref.song_id
        WHERE ref.artist_id = :artistId
        ORDER BY s.album_title COLLATE NOCASE ASC, s.disc_number ASC, s.track_number ASC, s.title COLLATE NOCASE ASC
    """)
    fun getSongsByArtist(artistId: Long): Flow<List<SongEntity>>

    @Query("""
        SELECT DISTINCT s.*
        FROM songs s
        INNER JOIN song_artist_cross_ref ref ON s.id = ref.song_id
        WHERE ref.artist_id = :artistId
        ORDER BY s.title COLLATE NOCASE ASC, s.id ASC
    """)
    suspend fun getAllSongsByArtistOnce(artistId: Long): List<SongEntity>

    @Query("""
        SELECT a.id
        FROM artists a
        INNER JOIN song_artist_cross_ref ref ON a.id = ref.artist_id
        WHERE ref.song_id = :songId
        ORDER BY ref.credit_order ASC
        LIMIT 1
    """)
    suspend fun getPrimaryArtistIdForSong(songId: Long): Long?

    @Query("""
        SELECT DISTINCT a.id, a.display_name, a.normalized_key, a.is_unknown,
            0 AS track_count, 0 AS album_count, 0 AS total_duration_ms,
            a.musicbrainz_id, a.wikidata_id, a.user_image_uri, a.cached_image_path,
            a.artwork_source, a.artwork_author, a.artwork_license, a.artwork_license_url,
            a.artwork_page_url, a.artwork_attribution, a.artwork_updated_at,
            a.artwork_next_retry_at, a.fallback_album_id
        FROM artists a
        INNER JOIN song_artist_cross_ref ref ON a.id = ref.artist_id
        WHERE ref.song_id = :songId
        ORDER BY ref.credit_order ASC
    """)
    suspend fun getArtistsForSong(songId: Long): List<CanonicalArtistProjection>

    // ---- Search ----

    @Query("""
        SELECT
            a.id,
            a.display_name,
            a.normalized_key,
            a.is_unknown,
            COUNT(DISTINCT ref.song_id) AS track_count,
            COUNT(DISTINCT CASE WHEN s.album_id > 0 THEN s.album_id ELSE NULL END) AS album_count,
            COALESCE(SUM(s.duration_ms), 0) AS total_duration_ms,
            a.musicbrainz_id,
            a.wikidata_id,
            a.user_image_uri,
            a.cached_image_path,
            a.artwork_source,
            a.artwork_author,
            a.artwork_license,
            a.artwork_license_url,
            a.artwork_page_url,
            a.artwork_attribution,
            a.artwork_updated_at,
            a.artwork_next_retry_at,
            CASE WHEN a.fallback_album_id > 0 THEN a.fallback_album_id ELSE COALESCE(MIN(CASE WHEN s.album_id > 0 THEN s.album_id ELSE NULL END), 0) END AS fallback_album_id
        FROM artists a
        INNER JOIN song_artist_cross_ref ref ON a.id = ref.artist_id
        INNER JOIN songs s ON s.id = ref.song_id
        LEFT JOIN artist_aliases al ON al.artist_id = a.id
        WHERE a.display_name LIKE '%' || :rawQuery || '%'
           OR a.normalized_key LIKE '%' || :normalizedQuery || '%'
           OR al.alias_key LIKE '%' || :normalizedQuery || '%'
        GROUP BY a.id
        ORDER BY
            a.is_unknown ASC,
            CASE
                WHEN a.normalized_key = :normalizedQuery THEN 0
                WHEN a.normalized_key LIKE :normalizedQuery || '%' THEN 1
                ELSE 2
            END ASC,
            track_count DESC,
            a.display_name COLLATE NOCASE ASC
        LIMIT 30
    """)
    suspend fun searchArtists(rawQuery: String, normalizedQuery: String): List<CanonicalArtistProjection>

    @Query("""
        SELECT DISTINCT s.*
        FROM songs s
        INNER JOIN song_artist_cross_ref ref ON s.id = ref.song_id
        INNER JOIN artists a ON a.id = ref.artist_id
        LEFT JOIN artist_aliases al ON al.artist_id = a.id
        WHERE a.normalized_key LIKE '%' || :normalizedQuery || '%'
           OR al.alias_key LIKE '%' || :normalizedQuery || '%'
        ORDER BY s.title COLLATE NOCASE ASC, s.id ASC
        LIMIT 50
    """)
    suspend fun searchSongsByCanonicalArtist(normalizedQuery: String): List<SongEntity>

    // ---- Identity Resolution & Indexing ----

    @Query("SELECT * FROM artists WHERE id = :artistId LIMIT 1")
    suspend fun getArtistEntityById(artistId: Long): ArtistEntity?

    @Query("SELECT * FROM artists WHERE musicbrainz_id = :mbid LIMIT 1")
    suspend fun findByMusicBrainzId(mbid: String): ArtistEntity?

    @Query("SELECT * FROM artists WHERE normalized_key = :key AND musicbrainz_id IS NULL ORDER BY id ASC LIMIT 1")
    suspend fun findUnlinkedByNormalizedKey(key: String): ArtistEntity?

    @Query("SELECT * FROM artists WHERE normalized_key = :key ORDER BY id ASC")
    suspend fun findAllByNormalizedKey(key: String): List<ArtistEntity>

    @Query("SELECT * FROM artists WHERE is_unknown = 1 LIMIT 1")
    suspend fun findUnknownArtist(): ArtistEntity?

    @Query("SELECT artist_id FROM artist_aliases WHERE alias_key = :aliasKey LIMIT 1")
    suspend fun findArtistIdByAlias(aliasKey: String): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertArtist(artist: ArtistEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlias(alias: ArtistAliasEntity)

    @Query("UPDATE artists SET display_name = :displayName, updated_at = :updatedAt WHERE id = :artistId")
    suspend fun updateDisplayName(artistId: Long, displayName: String, updatedAt: Long)

    @Query("UPDATE artists SET display_name = :displayName, musicbrainz_id = :musicBrainzId, updated_at = :updatedAt WHERE id = :artistId")
    suspend fun updateIdentity(artistId: Long, displayName: String, musicBrainzId: String, updatedAt: Long)

    @Query("SELECT * FROM song_artist_cross_ref WHERE song_id = :songId")
    suspend fun getCrossRefsForSong(songId: Long): List<SongArtistCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCrossRefs(refs: List<SongArtistCrossRef>)

    @Query("DELETE FROM song_artist_cross_ref WHERE song_id = :songId AND artist_id NOT IN (:keepArtistIds)")
    suspend fun deleteObsoleteCrossRefs(songId: Long, keepArtistIds: List<Long>)

    @Query("DELETE FROM song_artist_cross_ref WHERE song_id = :songId")
    suspend fun deleteAllCrossRefsForSong(songId: Long)

    @Query("DELETE FROM song_artist_cross_ref WHERE song_id IN (:songIds)")
    suspend fun deleteCrossRefsForSongs(songIds: List<Long>)

    @Query("""
        DELETE FROM artists
        WHERE user_image_uri IS NULL
          AND id NOT IN (SELECT DISTINCT artist_id FROM song_artist_cross_ref)
    """)
    suspend fun pruneOrphanedArtists()

    @Query("""
        SELECT COUNT(*) FROM artists
        WHERE id NOT IN (SELECT DISTINCT artist_id FROM song_artist_cross_ref)
    """)
    suspend fun countOrphanedArtists(): Int

    @Query("UPDATE artists SET fallback_album_id = :albumId WHERE id = :artistId AND fallback_album_id = 0")
    suspend fun setFallbackAlbumIfMissing(artistId: Long, albumId: Long)

    @Query("SELECT * FROM songs WHERE id > :afterSongId ORDER BY id ASC LIMIT :limit")
    suspend fun getSongsBatchAfter(afterSongId: Long, limit: Int): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id IN (:songIds)")
    suspend fun getSongsByIds(songIds: List<Long>): List<SongEntity>

    // ---- Artwork Persistence & Licensing ----

    @Query("""
        UPDATE artists
        SET user_image_uri = :uri,
            artwork_source = :source,
            artwork_updated_at = :updatedAt,
            updated_at = :updatedAt
        WHERE id = :artistId
    """)
    suspend fun setUserImageUri(artistId: Long, uri: String?, source: String?, updatedAt: Long)

    @Query("""
        UPDATE artists
        SET cached_image_path = :cachedPath,
            musicbrainz_id = COALESCE(:musicBrainzId, musicbrainz_id),
            wikidata_id = COALESCE(:wikidataId, wikidata_id),
            artwork_source = :source,
            artwork_author = :author,
            artwork_license = :license,
            artwork_license_url = :licenseUrl,
            artwork_page_url = :pageUrl,
            artwork_attribution = :attribution,
            artwork_updated_at = :updatedAt,
            artwork_next_retry_at = :nextRetryAt,
            updated_at = :updatedAt
        WHERE id = :artistId AND user_image_uri IS NULL
    """)
    suspend fun updateDownloadedArtworkIfNoUserOverride(
        artistId: Long,
        cachedPath: String?,
        musicBrainzId: String?,
        wikidataId: String?,
        source: String?,
        author: String?,
        license: String?,
        licenseUrl: String?,
        pageUrl: String?,
        attribution: String?,
        updatedAt: Long,
        nextRetryAt: Long
    )

    @Query("""
        UPDATE artists
        SET artwork_source = CASE WHEN user_image_uri IS NULL THEN :source ELSE artwork_source END,
            artwork_next_retry_at = :nextRetryAt,
            updated_at = :updatedAt
        WHERE id = :artistId
    """)
    suspend fun markArtworkLookupDeferred(
        artistId: Long,
        source: String,
        nextRetryAt: Long,
        updatedAt: Long
    )

    @Query("""
        UPDATE artists
        SET cached_image_path = NULL,
            artwork_source = CASE WHEN user_image_uri IS NULL THEN NULL ELSE artwork_source END,
            artwork_author = NULL,
            artwork_license = NULL,
            artwork_license_url = NULL,
            artwork_page_url = NULL,
            artwork_attribution = NULL,
            artwork_updated_at = CASE WHEN user_image_uri IS NULL THEN 0 ELSE artwork_updated_at END,
            artwork_next_retry_at = 0
        WHERE id = :artistId
    """)
    suspend fun clearDownloadedArtworkForArtist(artistId: Long)

    @Query("""
        UPDATE artists
        SET cached_image_path = NULL,
            artwork_source = CASE WHEN user_image_uri IS NULL THEN NULL ELSE artwork_source END,
            artwork_author = NULL,
            artwork_license = NULL,
            artwork_license_url = NULL,
            artwork_page_url = NULL,
            artwork_attribution = NULL,
            artwork_updated_at = CASE WHEN user_image_uri IS NULL THEN 0 ELSE artwork_updated_at END,
            artwork_next_retry_at = 0
    """)
    suspend fun clearAllDownloadedArtwork()

    @Query("""
        SELECT * FROM artists
        WHERE cached_image_path IS NOT NULL
          AND artwork_source IS NOT NULL
          AND artwork_source != 'user'
        ORDER BY display_name COLLATE NOCASE ASC
    """)
    fun getArtistsWithImageCredits(): Flow<List<ArtistEntity>>

    @Query("SELECT cached_image_path FROM artists WHERE cached_image_path IS NOT NULL")
    suspend fun getAllCachedImagePaths(): List<String>

    // ---- Migration / Index State ----

    @Query("SELECT * FROM artist_index_state WHERE id = 1 LIMIT 1")
    suspend fun getIndexState(): ArtistIndexStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIndexState(state: ArtistIndexStateEntity)

    @Transaction
    suspend fun replaceSongRelationships(
        songId: Long,
        newRefs: List<SongArtistCrossRef>,
        albumId: Long
    ) {
        if (newRefs.isEmpty()) {
            deleteAllCrossRefsForSong(songId)
            return
        }
        upsertCrossRefs(newRefs)
        deleteObsoleteCrossRefs(songId, newRefs.map { it.artistId })
        if (albumId > 0L) {
            newRefs.forEach { ref ->
                setFallbackAlbumIfMissing(ref.artistId, albumId)
            }
        }
    }
}
