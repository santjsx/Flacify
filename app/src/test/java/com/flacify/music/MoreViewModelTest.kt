package com.flacify.music

import com.flacify.music.core.data.artist.artwork.ArtistArtworkManager
import com.flacify.music.core.data.repository.SongRepository
import com.flacify.music.core.data.repository.ThemeMode
import com.flacify.music.core.data.repository.UserPreferencesRepository
import com.flacify.music.feature.more.MoreViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MoreViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val songRepository: SongRepository = mockk(relaxed = true)
    private val userPreferencesRepository: UserPreferencesRepository = mockk(relaxed = true)
    private val artistArtworkManager: ArtistArtworkManager = mockk(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        coEvery { songRepository.getSongCount() } returns flowOf(500)
        coEvery { songRepository.getAlbumCount() } returns flowOf(50)
        coEvery { songRepository.getArtistCount() } returns flowOf(30)
        coEvery { userPreferencesRepository.themeMode } returns flowOf(ThemeMode.SYSTEM)
        coEvery { userPreferencesRepository.minTrackDurationSec } returns flowOf(15)
        coEvery { userPreferencesRepository.downloadArtistImagesEnabled } returns flowOf(false)
        coEvery { userPreferencesRepository.artistImagesWifiOnly } returns flowOf(true)
        coEvery { artistArtworkManager.imageCredits } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun themeMode_updatesSuccessfully() = runTest(testDispatcher) {
        val viewModel = MoreViewModel(songRepository, userPreferencesRepository, artistArtworkManager)
        viewModel.setThemeMode(ThemeMode.DARK)
        advanceUntilIdle()

        coVerify { userPreferencesRepository.setThemeMode(ThemeMode.DARK) }
    }

    @Test
    fun minTrackDuration_updatesSuccessfully() = runTest(testDispatcher) {
        val viewModel = MoreViewModel(songRepository, userPreferencesRepository, artistArtworkManager)
        viewModel.setMinTrackDurationSec(30)
        advanceUntilIdle()

        coVerify { userPreferencesRepository.setMinTrackDurationSec(30) }
    }

    @Test
    fun disablingArtistImagesCancelsOutstandingDownloads() = runTest(testDispatcher) {
        val viewModel = MoreViewModel(songRepository, userPreferencesRepository, artistArtworkManager)
        viewModel.setDownloadArtistImagesEnabled(false)
        advanceUntilIdle()

        coVerify { artistArtworkManager.cancelAllActiveDownloads() }
        coVerify { userPreferencesRepository.setDownloadArtistImagesEnabled(false) }
    }
}
