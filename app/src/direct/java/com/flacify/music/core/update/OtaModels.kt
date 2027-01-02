package com.flacify.music.core.update

import androidx.compose.runtime.Immutable

@Immutable
data class ReleaseAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val contentType: String = ""
)

@Immutable
data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val changelog: String,
    val publishedAt: String,
    val htmlUrl: String,
    val isPrerelease: Boolean,
    val isForceUpdate: Boolean,
    val apkAsset: ReleaseAsset,
    val checksumAsset: ReleaseAsset?,
    val inlineSha256: String?
)

@Immutable
data class DownloadProgress(
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val percent: Int = 0,
    val bytesPerSecond: Long = 0L,
    val etaSeconds: Long? = null
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data class Checking(val manual: Boolean) : UpdateState
    data class UpToDate(val currentVersion: String) : UpdateState
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateState
    data class Downloading(
        val release: ReleaseInfo,
        val progress: DownloadProgress
    ) : UpdateState
    data class Verifying(val release: ReleaseInfo) : UpdateState
    data class PermissionRequired(
        val release: ReleaseInfo,
        val apkPath: String
    ) : UpdateState
    data class ReadyToInstall(
        val release: ReleaseInfo,
        val apkPath: String
    ) : UpdateState
    data class Error(
        val message: String,
        val release: ReleaseInfo? = null,
        val canRetry: Boolean = true,
        val isManualCheck: Boolean = false
    ) : UpdateState
}
