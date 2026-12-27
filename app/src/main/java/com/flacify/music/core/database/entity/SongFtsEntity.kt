package com.flacify.music.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4

/**
 * External-content FTS4 virtual table backed by [SongEntity].
 * Room automatically maintains INSERT/UPDATE/DELETE sync triggers for
 * O(log n) prefix search instead of O(N) LIKE '%query%' full-table scans.
 */
@Fts4(contentEntity = SongEntity::class)
@Entity(tableName = "songs_fts")
data class SongFtsEntity(
    val title: String,
    @ColumnInfo(name = "artist_name")
    val artistName: String,
    @ColumnInfo(name = "album_title")
    val albumTitle: String
)
