package com.flacify.music.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.flacify.music.core.database.dao.LyricsDao
import com.flacify.music.core.database.dao.PlaylistDao
import com.flacify.music.core.database.dao.SongDao
import com.flacify.music.core.database.entity.PlaylistEntity
import com.flacify.music.core.database.entity.PlaylistTrackEntity
import com.flacify.music.core.database.entity.SongEntity
import com.flacify.music.core.database.entity.SongFtsEntity
import com.flacify.music.core.database.entity.SongLyricsEntity

@Database(
    entities = [
        SongEntity::class,
        SongFtsEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        SongLyricsEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class FlacifyDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsDao(): LyricsDao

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
    }
}
