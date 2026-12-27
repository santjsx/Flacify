package com.flacify.music.feature.more

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import com.flacify.music.core.data.repository.SongRepository
import com.flacify.music.core.data.repository.ThemeMode
import com.flacify.music.core.data.repository.UserPreferencesRepository
import com.flacify.music.core.designsystem.theme.AuraTheme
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
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = userPreferencesRepository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val auraTheme: StateFlow<AuraTheme> = userPreferencesRepository.auraTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuraTheme.COBALT_AURA)

    val minTrackDurationSec: StateFlow<Int> = userPreferencesRepository.minTrackDurationSec
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 15)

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

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    suspend fun clearArtworkCache(context: Context) = withContext(Dispatchers.IO) {
        Coil.imageLoader(context).diskCache?.clear()
        Coil.imageLoader(context).memoryCache?.clear()
    }
}
