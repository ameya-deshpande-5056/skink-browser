package org.skink.browser.downloads

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Storage Access Framework (SAF) destination support for downloads.
 *
 * A selected folder is addressed only through its tree document URI and ContentResolver.
 * It is never treated as a normal filesystem path. File bytes are streamed to the
 * provider, so large files do not load into memory.
 */
enum class DownloadFolderPromptReason { FIRST_DOWNLOAD, ACCESS_LOST }

object DownloadFolderAccess {
    const val ACCESS_LOST_MESSAGE =
        "Download folder access was lost. Choose the folder again in Settings > Downloads."
    const val FOLDER_UNAVAILABLE_MESSAGE =
        "The selected download folder is unavailable. Choose another folder in Settings > Downloads."
    const val FOLDER_WRITE_BLOCKED_MESSAGE =
        "Android does not allow Skink to write to this folder. Choose another folder such as Downloads or Documents."
    const val PICKER_FAILED_MESSAGE =
        "Skink could not keep access to this folder. Choose another folder."

    private const val PERSIST_FLAGS =
        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

    enum class AccessStatus { APP_FOLDER, SAF_READY, ACCESS_LOST }

    data class LocationInfo(
        val treeUri: String,
        val label: String,
        val fallbackPath: String,
        val status: AccessStatus
    ) {
        val usesCustomFolder: Boolean get() = treeUri.isNotBlank()
        val accessLost: Boolean get() = status == AccessStatus.ACCESS_LOST
        val displayLabel: String
            get() = if (usesCustomFolder) label.ifBlank { "Selected folder" } else "App download folder"
        val displayPath: String
            get() = if (usesCustomFolder) treeUri else fallbackPath
    }

    data class PublishedDocument(val uri: Uri, val displayName: String)

