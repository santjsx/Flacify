package com.flacify.music.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.flacify.music.core.database.FlacifyDatabase
import com.flacify.music.core.database.dao.ArtistDao
import com.flacify.music.core.database.dao.LyricsDao
import com.flacify.music.core.database.dao.PlaylistDao
import com.flacify.music.core.database.dao.SongDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAurelDatabase(
        @ApplicationContext context: Context
    ): FlacifyDatabase {
        return Room.databaseBuilder(
            context,
            FlacifyDatabase::class.java,
            "flacify.db"
        )
            .addMigrations(FlacifyDatabase.MIGRATION_2_3, FlacifyDatabase.MIGRATION_3_4)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    // Cap SQLite page cache at ~8 MB to prevent OOM on huge libraries
                    db.execSQL("PRAGMA cache_size = -8000;")
                    // Optimal durability/throughput tradeoff for WAL mode
                    db.execSQL("PRAGMA synchronous = NORMAL;")
                    // Keep transient sort/temp B-Trees in RAM instead of slow flash storage
                    db.execSQL("PRAGMA temp_store = MEMORY;")
                    // Enforce foreign key cascades for playlists & artist cross-refs
                    db.execSQL("PRAGMA foreign_keys = ON;")
                }
            })
            .build()
    }

    @Provides
    fun provideSongDao(database: FlacifyDatabase): SongDao = database.songDao()

    @Provides
    fun providePlaylistDao(database: FlacifyDatabase): PlaylistDao = database.playlistDao()

    @Provides
    fun provideLyricsDao(database: FlacifyDatabase): LyricsDao = database.lyricsDao()

    @Provides
    fun provideArtistDao(database: FlacifyDatabase): ArtistDao = database.artistDao()
}
