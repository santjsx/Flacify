package com.flacify.music

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.flacify.music.core.audio.equalizer.EqualizerController
import com.flacify.music.core.audio.timer.SleepTimerManager
import com.flacify.music.core.data.repository.PlaybackRepository
import com.flacify.music.core.data.repository.PlaylistRepository
import com.flacify.music.core.data.repository.SongRepository
import com.flacify.music.core.data.repository.ThemeMode
import com.flacify.music.core.data.repository.UserPreferencesRepository
import com.flacify.music.core.designsystem.theme.FlacifyTheme
import com.flacify.music.core.ui.navigation.NavigationScaffold
import com.flacify.music.core.update.AppUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var playbackRepository: PlaybackRepository

    @Inject
    lateinit var songRepository: SongRepository

    @Inject
    lateinit var sleepTimerManager: SleepTimerManager

    @Inject
    lateinit var equalizerController: EqualizerController

    @Inject
    lateinit var playlistRepository: PlaylistRepository

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var appUpdater: AppUpdater

    private var pendingScanAfterPermission = false
    private var hasRequestedAudioPermission = false

    private val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val audioGranted = permissions[audioPermission] == true || hasAudioPermission()
        val forceScan = pendingScanAfterPermission
        pendingScanAfterPermission = false
        if (audioGranted) {
            if (forceScan) {
                lifecycleScope.launch { songRepository.scanLibrary() }
            } else {
                triggerScanIfEmpty()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hasRequestedAudioPermission = savedInstanceState?.getBoolean(KEY_REQUESTED_AUDIO_PERM) ?: false
        enableEdgeToEdge()

        requestRequiredPermissions()
        appUpdater.onAppStart()

        setContent {
            val themeMode by userPreferencesRepository.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val auraTheme by userPreferencesRepository.auraTheme.collectAsStateWithLifecycle(
                initialValue = com.flacify.music.core.designsystem.theme.AuraTheme.COBALT_AURA
            )
            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                )
                onDispose {}
            }

            FlacifyTheme(darkTheme = isDark, auraTheme = auraTheme) {
                NavigationScaffold(
                    playbackRepository = playbackRepository,
                    songRepository = songRepository,
                    playlistRepository = playlistRepository,
                    sleepTimerManager = sleepTimerManager,
                    equalizerController = equalizerController,
                    appUpdater = appUpdater,
                    onRequestScan = ::requestAudioPermissionAndScan,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_REQUESTED_AUDIO_PERM, hasRequestedAudioPermission)
    }

    override fun onResume() {
        super.onResume()
        appUpdater.onAppResumed(this)
        if (pendingScanAfterPermission && hasAudioPermission()) {
            pendingScanAfterPermission = false
            lifecycleScope.launch { songRepository.scanLibrary() }
        }
    }

    private fun requestAudioPermissionAndScan(onGranted: () -> Unit) {
        if (hasAudioPermission()) {
            onGranted()
            return
        }
        pendingScanAfterPermission = true
        if (hasRequestedAudioPermission && !shouldShowRequestPermissionRationale(audioPermission)) {
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", packageName, null)
                    )
                )
            }
            return
        }
        hasRequestedAudioPermission = true
        permissionLauncher.launch(arrayOf(audioPermission))
    }

    private fun requestRequiredPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!hasAudioPermission()) {
                permissionsToRequest.add(Manifest.permission.READ_MEDIA_AUDIO)
                hasRequestedAudioPermission = true
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            if (!hasAudioPermission()) {
                permissionsToRequest.add(Manifest.permission.READ_EXTERNAL_STORAGE)
                hasRequestedAudioPermission = true
            }
        }

        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            triggerScanIfEmpty()
        }
    }

    private fun triggerScanIfEmpty() {
        lifecycleScope.launch {
            val count = songRepository.getSongCount().first()
            if (count == 0) {
                songRepository.scanLibrary()
            }
        }
    }

    companion object {
        private const val KEY_REQUESTED_AUDIO_PERM = "requested_audio_permission"
    }
}
