package org.skink.browser.downloads

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileNotFoundException

/**
 * Builds read-only content URIs and chooser intents for downloaded files.
 * Storage problems (missing file, path outside the configured FileProvider roots)
 * are returned as failed Results instead of escaping into the UI.
 */
object DownloadFileActions {
    const val AUTHORITY_SUFFIX = ".fileprovider"

    fun authority(context: Context): String = "${context.packageName}$AUTHORITY_SUFFIX"

    fun contentUriForPath(context: Context, targetPath: String): Result<Uri> {
        val path = targetPath.trim()
        if (path.isEmpty()) return Result.failure(FileNotFoundException("File no longer exists"))
        if (path.startsWith("content://")) {
            val uri = runCatching { Uri.parse(path) }.getOrNull()
                ?: return Result.failure(FileNotFoundException("File no longer exists"))
            return if (isReadable(context, uri)) {
                Result.success(uri)
            } else {
                Result.failure(FileNotFoundException("File no longer exists"))
            }
        }
        val file = File(path)
        if (!file.exists() || !file.isFile) {
            return Result.failure(FileNotFoundException("File no longer exists"))
        }
        return runCatching {
            FileProvider.getUriForFile(context, authority(context), file)
        }.recoverCatching { error ->
            if (error is IllegalArgumentException) {
                throw IllegalStateException("File is outside the shared folders", error)
            }
            throw error
        }
    }

    fun openIntent(context: Context, targetPath: String, displayName: String = ""): Result<Intent> =
        contentUriForPath(context, targetPath).map { uri ->
            val mime = mimeTypeFor(targetPath, displayName)
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                clipData = ClipData.newUri(context.contentResolver, "download", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

    /**
     * Shares the local file when it still exists. A missing file falls back to sharing
     * the source URL as text so the action never crashes or opens a broken stream.
     */
    fun shareIntent(
        context: Context,
        url: String,
        targetPath: String,
        displayName: String = ""
    ): Result<Intent> {
        val localUri = if (targetPath.isNotBlank()) {
            contentUriForPath(context, targetPath).getOrNull()
        } else null
        if (localUri != null) {
            return Result.success(
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeTypeFor(targetPath, displayName)
                    putExtra(Intent.EXTRA_STREAM, localUri)
                    clipData = ClipData.newUri(context.contentResolver, "download", localUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            )
        }
        if (url.isNotBlank()) {
            return Result.success(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, url)
                }
            )
        }
        return Result.failure(FileNotFoundException("File no longer exists"))
    }

    fun open(context: Context, targetPath: String, displayName: String = ""): Result<Unit> =
        openIntent(context, targetPath, displayName).mapCatching { launchChooser(context, it, "Open with") }

    fun share(context: Context, url: String, targetPath: String, displayName: String = ""): Result<Unit> =
        shareIntent(context, url, targetPath, displayName).mapCatching { launchChooser(context, it, "Share download") }

    private fun launchChooser(context: Context, intent: Intent, title: String) {
        try {
            val chooser = Intent.createChooser(intent, title)
            if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: ActivityNotFoundException) {
            throw IllegalStateException("No app can open this file", e)
        }
    }

    private fun isReadable(context: Context, uri: Uri): Boolean {
        if (uri.scheme != "content") return false
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    private fun mimeTypeFor(targetPath: String, displayName: String): String {
        val name = displayName.trim().ifBlank {
            if (targetPath.startsWith("content://")) "" else File(targetPath).name
        }
        if (name.isBlank()) return "*/*"
        return DownloadCategories.mimeTypeForName(name)
    }
}
