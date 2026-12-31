package org.skink.browser.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun selectAbiAsset_picksMatchingSplitApk() {
        val assets = listOf(
            GitHubAsset("skink-arm64-v8a-release.apk", "https://example.test/arm64.apk"),
            GitHubAsset("skink-armeabi-v7a-release.apk", "https://example.test/arm32.apk"),
            GitHubAsset("SHA256SUMS.txt", "https://example.test/sums.txt")
        )
        assertEquals(
            "skink-arm64-v8a-release.apk",
            AppUpdater.selectAbiAsset(assets, arrayOf("arm64-v8a", "armeabi-v7a"))?.name
        )
        assertEquals(
            "skink-armeabi-v7a-release.apk",
            AppUpdater.selectAbiAsset(assets, arrayOf("armeabi-v7a"))?.name
        )
        assertNull(AppUpdater.selectAbiAsset(assets, arrayOf("x86_64")))
    }

    @Test
    fun parseSha256Sums_extractsExactDigest() {
        val sums = """
            aaaa1111bbbb2222  skink-armeabi-v7a-release.apk
            cccc3333dddd4444 *skink-arm64-v8a-release.apk
        """.trimIndent()
        assertEquals("cccc3333dddd4444", AppUpdater.parseSha256Sums(sums, "skink-arm64-v8a-release.apk"))
        assertEquals("aaaa1111bbbb2222", AppUpdater.parseSha256Sums(sums, "skink-armeabi-v7a-release.apk"))
        assertNull(AppUpdater.parseSha256Sums(sums, "missing.apk"))
    }

    @Test
    fun isNewerVersion_comparesSemver() {
        assertTrue(AppUpdater.isNewerVersion("v0.2.0", "0.1.0"))
        assertTrue(AppUpdater.isNewerVersion("1.0.0", "0.9.9"))
        assertFalse(AppUpdater.isNewerVersion("0.1.0", "0.1.0"))
        assertFalse(AppUpdater.isNewerVersion("0.0.9", "0.1.0"))
    }

    @Test
    fun isBuildStale_flagsAfter60Days() {
        val now = 1_700_000_000_000L
        val fiftyNineDaysAgo = now - (59L * 24L * 3600L * 1000L)
        val sixtyOneDaysAgo = now - (61L * 24L * 3600L * 1000L)
        assertFalse(AppUpdater.isBuildStale(fiftyNineDaysAgo, now))
        assertTrue(AppUpdater.isBuildStale(sixtyOneDaysAgo, now))
    }
}
