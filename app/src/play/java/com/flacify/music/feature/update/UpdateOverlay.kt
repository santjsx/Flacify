package com.flacify.music.feature.update

import androidx.compose.runtime.Composable
import com.flacify.music.core.update.AppUpdater

/** No-op overlay for Google Play builds. */
@Composable
fun UpdateOverlay(
    appUpdater: AppUpdater,
    onShowToast: (String) -> Unit
) = Unit
