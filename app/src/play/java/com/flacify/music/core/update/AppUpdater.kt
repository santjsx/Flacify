package com.flacify.music.core.update

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Play Store distribution implementation.
 * Updates are delivered exclusively by Google Play; zero self-update code or permissions.
 */
@Singleton
class AppUpdater @Inject constructor() {
    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()
    val betaChannel: Flow<Boolean> = flowOf(false)

    fun onAppStart() = Unit
    fun onAppResumed(context: Context) = Unit
    fun checkForUpdates() = Unit
    fun toggleBetaChannel() = Unit
}
