package com.flacify.music.core.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.flacify.music.core.designsystem.theme.AuraTheme
import com.flacify.music.core.model.AlbumSortOption
import com.flacify.music.core.model.ArtistDetailSortOption
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "flacify_user_preferences")

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

interface UserPreferencesRepository {
    val themeMode: Flow<ThemeMode>
    val auraTheme: Flow<AuraTheme>
    val minTrackDurationSec: Flow<Int>
    val gaplessEnabled: Flow<Boolean>
    val albumSortOption: Flow<AlbumSortOption>
    val downloadArtistImagesEnabled: Flow<Boolean>
    val artistImagesWifiOnly: Flow<Boolean>
    val artistDetailSortOption: Flow<ArtistDetailSortOption>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setAuraTheme(theme: AuraTheme)
    suspend fun setMinTrackDurationSec(seconds: Int)
    suspend fun setGaplessEnabled(enabled: Boolean)
    suspend fun setAlbumSortOption(option: AlbumSortOption)
    suspend fun setDownloadArtistImagesEnabled(enabled: Boolean)
    suspend fun setArtistImagesWifiOnly(enabled: Boolean)
    suspend fun setArtistDetailSortOption(option: ArtistDetailSortOption)
}

@Singleton
class UserPreferencesRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : UserPreferencesRepository {

    private object PreferencesKeys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AURA_THEME = stringPreferencesKey("aura_theme")
        val MIN_TRACK_DURATION_SEC = intPreferencesKey("min_track_duration_sec")
        val GAPLESS_ENABLED = booleanPreferencesKey("gapless_enabled")
        val ALBUM_SORT_OPTION = stringPreferencesKey("album_sort_option")
        val DOWNLOAD_ARTIST_IMAGES = booleanPreferencesKey("download_artist_images_enabled")
        val ARTIST_IMAGES_WIFI_ONLY = booleanPreferencesKey("artist_images_wifi_only")
        val ARTIST_DETAIL_SORT_OPTION = stringPreferencesKey("artist_detail_sort_option")
    }

    override val themeMode: Flow<ThemeMode> = context.dataStore.data.map { preferences ->
        val modeStr = preferences[PreferencesKeys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        try {
            ThemeMode.valueOf(modeStr)
        } catch (_: Exception) {
            ThemeMode.SYSTEM
        }
    }

    override val auraTheme: Flow<AuraTheme> = context.dataStore.data.map { preferences ->
        val themeStr = preferences[PreferencesKeys.AURA_THEME] ?: AuraTheme.COBALT_AURA.name
        try {
            AuraTheme.valueOf(themeStr)
        } catch (_: Exception) {
            AuraTheme.COBALT_AURA
        }
    }

    override val minTrackDurationSec: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.MIN_TRACK_DURATION_SEC] ?: 15
    }

    override val gaplessEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.GAPLESS_ENABLED] ?: true
    }

    override val albumSortOption: Flow<AlbumSortOption> = context.dataStore.data.map { preferences ->
        val optionStr = preferences[PreferencesKeys.ALBUM_SORT_OPTION] ?: AlbumSortOption.TITLE_ASC.name
        try {
            AlbumSortOption.valueOf(optionStr)
        } catch (_: Exception) {
            AlbumSortOption.TITLE_ASC
        }
    }

    override val downloadArtistImagesEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.DOWNLOAD_ARTIST_IMAGES] ?: false
    }

    override val artistImagesWifiOnly: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.ARTIST_IMAGES_WIFI_ONLY] ?: true
    }

    override val artistDetailSortOption: Flow<ArtistDetailSortOption> = context.dataStore.data.map { preferences ->
        val optionStr = preferences[PreferencesKeys.ARTIST_DETAIL_SORT_OPTION] ?: ArtistDetailSortOption.TITLE.name
        try {
            ArtistDetailSortOption.valueOf(optionStr)
        } catch (_: Exception) {
            ArtistDetailSortOption.TITLE
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_MODE] = mode.name
        }
    }

    override suspend fun setAuraTheme(theme: AuraTheme) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.AURA_THEME] = theme.name
        }
    }

    override suspend fun setMinTrackDurationSec(seconds: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.MIN_TRACK_DURATION_SEC] = seconds
        }
    }

    override suspend fun setGaplessEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.GAPLESS_ENABLED] = enabled
        }
    }

    override suspend fun setAlbumSortOption(option: AlbumSortOption) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ALBUM_SORT_OPTION] = option.name
        }
    }

    override suspend fun setDownloadArtistImagesEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.DOWNLOAD_ARTIST_IMAGES] = enabled
        }
    }

    override suspend fun setArtistImagesWifiOnly(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ARTIST_IMAGES_WIFI_ONLY] = enabled
        }
    }

    override suspend fun setArtistDetailSortOption(option: ArtistDetailSortOption) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ARTIST_DETAIL_SORT_OPTION] = option.name
        }
    }
}
