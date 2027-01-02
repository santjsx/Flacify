package com.flacify.music.core.update

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Direct GitHub sideload distribution wrapper around [OtaUpdateManager].
 */
@Singleton
class AppUpdater @Inject constructor(
    internal val otaUpdateManager: OtaUpdateManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val isChecking: StateFlow<Boolean> = otaUpdateManager.state
        .map { it is UpdateState.Checking }
        .stateIn(scope, SharingStarted.Eagerly, false)

    val betaChannel: Flow<Boolean> = otaUpdateManager.betaChannel

    fun onAppStart() {
        otaUpdateManager.cleanupStaleFiles()
        otaUpdateManager.checkForUpdates(manual = false)
    }

    fun onAppResumed(context: Context) {
        otaUpdateManager.onAppResumed(context)
    }

    fun checkForUpdates() {
        otaUpdateManager.checkForUpdates(manual = true)
    }

    fun toggleBetaChannel() {
        scope.launch {
            val enabled = otaUpdateManager.betaChannel.first()
            otaUpdateManager.setBetaChannel(!enabled)
        }
    }
}
