package com.flacify.music.core.update

/**
 * Central configuration for GitHub Releases OTA updates.
 * Zero hardcoded tokens or credentials.
 */
object OtaConfig {
    const val GITHUB_OWNER = "santhoshh-r"
    const val GITHUB_REPO = "Flacify"

    const val API_BASE = "https://api.github.com"
    const val GITHUB_API_VERSION = "2022-11-28"
    const val USER_AGENT = "Flacify-Android-Updater/1.0"

    /** Background silent check cooldown (6 hours). Manual checks bypass this. */
    const val CHECK_COOLDOWN_MS = 6L * 60L * 60L * 1000L

    /** "Later" snooze duration (24 hours). Ignored for [FORCE_UPDATE] releases. */
    const val SNOOZE_DURATION_MS = 24L * 60L * 60L * 1000L

    /** Enforce SHA-256 verification before launching the Android Package Installer. */
    const val REQUIRE_CHECKSUM = true

    const val CONNECT_TIMEOUT_MS = 15_000
    const val READ_TIMEOUT_MS = 30_000
    const val MAX_REDIRECTS = 5
    const val STREAM_BUFFER_BYTES = 8 * 1024
    const val PROGRESS_THROTTLE_MS = 90L
    const val UPDATES_CACHE_SUBDIR = "updates"

    val ALLOWED_HOSTS: Set<String> = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    val latestReleaseUrl: String
        get() = "$API_BASE/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    val releasesListUrl: String
        get() = "$API_BASE/repos/$GITHUB_OWNER/$GITHUB_REPO/releases?per_page=10"
}
