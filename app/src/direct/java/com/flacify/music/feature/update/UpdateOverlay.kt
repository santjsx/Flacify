package com.flacify.music.feature.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flacify.music.core.update.AppUpdater
import com.flacify.music.core.update.UpdateState

/** Full-canvas GitHub OTA update overlay for direct sideload builds. */
@Composable
fun UpdateOverlay(
    appUpdater: AppUpdater,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val otaUpdateManager = appUpdater.otaUpdateManager
    val updateState by otaUpdateManager.state.collectAsStateWithLifecycle()

    LaunchedEffect(updateState) {
        when (val st = updateState) {
            is UpdateState.UpToDate -> {
                onShowToast("You're up to date (v${st.currentVersion})")
                otaUpdateManager.dismiss()
            }
            is UpdateState.Error -> if (st.isManualCheck && st.release == null) {
                onShowToast(st.message)
                otaUpdateManager.dismiss()
            }
            else -> Unit
        }
    }

    val showUpdatePanel = when (val st = updateState) {
        is UpdateState.UpdateAvailable,
        is UpdateState.Downloading,
        is UpdateState.Verifying,
        is UpdateState.PermissionRequired,
        is UpdateState.ReadyToInstall -> true
        is UpdateState.Error -> st.release != null
        else -> false
    }
    if (showUpdatePanel) {
        UpdatePanel(
            state = updateState,
            onStartDownload = otaUpdateManager::startDownload,
            onCancelDownload = otaUpdateManager::cancelDownload,
            onInstall = { otaUpdateManager.installUpdate(context) },
            onSnooze = otaUpdateManager::snooze,
            onSkip = otaUpdateManager::skipVersion,
            onRetryCheck = { otaUpdateManager.checkForUpdates(manual = true) },
            onDismiss = otaUpdateManager::dismiss
        )
    }
}
