package com.flacify.music.core.update

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.StatFs
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.flacify.music.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

private val Context.otaDataStore: DataStore<Preferences> by preferencesDataStore(name = "flacify_ota_preferences")

@Singleton
class OtaUpdateManager @Inject constructor(
    @ApplicationContext private val appContext: Context
) {
    private object Keys {
        val LAST_CHECK_MS = longPreferencesKey("last_check_ms")
        val LAST_ETAG = stringPreferencesKey("last_etag")
        val CACHED_RELEASE_JSON = stringPreferencesKey("cached_release_json")
        val SKIPPED_TAG = stringPreferencesKey("skipped_tag")
        val SNOOZED_UNTIL_MS = longPreferencesKey("snoozed_until_ms")
        val BETA_CHANNEL = booleanPreferencesKey("beta_channel")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val betaChannel: Flow<Boolean> = appContext.otaDataStore.data.map { it[Keys.BETA_CHANNEL] ?: false }
    val lastCheckedMs: Flow<Long> = appContext.otaDataStore.data.map { it[Keys.LAST_CHECK_MS] ?: 0L }

    @Volatile
    private var downloadJob: Job? = null

    @Volatile
    private var activeConnection: HttpURLConnection? = null

    @Volatile
    private var awaitingInstallPermission: Boolean = false

    @Volatile
    private var checkInFlight: Boolean = false

    private val updatesDir: File
        get() = File(appContext.cacheDir, OtaConfig.UPDATES_CACHE_SUBDIR).apply { mkdirs() }

    /**
     * Removes orphaned .part downloads and old APK installers once startup runs
     * (preserving only a verified APK actively awaiting install permission).
     */
    fun cleanupStaleFiles() {
        val activeState = _state.value
        val keepPath = when (activeState) {
            is UpdateState.PermissionRequired -> activeState.apkPath
            is UpdateState.ReadyToInstall -> activeState.apkPath
            else -> null
        }
        scope.launch {
            runCatching {
                val dir = File(appContext.cacheDir, OtaConfig.UPDATES_CACHE_SUBDIR)
                if (!dir.exists()) return@launch
                dir.listFiles()?.forEach { file ->
                    if (keepPath != null && file.absolutePath == keepPath) return@forEach
                    if (file.isFile) file.delete()
                }
            }
        }
    }

    fun setBetaChannel(enabled: Boolean) {
        scope.launch {
            appContext.otaDataStore.edit { prefs ->
                prefs[Keys.BETA_CHANNEL] = enabled
                // Clear ETag when switching endpoints so next check fetches fresh data
                prefs.remove(Keys.LAST_ETAG)
                prefs.remove(Keys.CACHED_RELEASE_JSON)
            }
        }
    }

    fun checkForUpdates(manual: Boolean = false) {
        if (checkInFlight) return
        val current = _state.value
        if (current is UpdateState.Downloading || current is UpdateState.Verifying) return

        checkInFlight = true
        scope.launch {
            try {
                val prefs = appContext.otaDataStore.data.first()
                val now = System.currentTimeMillis()
                val lastCheck = prefs[Keys.LAST_CHECK_MS] ?: 0L
                val isBeta = prefs[Keys.BETA_CHANNEL] ?: false

                if (!manual && (now - lastCheck) < OtaConfig.CHECK_COOLDOWN_MS) {
                    return@launch
                }

                if (!isNetworkAvailable()) {
                    if (manual) {
                        _state.value = UpdateState.Error(
                            message = "No internet connection.",
                            canRetry = true,
                            isManualCheck = true
                        )
                    }
                    return@launch
                }

                _state.value = UpdateState.Checking(manual = manual)

                val endpoint = if (isBeta) OtaConfig.releasesListUrl else OtaConfig.latestReleaseUrl
                val cachedEtag = prefs[Keys.LAST_ETAG]
                val cachedJson = prefs[Keys.CACHED_RELEASE_JSON]

                val response = fetchReleaseMetadata(endpoint, cachedEtag)
                val bodyJson: String? = when (response.statusCode) {
                    HttpURLConnection.HTTP_NOT_MODIFIED -> cachedJson
                    HttpURLConnection.HTTP_OK -> {
                        appContext.otaDataStore.edit {
                            it[Keys.LAST_CHECK_MS] = now
                            response.etag?.let { tag -> it[Keys.LAST_ETAG] = tag }
                            it[Keys.CACHED_RELEASE_JSON] = response.body
                        }
                        response.body
                    }
                    HttpURLConnection.HTTP_FORBIDDEN, 429 -> {
                        if (manual) {
                            _state.value = UpdateState.Error(
                                message = "GitHub rate limit reached. Try again later.",
                                canRetry = true,
                                isManualCheck = true
                            )
                        } else {
                            _state.value = UpdateState.Idle
                        }
                        return@launch
                    }
                    HttpURLConnection.HTTP_NOT_FOUND -> {
                        if (manual) {
                            _state.value = UpdateState.UpToDate(BuildConfig.VERSION_NAME)
                        } else {
                            _state.value = UpdateState.Idle
                        }
                        return@launch
                    }
                    else -> {
                        if (manual) {
                            _state.value = UpdateState.Error(
                                message = "Update check failed (HTTP ${response.statusCode}).",
                                canRetry = true,
                                isManualCheck = true
                            )
                        } else {
                            _state.value = UpdateState.Idle
                        }
                        return@launch
                    }
                }

                if (response.statusCode == HttpURLConnection.HTTP_NOT_MODIFIED) {
                    appContext.otaDataStore.edit { it[Keys.LAST_CHECK_MS] = now }
                }

                if (bodyJson.isNullOrBlank()) {
                    _state.value = if (manual) UpdateState.UpToDate(BuildConfig.VERSION_NAME) else UpdateState.Idle
                    return@launch
                }

                val release = parseBestRelease(bodyJson, isBeta)
                if (release == null) {
                    _state.value = if (manual) {
                        UpdateState.Error(
                            message = "No compatible Android APK found in the latest release.",
                            canRetry = false,
                            isManualCheck = true
                        )
                    } else {
                        UpdateState.Idle
                    }
                    return@launch
                }

                val isNewer = SemVer.isNewer(candidate = release.versionName, current = BuildConfig.VERSION_NAME)
                if (!isNewer) {
                    _state.value = if (manual) UpdateState.UpToDate(BuildConfig.VERSION_NAME) else UpdateState.Idle
                    return@launch
                }

                if (!manual && !release.isForceUpdate) {
                    val skippedTag = prefs[Keys.SKIPPED_TAG]
                    val snoozedUntil = prefs[Keys.SNOOZED_UNTIL_MS] ?: 0L
                    if (skippedTag == release.tagName || now < snoozedUntil) {
                        _state.value = UpdateState.Idle
                        return@launch
                    }
                }

                _state.value = UpdateState.UpdateAvailable(release)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Update check failed", e)
                _state.value = if (manual) {
                    UpdateState.Error(
                        message = "Couldn't check for updates. Check your connection.",
                        canRetry = true,
                        isManualCheck = true
                    )
                } else {
                    UpdateState.Idle
                }
            } finally {
                checkInFlight = false
            }
        }
    }

    fun startDownload(release: ReleaseInfo) {
        if (downloadJob?.isActive == true) return
        val asset = release.apkAsset

        if (!OtaSecurity.isTrustedHttpsUrl(asset.downloadUrl)) {
            _state.value = UpdateState.Error(
                message = "Blocked untrusted download URL.",
                release = release,
                canRetry = false
            )
            return
        }

        downloadJob = scope.launch {
            val safeName = OtaSecurity.sanitizeFilename(asset.name)
            val dir = updatesDir
            val partFile = File(dir, "$safeName.part")
            val finalFile = File(dir, safeName)

            try {
                // Disk-space preflight: require at least 2x asset size
                if (asset.sizeBytes > 0L) {
                    val availableBytes = StatFs(dir.absolutePath).availableBytes
                    val requiredBytes = asset.sizeBytes * 2L
                    if (availableBytes < requiredBytes) {
                        val neededMb = (requiredBytes / (1024L * 1024L)).coerceAtLeast(1L)
                        _state.value = UpdateState.Error(
                            message = "Need at least $neededMb MB free to download this update.",
                            release = release,
                            canRetry = true
                        )
                        return@launch
                    }
                }

                // Clear stale partial/final files for this asset before starting fresh
                if (partFile.exists()) partFile.delete()
                if (finalFile.exists()) finalFile.delete()

                _state.value = UpdateState.Downloading(
                    release = release,
                    progress = DownloadProgress(totalBytes = asset.sizeBytes)
                )

                val conn = openTrustedConnection(asset.downloadUrl, accept = "application/octet-stream")
                activeConnection = conn

                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        throw IOException("Download failed (HTTP $code)")
                    }

                    val contentLength = conn.contentLengthLong.takeIf { it > 0L } ?: asset.sizeBytes
                    val buffer = ByteArray(OtaConfig.STREAM_BUFFER_BYTES)
                    var downloaded = 0L
                    var lastEmitMs = 0L
                    var lastPercent = -1
                    var lastSampleMs = System.nanoTime() / 1_000_000L
                    var lastSampleBytes = 0L
                    var smoothedBps = 0L

                    conn.inputStream.use { input ->
                        FileOutputStream(partFile).use { output ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val nowMs = System.nanoTime() / 1_000_000L
                                val percent = if (contentLength > 0L) {
                                    ((downloaded * 100L) / contentLength).toInt().coerceIn(0, 100)
                                } else 0

                                val timeDelta = nowMs - lastEmitMs
                                if (timeDelta >= OtaConfig.PROGRESS_THROTTLE_MS || percent != lastPercent) {
                                    val speedWindowMs = (nowMs - lastSampleMs).coerceAtLeast(1L)
                                    if (speedWindowMs >= 200L) {
                                        val instantBps = ((downloaded - lastSampleBytes) * 1000L) / speedWindowMs
                                        smoothedBps = if (smoothedBps == 0L) instantBps else ((smoothedBps * 7L) + (instantBps * 3L)) / 10L
                                        lastSampleMs = nowMs
                                        lastSampleBytes = downloaded
                                    }
                                    val eta = if (smoothedBps > 0L && contentLength > downloaded) {
                                        (contentLength - downloaded) / smoothedBps
                                    } else null

                                    lastEmitMs = nowMs
                                    lastPercent = percent
                                    _state.value = UpdateState.Downloading(
                                        release = release,
                                        progress = DownloadProgress(
                                            bytesDownloaded = downloaded,
                                            totalBytes = contentLength,
                                            percent = percent,
                                            bytesPerSecond = smoothedBps,
                                            etaSeconds = eta
                                        )
                                    )
                                }
                            }
                            output.fd.sync()
                        }
                    }

                    // Integrity verification phase
                    _state.value = UpdateState.Verifying(release)

                    if (asset.sizeBytes > 0L && downloaded != asset.sizeBytes) {
                        partFile.delete()
                        _state.value = UpdateState.Error(
                            message = "Incomplete download (${downloaded} of ${asset.sizeBytes} bytes). Try again.",
                            release = release,
                            canRetry = true
                        )
                        return@launch
                    }

                    val expectedSha = resolveExpectedSha256(release)
                    if (expectedSha == null) {
                        if (OtaConfig.REQUIRE_CHECKSUM) {
                            Log.w(TAG, "No SHA-256 checksum published for ${release.tagName}")
                            partFile.delete()
                            _state.value = UpdateState.Error(
                                message = "Release checksum missing. Refusing unverified install.",
                                release = release,
                                canRetry = false
                            )
                            return@launch
                        } else {
                            Log.w(TAG, "WARNING: REQUIRE_CHECKSUM=false; skipping SHA-256 check for ${release.tagName}")
                        }
                    } else {
                        val actualSha = computeSha256(partFile)
                        if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                            partFile.delete()
                            _state.value = UpdateState.Error(
                                message = "Checksum verification failed. File deleted for safety.",
                                release = release,
                                canRetry = true
                            )
                            return@launch
                        }
                    }

                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }

                    if (canInstallPackages()) {
                        _state.value = UpdateState.ReadyToInstall(release, finalFile.absolutePath)
                    } else {
                        _state.value = UpdateState.PermissionRequired(release, finalFile.absolutePath)
                    }
                } finally {
                    conn.disconnect()
                    if (activeConnection === conn) activeConnection = null
                }
            } catch (e: CancellationException) {
                partFile.delete()
                _state.value = UpdateState.UpdateAvailable(release)
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Download error", e)
                partFile.delete()
                _state.value = UpdateState.Error(
                    message = e.message?.takeIf { it.isNotBlank() } ?: "Download failed. Check your connection.",
                    release = release,
                    canRetry = true
                )
            } finally {
                downloadJob = null
            }
        }
    }

    fun cancelDownload() {
        val job = downloadJob
        activeConnection?.disconnect()
        job?.cancel()
        val current = _state.value
        if (current is UpdateState.Downloading) {
            _state.value = UpdateState.UpdateAvailable(current.release)
        }
    }

    fun installUpdate(context: Context) {
        val current = _state.value
        val (release, apkPath) = when (current) {
            is UpdateState.ReadyToInstall -> current.release to current.apkPath
            is UpdateState.PermissionRequired -> current.release to current.apkPath
            else -> return
        }

        val apkFile = File(apkPath)
        if (!apkFile.exists()) {
            _state.value = UpdateState.Error(
                message = "Downloaded installer is missing. Download again.",
                release = release,
                canRetry = true
            )
            return
        }

        if (!canInstallPackages()) {
            awaitingInstallPermission = true
            _state.value = UpdateState.PermissionRequired(release, apkPath)
            openUnknownSourcesSettings(context)
            return
        }

        launchPackageInstaller(context, release, apkFile)
    }

    /**
     * Automatically resumes installation once the user returns from
     * Android's "Install unknown apps" permission screen.
     */
    fun onAppResumed(context: Context) {
        if (!awaitingInstallPermission) return
        val current = _state.value
        if (current !is UpdateState.PermissionRequired) {
            awaitingInstallPermission = false
            return
        }
        if (canInstallPackages()) {
            awaitingInstallPermission = false
            val apkFile = File(current.apkPath)
            if (apkFile.exists()) {
                launchPackageInstaller(context, current.release, apkFile)
            }
        }
    }

    fun snooze(release: ReleaseInfo) {
        if (release.isForceUpdate) return
        scope.launch {
            appContext.otaDataStore.edit {
                it[Keys.SNOOZED_UNTIL_MS] = System.currentTimeMillis() + OtaConfig.SNOOZE_DURATION_MS
            }
        }
        _state.value = UpdateState.Idle
    }

    fun skipVersion(release: ReleaseInfo) {
        if (release.isForceUpdate) return
        scope.launch {
            appContext.otaDataStore.edit {
                it[Keys.SKIPPED_TAG] = release.tagName
            }
        }
        _state.value = UpdateState.Idle
    }

    fun dismiss() {
        val current = _state.value
        if (current is UpdateState.UpdateAvailable && current.release.isForceUpdate) return
        if (current is UpdateState.Downloading && current.release.isForceUpdate) return
        if (current is UpdateState.Verifying) return
        if (current is UpdateState.PermissionRequired && current.release.isForceUpdate) return
        if (current is UpdateState.ReadyToInstall && current.release.isForceUpdate) return
        if (current is UpdateState.Downloading) cancelDownload()
        _state.value = UpdateState.Idle
    }

    private fun launchPackageInstaller(context: Context, release: ReleaseInfo, apkFile: File) {
        try {
            val contentUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            _state.value = UpdateState.ReadyToInstall(release, apkFile.absolutePath)
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch Package Installer", e)
            _state.value = UpdateState.Error(
                message = "Couldn't open Android installer.",
                release = release,
                canRetry = false
            )
        }
    }

    private fun openUnknownSourcesSettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Fallback to general settings if OEM stripped the direct intent
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private data class HttpResponse(val statusCode: Int, val body: String, val etag: String?)

    private fun fetchReleaseMetadata(url: String, etag: String?): HttpResponse {
        val conn = openTrustedConnection(
            initialUrl = url,
            accept = "application/vnd.github+json",
            includeGitHubHeaders = true,
            ifNoneMatch = etag
        )
        return try {
            val code = conn.responseCode
            val body = if (code == HttpURLConnection.HTTP_OK) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                ""
            }
            HttpResponse(code, body, conn.getHeaderField("ETag"))
        } finally {
            conn.disconnect()
        }
    }

    private fun openTrustedConnection(
        initialUrl: String,
        accept: String,
        includeGitHubHeaders: Boolean = false,
        ifNoneMatch: String? = null
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0

        while (redirects <= OtaConfig.MAX_REDIRECTS) {
            if (!OtaSecurity.isTrustedHttpsUrl(currentUrl)) {
                throw SecurityException("Untrusted update host")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false // Manual validation on every hop
                connectTimeout = OtaConfig.CONNECT_TIMEOUT_MS
                readTimeout = OtaConfig.READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", OtaConfig.USER_AGENT)
                if (includeGitHubHeaders && currentUrl.startsWith(OtaConfig.API_BASE)) {
                    setRequestProperty("X-GitHub-Api-Version", OtaConfig.GITHUB_API_VERSION)
                    if (!ifNoneMatch.isNullOrBlank()) {
                        setRequestProperty("If-None-Match", ifNoneMatch)
                    }
                }
            }

            val code = conn.responseCode
            if (code in 301..303 || code == 307 || code == 308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IOException("Redirect without Location header")
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
                continue
            }
            return conn
        }
        throw IOException("Too many redirects")
    }

    private fun parseBestRelease(rawJson: String, includePrerelease: Boolean): ReleaseInfo? {
        val supportedAbis = Build.SUPPORTED_ABIS.toList()
        val candidates = mutableListOf<ReleaseInfo>()

        val trimmed = rawJson.trimStart()
        if (trimmed.startsWith("[")) {
            val array = JSONArray(trimmed)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                parseReleaseObject(obj, includePrerelease, supportedAbis)?.let { candidates.add(it) }
            }
        } else {
            parseReleaseObject(JSONObject(trimmed), includePrerelease, supportedAbis)?.let { candidates.add(it) }
        }

        return candidates.maxWithOrNull { a, b ->
            val va = SemVer.parse(a.versionName)
            val vb = SemVer.parse(b.versionName)
            when {
                va != null && vb != null -> va.compareTo(vb)
                else -> a.versionName.compareTo(b.versionName)
            }
        }
    }

    private fun parseReleaseObject(
        obj: JSONObject,
        includePrerelease: Boolean,
        supportedAbis: List<String>
    ): ReleaseInfo? {
        if (obj.optBoolean("draft", false)) return null
        val isPre = obj.optBoolean("prerelease", false)
        if (isPre && !includePrerelease) return null

        val tag = obj.optString("tag_name").trim()
        if (tag.isEmpty()) return null
        val versionName = tag.removePrefix("v").removePrefix("V")
        if (SemVer.parse(versionName) == null) return null

        val body = obj.optString("body", "")
        val assetsArray = obj.optJSONArray("assets") ?: JSONArray()
        val assets = mutableListOf<ReleaseAsset>()
        for (i in 0 until assetsArray.length()) {
            val a = assetsArray.optJSONObject(i) ?: continue
            val url = a.optString("browser_download_url")
            if (url.isBlank() || !OtaSecurity.isTrustedHttpsUrl(url)) continue
            assets.add(
                ReleaseAsset(
                    name = a.optString("name"),
                    downloadUrl = url,
                    sizeBytes = a.optLong("size", 0L),
                    contentType = a.optString("content_type", "")
                )
            )
        }

        val apk = OtaSecurity.selectApkAsset(assets, supportedAbis) ?: return null
        val checksum = OtaSecurity.selectChecksumAsset(assets, apk.name)

        return ReleaseInfo(
            tagName = tag,
            versionName = versionName,
            title = obj.optString("name").ifBlank { "Flacify $tag" },
            changelog = body,
            publishedAt = obj.optString("published_at", "").take(10),
            htmlUrl = obj.optString("html_url", ""),
            isPrerelease = isPre,
            isForceUpdate = OtaSecurity.isForceUpdate(body, BuildConfig.VERSION_NAME),
            apkAsset = apk,
            checksumAsset = checksum,
            inlineSha256 = OtaSecurity.extractInlineSha256(body)
        )
    }

    private fun resolveExpectedSha256(release: ReleaseInfo): String? {
        release.checksumAsset?.let { checksumAsset ->
            if (OtaSecurity.isTrustedHttpsUrl(checksumAsset.downloadUrl)) {
                val conn = runCatching {
                    openTrustedConnection(checksumAsset.downloadUrl, accept = "text/plain")
                }.getOrNull()
                if (conn != null) {
                    try {
                        if (conn.responseCode in 200..299) {
                            val text = conn.inputStream.bufferedReader().use { it.readText() }
                            OtaSecurity.parseChecksumForAsset(text, release.apkAsset.name)?.let { return it }
                        }
                    } finally {
                        conn.disconnect()
                    }
                }
            }
        }
        return release.inlineSha256
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(OtaConfig.STREAM_BUFFER_BYTES)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "OtaUpdateManager"
    }
}
