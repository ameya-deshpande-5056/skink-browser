package org.skink.browser.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.skink.browser.ui.adaptive.SkinkWindowInfo
import org.skink.browser.ui.components.SkinkFullScreenScaffold
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSpacing
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun FilesScreen(
    downloadTreeUri: String,
    fallbackPath: String,
    onBack: () -> Unit,
    showBack: Boolean = true,
    embedded: Boolean = false,
    windowInfo: org.skink.browser.ui.adaptive.SkinkWindowInfo = org.skink.browser.ui.adaptive.SkinkWindowInfo(
        org.skink.browser.ui.adaptive.SkinkWidthClass.COMPACT,
        org.skink.browser.ui.adaptive.SkinkHeightClass.MEDIUM,
        400,
        800
    )
) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var pendingDelete by remember { mutableStateOf<FileEntry?>(null) }

    fun reload() {
        entries = loadFiles(context, downloadTreeUri, fallbackPath)
    }

    LaunchedEffect(downloadTreeUri, fallbackPath) { reload() }

    SkinkFullScreenScaffold(
        title = "Files",
        onBack = onBack,
        showBack = showBack,
        embedded = embedded
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize()
                .padding(SkinkSpacing.md)
        ) {
            Text(
                text = if (downloadTreeUri.isNotBlank()) "Download location: selected folder" else "Download location: $fallbackPath",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (entries.isEmpty()) {
                Text(
                    text = "No downloaded files found yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = SkinkSpacing.lg)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                ) {
                    items(entries, key = { it.key }) { entry ->
                        FileRow(
                            entry = entry,
                            onOpen = { openFile(context, entry) },
                            onShare = { shareFile(context, entry) },
                            onDelete = { pendingDelete = entry }
                        )
                    }
                }
            }
        }
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete file?") },
            text = { Text(entry.name) },
            confirmButton = {
                TextButton(onClick = {
                    deleteFile(context, entry, downloadTreeUri)
                    pendingDelete = null
                    reload()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FileRow(
    entry: FileEntry,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = SkinkShapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SkinkSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                contentDescription = null,
                modifier = Modifier.padding(end = SkinkSpacing.sm)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatSize(entry.size) + "  " + DateFormat.getDateTimeInstance().format(Date(entry.lastModified)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpen) {
                Icon(Icons.Rounded.Description, contentDescription = "Open")
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Rounded.Share, contentDescription = "Share")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete")
            }
        }
    }
}

private data class FileEntry(
    val name: String,
    val uri: Uri?,
    val path: String?,
    val size: Long,
    val lastModified: Long,
    val isDirectory: Boolean
) {
    val key: String get() = uri?.toString() ?: path.orEmpty()
}

private fun loadFiles(context: android.content.Context, treeUri: String, fallbackPath: String): List<FileEntry> {
    if (treeUri.isNotBlank()) {
        val tree = Uri.parse(treeUri)
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
        val result = mutableListOf<FileEntry>()
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null,
            null,
            null
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val timeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            val mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val id = cursor.getString(idIndex)
                val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                result += FileEntry(
                    name = cursor.getString(nameIndex).orEmpty(),
                    uri = uri,
                    path = null,
                    size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else 0L,
                    lastModified = if (timeIndex >= 0 && !cursor.isNull(timeIndex)) cursor.getLong(timeIndex) else 0L,
                    isDirectory = mimeIndex >= 0 && cursor.getString(mimeIndex) == DocumentsContract.Document.MIME_TYPE_DIR
                )
            }
        }
        return result.sortedByDescending { it.lastModified }
    }
    val dir = File(fallbackPath)
    return dir.listFiles()?.map { file ->
        FileEntry(
            name = file.name,
            uri = null,
            path = file.absolutePath,
            size = if (file.isDirectory) 0L else file.length(),
            lastModified = file.lastModified(),
            isDirectory = file.isDirectory
        )
    }?.sortedByDescending { it.lastModified } ?: emptyList()
}

private fun openFile(context: android.content.Context, entry: FileEntry) {
    val uri = entry.uri ?: entry.path?.let { File(it) }?.let { file ->
        androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    } ?: return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "*/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Open file"))
}

private fun shareFile(context: android.content.Context, entry: FileEntry) {
    val uri = entry.uri ?: entry.path?.let { File(it) }?.let { file ->
        androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    } ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "*/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share file"))
}

private fun deleteFile(context: android.content.Context, entry: FileEntry, treeUri: String) {
    val uri = entry.uri
    if (uri != null && treeUri.isNotBlank()) {
        DocumentsContract.deleteDocument(context.contentResolver, uri)
    } else {
        entry.path?.let { File(it).delete() }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "Unknown size"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    return "%.1f GB".format(mb / 1024.0)
}