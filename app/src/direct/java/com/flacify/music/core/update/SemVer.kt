package com.flacify.music.core.update

import java.net.URI

/**
 * Pure Kotlin helpers for strict SemVer 2.0.0 comparison, force-update detection,
 * SHA-256 extraction, ABI-aware APK selection, and HTTPS host validation.
 */
data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val prerelease: List<String> = emptyList()
) : Comparable<SemVer> {

    override fun compareTo(other: SemVer): Int {
        major.compareTo(other.major).let { if (it != 0) return it }
        minor.compareTo(other.minor).let { if (it != 0) return it }
        patch.compareTo(other.patch).let { if (it != 0) return it }

        if (prerelease.isEmpty() && other.prerelease.isEmpty()) return 0
        if (prerelease.isEmpty()) return 1 // 2.0.0 > 2.0.0-beta.1
        if (other.prerelease.isEmpty()) return -1

        val count = minOf(prerelease.size, other.prerelease.size)
        for (i in 0 until count) {
            val a = prerelease[i]
            val b = other.prerelease[i]
            if (a == b) continue
            val aNum = a.toLongOrNull()
            val bNum = b.toLongOrNull()
            return when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1 // numeric identifiers have lower precedence
                bNum != null -> 1
                else -> a.compareTo(b)
            }
        }
        return prerelease.size.compareTo(other.prerelease.size)
    }

    companion object {
        private val SEMVER_REGEX = Regex(
            """^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$"""
        )

        fun parse(raw: String): SemVer? {
            val match = SEMVER_REGEX.matchEntire(raw.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: 0
            val patch = match.groupValues[3].toIntOrNull() ?: 0
            val pre = match.groupValues[4]
                .takeIf { it.isNotBlank() }
                ?.split('.')
                ?.filter { it.isNotBlank() }
                ?: emptyList()
            return SemVer(major, minor, patch, pre)
        }

        fun isNewer(candidate: String, current: String): Boolean {
            val c = parse(candidate) ?: return false
            val cur = parse(current) ?: return false
            return c > cur
        }
    }
}

object OtaSecurity {
    private val HEX_64_REGEX = Regex("""\b([0-9a-fA-F]{64})\b""")
    private val INLINE_SHA_REGEX = Regex("""(?i)\bSHA-?256\s*:\**\s*`?([0-9a-fA-F]{64})`?""")
    private val FORCE_TAG_REGEX = Regex("""(?i)\[FORCE_UPDATE\]""")
    private val MIN_SUPPORTED_REGEX = Regex(
        """(?i)min_supported_version\s*:\s*`?[vV]?([0-9]+(?:\.[0-9]+){1,2}(?:-[0-9A-Za-z.-]+)?)`?"""
    )

    fun isTrustedHttpsUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        // Reject userinfo tricks like https://github.com@evil.com/
        if (!uri.rawUserInfo.isNullOrEmpty()) return false
        val host = uri.host?.lowercase() ?: return false
        return host in OtaConfig.ALLOWED_HOSTS
    }

    fun isForceUpdate(releaseBody: String, installedVersion: String): Boolean {
        if (FORCE_TAG_REGEX.containsMatchIn(releaseBody)) return true
        val minVer = MIN_SUPPORTED_REGEX.find(releaseBody)?.groupValues?.get(1) ?: return false
        return SemVer.isNewer(candidate = minVer, current = installedVersion)
    }

    fun extractInlineSha256(releaseBody: String): String? {
        return INLINE_SHA_REGEX.find(releaseBody)?.groupValues?.get(1)?.lowercase()
    }

    /**
     * Parses a `<hash>  <filename>` or bare `<hash>` checksum file for the target APK asset.
     */
    fun parseChecksumForAsset(checksumFileContent: String, assetName: String): String? {
        val targetLower = assetName.lowercase()
        val lines = checksumFileContent.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return null

        for (line in lines) {
            val parts = line.split(Regex("""\s+"""), limit = 2)
            val hash = parts.firstOrNull()?.takeIf { HEX_64_REGEX.matches(it) }?.lowercase() ?: continue
            if (parts.size == 1) {
                return hash
            }
            val filePart = parts[1].trimStart('*', '.', '/').lowercase()
            if (filePart == targetLower || filePart.endsWith("/$targetLower")) {
                return hash
            }
        }
        return null
    }

    /**
     * Selects the best APK asset matching device ABIs in priority order.
     */
    fun selectApkAsset(assets: List<ReleaseAsset>, supportedAbis: List<String>): ReleaseAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null

        for (abi in supportedAbis) {
            val match = apks.firstOrNull { it.name.contains(abi, ignoreCase = true) }
            if (match != null) return match
        }

        // Prefer universal or canonical product APK over unrelated ABI-specific builds
        apks.firstOrNull { it.name.contains("universal", ignoreCase = true) }?.let { return it }
        val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        val generic = apks.filter { apk -> knownAbis.none { apk.name.contains(it, ignoreCase = true) } }
        return generic.firstOrNull { it.name.equals("Flacify.apk", ignoreCase = true) }
            ?: generic.firstOrNull { it.name.contains("release", ignoreCase = true) }
            ?: generic.firstOrNull()
    }

    fun selectChecksumAsset(assets: List<ReleaseAsset>, apkName: String): ReleaseAsset? {
        val exact = "$apkName.sha256"
        return assets.firstOrNull { it.name.equals(exact, ignoreCase = true) }
            ?: assets.firstOrNull { it.name.equals("checksums.txt", ignoreCase = true) }
            ?: assets.firstOrNull { it.name.equals("SHA256SUMS", ignoreCase = true) }
            ?: assets.firstOrNull { it.name.equals("SHA256SUMS.txt", ignoreCase = true) }
            ?: assets.firstOrNull { it.name.endsWith(".sha256", ignoreCase = true) }
    }

    fun sanitizeFilename(name: String): String {
        val base = name.substringAfterLast('/').substringAfterLast('\\')
        return base.replace(Regex("""[^A-Za-z0-9._-]"""), "_").ifBlank { "update.apk" }
    }
}
