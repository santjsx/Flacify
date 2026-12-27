package com.flacify.music.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.flacify.music.core.database.dao.ArtistDao
import com.flacify.music.core.database.dao.LyricsDao
import com.flacify.music.core.database.dao.PlaylistDao
import com.flacify.music.core.database.dao.SongDao
import com.flacify.music.core.database.entity.ArtistAliasEntity
import com.flacify.music.core.database.entity.ArtistEntity
import com.flacify.music.core.database.entity.ArtistIndexStateEntity
import com.flacify.music.core.database.entity.PlaylistEntity
import com.flacify.music.core.database.entity.PlaylistTrackEntity
import com.flacify.music.core.database.entity.SongArtistCrossRef
import com.flacify.music.core.database.entity.SongEntity
import com.flacify.music.core.database.entity.SongFtsEntity
import com.flacify.music.core.database.entity.SongLyricsEntity

@Database(
    entities = [
        SongEntity::class,
        SongFtsEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        SongLyricsEntity::class,
        ArtistEntity::class,
        SongArtistCrossRef::class,
        ArtistAliasEntity::class,
        ArtistIndexStateEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class FlacifyDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun artistDao(): ArtistDao

    companion object {
        /**
         * Non-destructive upgrade from v2 -> v3:
         * - Adds composite covering B-Tree indexes on (title, id) and (artist_name, title, id)
         * - Adds external-content FTS4 index (`songs_fts`) with Room sync triggers
         * - Rebuilds FTS4 index immediately from existing songs (zero data loss)
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_title_id` ON `songs` (`title`, `id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_artist_name_title_id` ON `songs` (`artist_name`, `title`, `id`)")
                db.execSQL(
                    "CREATE VIRTUAL TABLE IF NOT EXISTS `songs_fts` USING FTS4(" +
                        "`title` TEXT NOT NULL, `artist_name` TEXT NOT NULL, `album_title` TEXT NOT NULL, content=`songs`)"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_songs_fts_BEFORE_UPDATE BEFORE UPDATE ON `songs` " +
                        "BEGIN DELETE FROM `songs_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_songs_fts_BEFORE_DELETE BEFORE DELETE ON `songs` " +
                        "BEGIN DELETE FROM `songs_fts` WHERE `docid`=OLD.`rowid`; END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_songs_fts_AFTER_UPDATE AFTER UPDATE ON `songs` " +
                        "BEGIN INSERT INTO `songs_fts`(`docid`, `title`, `artist_name`, `album_title`) " +
                        "VALUES (NEW.`rowid`, NEW.`title`, NEW.`artist_name`, NEW.`album_title`); END"
                )
                db.execSQL(
                    "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_songs_fts_AFTER_INSERT AFTER INSERT ON `songs` " +
                        "BEGIN INSERT INTO `songs_fts`(`docid`, `title`, `artist_name`, `album_title`) " +
                        "VALUES (NEW.`rowid`, NEW.`title`, NEW.`artist_name`, NEW.`album_title`); END"
                )
                db.execSQL("INSERT INTO `songs_fts`(`songs_fts`) VALUES('rebuild')")
            }
        }

        /**
         * Non-destructive upgrade from v3 -> v4:
         * - Adds normalized many-to-many artist tables (`artists`, `song_artist_cross_ref`,
         *   `artist_aliases`, `artist_index_state`).
         * - Leaves `songs`, `songs_fts`, `playlists`, `playlist_tracks`, and `song_lyrics`
         *   completely untouched. Backfill runs asynchronously in bounded batches via
         *   ArtistIndexManager so startup and playback are never blocked.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `artists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `display_name` TEXT NOT NULL,
                        `normalized_key` TEXT NOT NULL,
                        `is_unknown` INTEGER NOT NULL,
                        `musicbrainz_id` TEXT,
                        `wikidata_id` TEXT,
                        `external_id` TEXT,
                        `user_image_uri` TEXT,
                        `cached_image_path` TEXT,
                        `artwork_source` TEXT,
                        `artwork_author` TEXT,
                        `artwork_license` TEXT,
                        `artwork_license_url` TEXT,
                        `artwork_page_url` TEXT,
                        `artwork_attribution` TEXT,
                        `artwork_updated_at` INTEGER NOT NULL,
                        `artwork_next_retry_at` INTEGER NOT NULL,
                        `fallback_album_id` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_artists_normalized_key` ON `artists` (`normalized_key`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_artists_musicbrainz_id` ON `artists` (`musicbrainz_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_artists_is_unknown_display_name` ON `artists` (`is_unknown`, `display_name`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `song_artist_cross_ref` (
                        `song_id` INTEGER NOT NULL,
                        `artist_id` INTEGER NOT NULL,
                        `credit_order` INTEGER NOT NULL,
                        `credit_role` TEXT NOT NULL,
                        PRIMARY KEY(`song_id`, `artist_id`),
                        FOREIGN KEY(`song_id`) REFERENCES `songs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`artist_id`) REFERENCES `artists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_artist_cross_ref_artist_id_song_id` ON `song_artist_cross_ref` (`artist_id`, `song_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_song_artist_cross_ref_song_id` ON `song_artist_cross_ref` (`song_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `artist_aliases` (
                        `alias_key` TEXT NOT NULL,
                        `artist_id` INTEGER NOT NULL,
                        `source` TEXT NOT NULL,
                        `confidence` REAL NOT NULL,
                        PRIMARY KEY(`alias_key`),
                        FOREIGN KEY(`artist_id`) REFERENCES `artists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_artist_aliases_artist_id` ON `artist_aliases` (`artist_id`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `artist_index_state` (
                        `id` INTEGER NOT NULL,
                        `index_version` INTEGER NOT NULL,
                        `last_processed_song_id` INTEGER NOT NULL,
                        `is_complete` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
