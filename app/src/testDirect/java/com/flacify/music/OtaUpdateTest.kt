package com.flacify.music

import com.flacify.music.core.update.OtaSecurity
import com.flacify.music.core.update.ReleaseAsset
import com.flacify.music.core.update.SemVer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaUpdateTest {

    @Test
    fun semVer_comparesNumericallyNotLexicographically() {
        assertTrue(SemVer.isNewer("v1.10.0", "1.9.2"))
        assertFalse(SemVer.isNewer("v1.9.2", "1.10.0"))
        assertFalse(SemVer.isNewer("v2.0.0", "2.0.0"))
        assertTrue(SemVer.isNewer("V2.2.1", "2.2.0"))
    }

    @Test
    fun semVer_handlesPrereleasePrecedence() {
        assertTrue(SemVer.isNewer("v2.0.0", "2.0.0-beta.1"))
        assertFalse(SemVer.isNewer("v2.0.0-beta.1", "2.0.0"))
        assertTrue(SemVer.isNewer("v2.0.0-beta.10", "2.0.0-beta.2"))
        assertFalse(SemVer.isNewer("invalid", "1.0.0"))
    }

    @Test
    fun forceUpdate_detectsTagAndMinSupportedVersion() {
        assertTrue(OtaSecurity.isForceUpdate("Critical fix\n[FORCE_UPDATE]", "2.2.0"))
        assertTrue(OtaSecurity.isForceUpdate("min_supported_version: 2.3.0", "2.2.0"))
        assertFalse(OtaSecurity.isForceUpdate("min_supported_version: 2.2.0", "2.2.0"))
        assertFalse(OtaSecurity.isForceUpdate("min_supported_version: 2.1.0", "2.2.0"))
    }

    @Test
    fun urlAllowlist_acceptsOnlyTrustedGitHubHttpsHosts() {
        assertTrue(OtaSecurity.isTrustedHttpsUrl("https://api.github.com/repos/santhoshh-r/Flacify/releases/latest"))
        assertTrue(OtaSecurity.isTrustedHttpsUrl("https://github.com/santhoshh-r/Flacify/releases/download/v2.2.0/Flacify.apk"))
        assertTrue(OtaSecurity.isTrustedHttpsUrl("https://objects.githubusercontent.com/some/path"))
        assertTrue(OtaSecurity.isTrustedHttpsUrl("https://release-assets.githubusercontent.com/some/path"))

        assertFalse(OtaSecurity.isTrustedHttpsUrl("http://github.com/santhoshh-r/Flacify/releases/download/v2.2.0/Flacify.apk"))
        assertFalse(OtaSecurity.isTrustedHttpsUrl("https://evil-github.com/Flacify.apk"))
        assertFalse(OtaSecurity.isTrustedHttpsUrl("https://github.com.evil.com/Flacify.apk"))
        assertFalse(OtaSecurity.isTrustedHttpsUrl("https://github.com@evil.com/Flacify.apk"))
        assertFalse(OtaSecurity.isTrustedHttpsUrl("not a url"))
    }

    @Test
    fun checksum_parsesInlineAndCompanionFiles() {
        val hash = "82d09cd62c2e9c476702f3ae854bf0589a4a4cbcda578a7ac75117b9ab8347e7"
        assertEquals(hash, OtaSecurity.extractInlineSha256("- **SHA-256:** `$hash`"))
        assertEquals(hash, OtaSecurity.parseChecksumForAsset("$hash  Flacify.apk\n", "Flacify.apk"))
        assertEquals(hash, OtaSecurity.parseChecksumForAsset(hash, "Flacify.apk"))
        assertNull(OtaSecurity.parseChecksumForAsset("$hash  other.apk\n", "Flacify.apk"))
    }

    @Test
    fun assetSelector_prefersMatchingAbiThenUniversalThenCanonical() {
        val arm64 = ReleaseAsset("Flacify-arm64-v8a.apk", "https://github.com/a", 10L)
        val armv7 = ReleaseAsset("Flacify-armeabi-v7a.apk", "https://github.com/b", 10L)
        val universal = ReleaseAsset("Flacify-universal.apk", "https://github.com/c", 10L)
        val canonical = ReleaseAsset("Flacify.apk", "https://github.com/d", 10L)

        assertEquals(arm64, OtaSecurity.selectApkAsset(listOf(armv7, universal, arm64), listOf("arm64-v8a", "armeabi-v7a")))
        assertEquals(universal, OtaSecurity.selectApkAsset(listOf(arm64, universal), listOf("x86_64")))
        assertEquals(canonical, OtaSecurity.selectApkAsset(listOf(arm64, canonical), listOf("x86_64")))
        assertNull(OtaSecurity.selectApkAsset(listOf(ReleaseAsset("notes.txt", "https://github.com/e", 1L)), listOf("arm64-v8a")))
    }

    @Test
    fun sanitizeFilename_stripsPathTraversal() {
        assertEquals("Flacify.apk", OtaSecurity.sanitizeFilename("../../Flacify.apk"))
        assertEquals("Flacify_v2.2.0.apk", OtaSecurity.sanitizeFilename("Flacify v2.2.0.apk"))
    }
}