    fun takePersistablePermission(context: Context, treeUri: Uri): Result<Unit> =
        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, PERSIST_FLAGS)
            if (!hasPersistedWritePermission(context, treeUri.toString())) {
                error(PICKER_FAILED_MESSAGE)
            }
        }.recoverCatching { error ->
            if (error is SecurityException) throw IllegalStateException(PICKER_FAILED_MESSAGE, error)
            throw error
        }

    fun releasePersistablePermission(context: Context, treeUri: String?) {
        val raw = treeUri?.trim().orEmpty()
        if (raw.isEmpty()) return
        runCatching {
            val uri = Uri.parse(raw)
            context.contentResolver.releasePersistableUriPermission(uri, PERSIST_FLAGS)
        }
    }

    fun hasPersistedWritePermission(context: Context, treeUri: String): Boolean {
        if (treeUri.isBlank()) return false
        return runCatching {
            context.contentResolver.persistedUriPermissions.any { permission ->
                permission.uri.toString() == treeUri && permission.isWritePermission
            }
        }.getOrDefault(false)
    }

    fun isTreeUsable(context: Context, treeUri: String): Boolean {
        if (treeUri.isBlank() || !hasPersistedWritePermission(context, treeUri)) return false
        return runCatching {
            val tree = Uri.parse(treeUri)
            val documentId = DocumentsContract.getTreeDocumentId(tree)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(tree, documentId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                Bundle(),
                null
            )?.use { cursor -> cursor.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    fun locationInfo(
        context: Context,
        treeUri: String,
        savedLabel: String,
        fallbackPath: String
    ): LocationInfo {
        val trimmed = treeUri.trim()
        if (trimmed.isEmpty()) {
            return LocationInfo("", "", fallbackPath, AccessStatus.APP_FOLDER)
        }
        val usable = isTreeUsable(context, trimmed)
        val label = savedLabel.trim().ifBlank {
            runCatching { displayName(context, Uri.parse(trimmed)) }.getOrDefault("Selected folder")
        }
        return LocationInfo(
            treeUri = trimmed,
            label = label,
            fallbackPath = fallbackPath,
            status = if (usable) AccessStatus.SAF_READY else AccessStatus.ACCESS_LOST
        )
    }

    fun treeUriToDirectory(context: Context, treeUri: String): File? {
        val trimmed = treeUri.trim()
        if (trimmed.isEmpty()) return null
        return runCatching {
            val uri = Uri.parse(trimmed)
            if (uri.scheme == "file") {
                uri.path?.let { File(it) }
            } else {
                val documentId = DocumentsContract.getTreeDocumentId(uri)
                val separator = documentId.indexOf(':')
                if (separator > 0) {
                    val volume = documentId.substring(0, separator)
                    val relative = documentId.substring(separator + 1).trimStart('/')
                    val base = if (volume == "primary") {
                        Environment.getExternalStorageDirectory()
                    } else {
                        File("/storage", volume)
                    }
                    if (relative.isEmpty()) base else File(base, relative)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    fun displayName(context: Context, treeUri: Uri): String {
        return runCatching {
            val documentId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
            val queried = context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                Bundle(),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
            queried?.takeIf { it.isNotBlank() }
                ?: documentId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Selected folder" }
        }.getOrDefault("Selected folder")
    }

    /**
     * Copies [source] into the selected SAF tree using a stream. The desired display
     * name and extension are kept. Existing files follow [policy] explicitly.
     */
    private val subfolderLock = Any()

    /**
     * Resolves or creates a single category subfolder under [rootDocId], synchronized to prevent
     * duplicate folders (e.g. `Videos (1)`) under concurrent downloads. Falls back to [rootDocId]
     * if the provider does not support directory creation or lookup fails.
     */
    private fun resolveTargetDirDocId(
        context: Context,
        tree: Uri,
        rootDocId: String,
        categorySubfolder: String?
    ): String {
        val folderName = categorySubfolder?.trim()?.takeIf { it.isNotEmpty() } ?: return rootDocId
        return synchronized(subfolderLock) {
            runCatching {
                val rootChildren = queryChildrenWithMime(context, tree, rootDocId)
                val existingDir = rootChildren.firstOrNull {
                    it.second.equals(folderName, ignoreCase = false) &&
                        it.third == DocumentsContract.Document.MIME_TYPE_DIR
                }
                if (existingDir != null) {
                    existingDir.first
                } else {
                    val rootUri = DocumentsContract.buildDocumentUriUsingTree(tree, rootDocId)
                    val created = DocumentsContract.createDocument(
                        context.contentResolver,
                        rootUri,
                        DocumentsContract.Document.MIME_TYPE_DIR,
                        folderName
                    ) ?: return@runCatching rootDocId
                    DocumentsContract.getDocumentId(created)
                }
            }.getOrDefault(rootDocId)
        }
    }

    private fun queryChildrenWithMime(context: Context, tree: Uri, parentDocId: String): List<Triple<String, String, String>> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val out = mutableListOf<Triple<String, String, String>>()
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val id = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else ""
                val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                if (id.isNotBlank() && name.isNotBlank()) {
                    out.add(Triple(id, name, mime))
                }
            }
        }
        return out
    }

    fun publishFile(
        context: Context,
        treeUri: String,
        source: File,
        desiredName: String,
        policy: FileConflictPolicy,
        categorySubfolder: String? = null
    ): Result<PublishedDocument> {
        if (treeUri.isBlank() || !hasPersistedWritePermission(context, treeUri)) {
            return Result.failure(IllegalStateException(ACCESS_LOST_MESSAGE))
        }
        if (!source.exists() || !source.isFile) {
            return Result.failure(FileNotFoundException("The downloaded file is missing"))
        }
        val tree = runCatching { Uri.parse(treeUri) }.getOrNull()
            ?: return Result.failure(IllegalStateException(FOLDER_UNAVAILABLE_MESSAGE))
        val resolver = context.contentResolver
        val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(tree) }
            .getOrElse { return Result.failure(IllegalStateException(FOLDER_UNAVAILABLE_MESSAGE, it)) }
        val targetDocId = resolveTargetDirDocId(context, tree, treeDocId, categorySubfolder)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(tree, targetDocId)
        val desired = DownloadCategories.safeSuggestedFilename(desiredName.ifBlank { source.name })

        val children = runCatching { queryChildren(context, tree, targetDocId) }
            .getOrElse { return Result.failure(mapStorageError(it)) }
        val existing = children.firstOrNull { it.second == desired }
        val existingNames = children.map { it.second }.toSet()

        val finalName: String
        val existingUri: Uri?
        when (policy) {
            FileConflictPolicy.SKIP -> {
                if (existing != null) {
                    return Result.failure(IllegalStateException("File already exists in the selected folder: $desired"))
                }
                finalName = desired
                existingUri = null
            }
            FileConflictPolicy.OVERWRITE -> {
                finalName = existing?.second ?: desired
                existingUri = existing?.let { DocumentsContract.buildDocumentUriUsingTree(tree, it.first) }
            }
            FileConflictPolicy.AUTO_RENAME -> {
                finalName = uniqueName(existingNames, desired)
                existingUri = null
            }
        }

        val createdNew = existingUri == null
        val targetUri = existingUri ?: runCatching {
            DocumentsContract.createDocument(
                resolver,
                parentUri,
                DownloadCategories.mimeTypeForName(finalName),
                finalName
            )
        }.getOrElse { return Result.failure(mapStorageError(it)) }
            ?: return Result.failure(IllegalStateException("Could not create a file in the selected folder."))

        val writeResult = runCatching {
            val mode = if (createdNew) "w" else "wt"
            val output = resolver.openOutputStream(targetUri, mode)
                ?: error("The selected folder did not open for writing.")
            output.use { out ->
                source.inputStream().use { input ->
                    input.copyTo(out, COPY_BUFFER_BYTES)
                }
            }
        }
        if (writeResult.isFailure) {
            if (createdNew) runCatching { DocumentsContract.deleteDocument(resolver, targetUri) }
            return Result.failure(mapStorageError(writeResult.exceptionOrNull() ?: IOException("Write failed")))
        }
        return Result.success(PublishedDocument(targetUri, finalName))
    }

    /**
     * Renames a content document and returns its new URI string. The extension is kept
     * if the user enters a name without one.
     */
    fun renameDocument(
        context: Context,
        uriString: String,
        newName: String,
        currentDisplayName: String
    ): Result<String> {
        if (!uriString.startsWith("content://")) {
            return Result.failure(IllegalStateException("This item cannot be renamed."))
        }
        val targetName = preserveExtension(currentDisplayName, newName)
        if (targetName.isBlank()) return Result.failure(IllegalStateException("Enter a file name."))
        val uri = Uri.parse(uriString)
        val resolver = context.contentResolver
        val viaDocuments = runCatching {
            DocumentsContract.renameDocument(resolver, uri, targetName)
        }.getOrNull()
        if (viaDocuments != null) return Result.success(viaDocuments.toString())

        val updated = runCatching {
            resolver.update(
                uri,
                ContentValues().apply { put(DocumentsContract.Document.COLUMN_DISPLAY_NAME, targetName) },
                null,
                null
            )
        }.getOrNull()
        if (updated != null && updated > 0) return Result.success(uriString)
        return Result.failure(IllegalStateException("This folder does not allow renaming files."))
    }

    fun deleteDocument(context: Context, uriString: String): Result<Unit> {
        if (!uriString.startsWith("content://")) {
            return Result.failure(IllegalStateException("This file is not a content URI."))
        }
        val uri = Uri.parse(uriString)
        val resolver = context.contentResolver
        val viaDocuments = runCatching { DocumentsContract.deleteDocument(resolver, uri) }.getOrNull()
        if (viaDocuments == true) return Result.success(Unit)
        val deleted = runCatching { resolver.delete(uri, null, null) > 0 }.getOrDefault(false)
        return if (deleted) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Could not delete the file from the selected folder."))
        }
    }

    fun preserveExtension(oldName: String, newName: String): String {
        val sanitized = DownloadCategories.safeSuggestedFilename(newName)
        if (sanitized == "download.bin" && newName.isBlank()) return oldName
        if (sanitized.isBlank()) return oldName
        val oldExt = oldName.substringAfterLast('.', "")
        if (oldExt.isBlank()) return sanitized
        val newExt = sanitized.substringAfterLast('.', "")
        return if (newExt.isBlank()) "$sanitized.$oldExt" else sanitized
    }

    fun uniqueName(existingNames: Set<String>, desiredName: String): String {
        if (desiredName !in existingNames) return desiredName
        val dot = desiredName.lastIndexOf('.')
        val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
        val ext = if (dot > 0) desiredName.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = "$base ($index)$ext"
            if (candidate !in existingNames) return candidate
            index++
        }
    }

    private fun queryChildren(
        context: Context,
        tree: Uri,
        treeDocId: String
    ): List<Pair<String, String>> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeDocId)
        val children = mutableListOf<Pair<String, String>>()
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            Bundle(),
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val name = cursor.getString(1)
                if (!id.isNullOrBlank() && !name.isNullOrBlank()) children.add(id to name)
            }
        }
        return children
    }

    private fun mapStorageError(error: Throwable): IllegalStateException = when (error) {
        is SecurityException -> IllegalStateException(FOLDER_WRITE_BLOCKED_MESSAGE, error)
        is FileNotFoundException -> IllegalStateException(FOLDER_UNAVAILABLE_MESSAGE, error)
        else -> IllegalStateException(
            "Could not save to the selected download folder: ${error.message ?: "storage error"}",
            error
        )
    }

    private const val COPY_BUFFER_BYTES = 64 * 1024
}
