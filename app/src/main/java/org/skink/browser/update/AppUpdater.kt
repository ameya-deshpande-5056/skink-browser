package org.skink.browser.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CancellationException
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.skink.browser.BuildConfig
import java.io.File
import java.security.MessageDigest

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val name: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val assets: List<GitHubAsset> = emptyList()
)

@Serializable
data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
    val size: Long = 0
)

sealed interface UpdateCheckResult {
    data class Available(
        val version: String,
        val apkAsset: GitHubAsset,
        val expectedSha256: String
    ) : UpdateCheckResult

    data object UpToDate : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Checks GitHub Releases for ABI-matched signed APK updates, verifies SHA-256 and
 * signing certificate before invoking Android's PackageInstaller.
 */
class AppUpdater(
    private val context: Context,
    private val http: OkHttpClient = OkHttpClient()
) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile private var updateCancelled = false
    @Volatile private var currentCall: Call? = null

    fun cancelUpdateDownload() {
        updateCancelled = true
        currentCall?.cancel()
    }

    companion object {
        private const val SIXTY_DAYS_MS = 60L * 24L * 60L * 60L * 1000L

        fun isBuildStale(
            buildTimestampMs: Long = BuildConfig.BUILD_TIMESTAMP_MS,
            nowMs: Long = System.currentTimeMillis()
        ): Boolean = (nowMs - buildTimestampMs) > SIXTY_DAYS_MS

        fun selectAbiAsset(assets: List<GitHubAsset>, supportedAbis: Array<String> = Build.SUPPORTED_ABIS): GitHubAsset? {
            val supported = setOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
            val primaryAbi = supportedAbis.firstOrNull { it in supported }
            if (primaryAbi != null) {
                val abiPattern = Regex("(^|[-_])${Regex.escape(primaryAbi)}([-.]|$)", RegexOption.IGNORE_CASE)
                val matched = assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true) && abiPattern.containsMatchIn(it.name)
                }
                if (matched != null) return matched
            }
            return assets.firstOrNull {
                it.name.endsWith(".apk", ignoreCase = true) && it.name.contains("universal", ignoreCase = true)
            }
        }

        fun parseSha256Sums(text: String, assetName: String): String? {
            return text.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { line ->
                    val parts = line.split(Regex("\\s+"), limit = 2)
                    if (parts.size == 2 && parts[1].removePrefix("*") == assetName) {
                        parts[0].lowercase()
                    } else null
                }
                .firstOrNull()
        }

        fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
            val remote = remoteTag.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
            val current = currentVersion.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(remote.size, current.size)
            for (i in 0 until maxLen) {
                val r = remote.getOrElse(i) { 0 }
                val c = current.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }
    }

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .build()
            val body = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext UpdateCheckResult.Error("HTTP ${resp.code}")
                resp.body.string().ifEmpty { return@withContext UpdateCheckResult.Error("Empty response") }
            }
            val release = json.decodeFromString<GitHubRelease>(body)
            if (!isNewerVersion(release.tagName, BuildConfig.VERSION_NAME)) {
                return@withContext UpdateCheckResult.UpToDate
            }
            val apk = selectAbiAsset(release.assets)
                ?: return@withContext UpdateCheckResult.Error("No APK asset for device ABI")
            val sumsAsset = release.assets.firstOrNull { it.name.equals("SHA256SUMS.txt", ignoreCase = true) }
                ?: return@withContext UpdateCheckResult.Error("Release missing SHA256SUMS.txt")
            val sumsText = http.newCall(Request.Builder().url(sumsAsset.downloadUrl).build()).execute().use { r ->
                if (!r.isSuccessful) return@withContext UpdateCheckResult.Error("Failed to fetch SHA256SUMS.txt")
                r.body.string()
            }
            val sha = parseSha256Sums(sumsText, apk.name)
                ?: return@withContext UpdateCheckResult.Error("Checksum missing for ${apk.name}")
            UpdateCheckResult.Available(release.tagName, apk, sha)
        }.getOrElse { UpdateCheckResult.Error(it.message ?: "Update check failed") }
    }

    suspend fun downloadVerifyAndInstall(
        update: UpdateCheckResult.Available,
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    !context.packageManager.canRequestPackageInstalls()
                ) {
                    withContext(Dispatchers.Main) {
                        val intent = Intent(
                            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            android.net.Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    }
                    error("Allow installs from this source in Settings, then check for updates again.")
                }
                updateCancelled = false
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val apkFile = File(updatesDir, update.apkAsset.name)
                val call = http.newCall(Request.Builder().url(update.apkAsset.downloadUrl).build())
                currentCall = call
                try {
                    call.execute().use { resp ->
                        require(resp.isSuccessful) { "Download failed: HTTP ${resp.code}" }
                        val total = resp.body.contentLength()
                        val stream = resp.body.byteStream()
                        var downloaded = 0L
                        apkFile.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                if (updateCancelled) throw CancellationException("Update download canceled")
                                val read = stream.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                downloaded += read
                                onProgress(downloaded, if (total > 0) total else downloaded)
                            }
                        }
                    }
                    if (updateCancelled) throw CancellationException("Update download canceled")
                } finally {
                    currentCall = null
                }

                val actualSha = sha256Hex(apkFile)
                require(actualSha.equals(update.expectedSha256, ignoreCase = true)) {
                    "SHA-256 mismatch: expected ${update.expectedSha256}, got $actualSha"
                }

                require(verifyApkSigningCert(apkFile, BuildConfig.RELEASE_CERT_SHA256)) {
                    "Signing certificate mismatch; refusing to install."
                }

                installWithPackageInstaller(apkFile)
            }
        }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun verifyApkSigningCert(apkFile: File, expectedHex: String): Boolean {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val info = pm.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return false
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        } ?: return false
        val digest = MessageDigest.getInstance("SHA-256")
        return certs.any { sig ->
            val hex = digest.digest(sig.toByteArray()).joinToString("") { "%02X".format(it) }
            hex.equals(expectedHex, ignoreCase = true)
        }
    }

    private fun installWithPackageInstaller(apkFile: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("skink_update.apk", 0, apkFile.length()).use { out ->
                apkFile.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val intent = Intent(context, InstallResultReceiver::class.java)
            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, intent, piFlags)
            session.commit(pendingIntent.intentSender)
        }
    }
}
