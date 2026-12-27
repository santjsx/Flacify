package com.flacify.music.feature.more

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.flacify.music.core.data.artist.artwork.ArtistArtworkManager
import com.flacify.music.core.data.repository.SongRepository
import com.flacify.music.core.data.repository.ThemeMode
import com.flacify.music.core.data.repository.UserPreferencesRepository
import com.flacify.music.core.designsystem.theme.AuraTheme
import com.flacify.music.core.model.ArtistImageCredit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class MoreViewModel @Inject constructor(
    private val songRepository: SongRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val artistArtworkManager: ArtistArtworkManager
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = userPreferencesRepository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val auraTheme: StateFlow<AuraTheme> = userPreferencesRepository.auraTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuraTheme.COBALT_AURA)

    val minTrackDurationSec: StateFlow<Int> = userPreferencesRepository.minTrackDurationSec
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 15)

    val downloadArtistImagesEnabled: StateFlow<Boolean> = userPreferencesRepository.downloadArtistImagesEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val artistImagesWifiOnly: StateFlow<Boolean> = userPreferencesRepository.artistImagesWifiOnly
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val artistImageCredits: StateFlow<List<ArtistImageCredit>> = artistArtworkManager.imageCredits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val songCount: StateFlow<Int> = songRepository.getSongCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val albumCount: StateFlow<Int> = songRepository.getAlbumCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val artistCount: StateFlow<Int> = songRepository.getArtistCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.setThemeMode(mode)
        }
    }

    fun setAuraTheme(theme: AuraTheme) {
        viewModelScope.launch {
            userPreferencesRepository.setAuraTheme(theme)
        }
    }

    fun setMinTrackDurationSec(seconds: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setMinTrackDurationSec(seconds)
        }
    }

    fun setDownloadArtistImagesEnabled(enabled: Boolean) {
        if (!enabled) {
            artistArtworkManager.cancelAllActiveDownloads()
        }
        viewModelScope.launch {
            userPreferencesRepository.setDownloadArtistImagesEnabled(enabled)
        }
    }

    fun setArtistImagesWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setArtistImagesWifiOnly(wifiOnly)
        }
    }

    suspend fun clearDownloadedArtistImages() = withContext(Dispatchers.IO) {
        artistArtworkManager.clearAllDownloadedArtwork()
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    suspend fun clearArtworkCache(context: Context) = withContext(Dispatchers.IO) {
        Coil.imageLoader(context).diskCache?.clear()
        Coil.imageLoader(context).memoryCache?.clear()
    }
}
