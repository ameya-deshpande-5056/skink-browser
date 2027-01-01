package org.skink.browser.downloads

import android.Manifest
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsProvider
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Minimal in-memory SAF DocumentsProvider used by Robolectric tests. Files are stored
 * in a temp directory and addressed only by document IDs, matching real SAF behaviour.
 */
class FakeSafProvider(
    private val context: Context,
    private val rootDir: File
) : DocumentsProvider() {

    data class Node(
        val id: String,
        val displayName: String,
        val mimeType: String,
        val isDirectory: Boolean,
        val file: File
    )

    private val nodes = ConcurrentHashMap<String, Node>()
    private val nextId = AtomicInteger(1)

    val treeUri: Uri get() = DocumentsContract.buildTreeDocumentUri(AUTHORITY, ROOT_ID)

    override fun onCreate(): Boolean {
        nodes.clear()
        nodes[ROOT_ID] = Node(ROOT_ID, "Downloads", DocumentsContract.Document.MIME_TYPE_DIR, true, rootDir)
        rootDir.mkdirs()
        return true
    }

    fun names(): List<String> = nodes.values
        .filter { it.id != ROOT_ID && !it.isDirectory }
        .map { it.displayName }
        .sorted()

    fun contentsOf(displayName: String): ByteArray? = nodes.values
        .firstOrNull { it.displayName == displayName }
        ?.file
        ?.takeIf { it.exists() }
        ?.readBytes()

    fun removeNode(id: String) {
        nodes.remove(id)?.file?.delete()
    }

    fun deleteRootForTest() {
        nodes.remove(ROOT_ID)
    }

    fun addRootBack() {
        nodes[ROOT_ID] = Node(ROOT_ID, "Downloads", DocumentsContract.Document.MIME_TYPE_DIR, true, rootDir)
    }

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val columns = projection ?: arrayOf(DocumentsContract.Root.COLUMN_ROOT_ID)
        return MatrixCursor(columns).apply {
            addRow(columns.map { column ->
                when (column) {
                    DocumentsContract.Root.COLUMN_ROOT_ID -> ROOT_ID
                    DocumentsContract.Root.COLUMN_TITLE -> "Downloads"
                    DocumentsContract.Root.COLUMN_FLAGS -> DocumentsContract.Root.FLAG_SUPPORTS_CREATE
                    else -> null
                }
            }.toTypedArray<Any?>())
        }
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val node = nodes[documentId] ?: throw FileNotFoundException(documentId)
        return nodeCursor(node, projection)
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        if (!nodes.containsKey(parentDocumentId)) throw FileNotFoundException(parentDocumentId)
        val columns = projection?.takeIf { it.isNotEmpty() } ?: DOCUMENT_COLUMNS
        val cursor = MatrixCursor(columns)
        nodes.values
            .filter { it.id != ROOT_ID && !it.isDirectory }
            .forEach { node ->
                cursor.addRow(columns.map { column -> valueFor(column, node) }.toTypedArray<Any?>())
            }
        return cursor
    }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        if (!nodes.containsKey(parentDocumentId)) throw FileNotFoundException(parentDocumentId)
        val id = "doc-${nextId.getAndIncrement()}"
        val file = File(rootDir, id).apply { createNewFile() }
        nodes[id] = Node(id, displayName, mimeType ?: "application/octet-stream", false, file)
        return id
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        val node = nodes[documentId] ?: throw FileNotFoundException(documentId)
        nodes[documentId] = node.copy(displayName = displayName)
        return documentId
    }

    override fun deleteDocument(documentId: String) {
        val removed = nodes.remove(documentId) ?: throw FileNotFoundException(documentId)
        if (!removed.isDirectory) removed.file.delete()
    }

    override fun getDocumentType(documentId: String): String =
        nodes[documentId]?.mimeType ?: throw FileNotFoundException(documentId)

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        if (parentDocumentId == documentId) return nodes.containsKey(documentId)
        return parentDocumentId == ROOT_ID && nodes.containsKey(documentId)
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val node = nodes[documentId] ?: throw FileNotFoundException(documentId)
        if (node.isDirectory) throw FileNotFoundException("Cannot open a directory")
        val flags = when {
            mode.contains('w') -> {
                var value = ParcelFileDescriptor.MODE_READ_WRITE or ParcelFileDescriptor.MODE_CREATE
                if (mode.contains('t')) value = value or ParcelFileDescriptor.MODE_TRUNCATE
                value
            }
            else -> ParcelFileDescriptor.MODE_READ_ONLY
        }
        return ParcelFileDescriptor.open(node.file, flags)
    }

    private fun nodeCursor(node: Node, projection: Array<out String>? = null): Cursor {
        val columns = projection?.takeIf { it.isNotEmpty() } ?: DOCUMENT_COLUMNS
        return MatrixCursor(columns).apply {
            addRow(columns.map { column -> valueFor(column, node) }.toTypedArray<Any?>())
        }
    }

    private fun valueFor(column: String, node: Node): Any? = when (column) {
        DocumentsContract.Document.COLUMN_DOCUMENT_ID -> node.id
        DocumentsContract.Document.COLUMN_DISPLAY_NAME -> node.displayName
        DocumentsContract.Document.COLUMN_MIME_TYPE -> node.mimeType
        DocumentsContract.Document.COLUMN_SIZE -> if (node.isDirectory) 0L else node.file.length()
        DocumentsContract.Document.COLUMN_LAST_MODIFIED -> node.file.lastModified()
        DocumentsContract.Document.COLUMN_FLAGS ->
            DocumentsContract.Document.FLAG_SUPPORTS_WRITE or
                DocumentsContract.Document.FLAG_SUPPORTS_RENAME or
                DocumentsContract.Document.FLAG_SUPPORTS_DELETE
        else -> null
    }

    companion object {
        const val AUTHORITY = "org.skink.browser.test.documents"
        const val ROOT_ID = "root"
        private val DOCUMENT_COLUMNS = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_FLAGS
        )

        fun install(context: Context, rootDir: File): FakeSafProvider {
            val provider = FakeSafProvider(context, rootDir)
            provider.attachInfo(
                context,
                ProviderInfo().apply {
                    authority = AUTHORITY
                    exported = true
                    grantUriPermissions = true
                    readPermission = Manifest.permission.MANAGE_DOCUMENTS
                    writePermission = Manifest.permission.MANAGE_DOCUMENTS
                }
            )
            provider.onCreate()
            ShadowContentResolver.registerProviderInternal(AUTHORITY, provider)
            return provider
        }
    }
}
