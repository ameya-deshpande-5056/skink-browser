package org.skink.browser.torrent

/**
 * Tri-state selection status for a folder node inside a torrent file tree.
 */
enum class FolderSelectionState {
    ALL,
    PARTIAL,
    NONE
}

/**
 * Node in a collapsible torrent directory tree.
 *
 * [path] is normalized with `/` separators (e.g. `"Season 1/Extras"` or `"Season 1/ep1.mkv"`).
 */
sealed interface TorrentTreeNode {
    val path: String
    val name: String
    val depth: Int
    val totalBytes: Long
    val fileIndices: List<Int>

    data class Folder(
        override val path: String,
        override val name: String,
        override val depth: Int,
        override val totalBytes: Long,
        override val fileIndices: List<Int>,
        val children: List<TorrentTreeNode>
    ) : TorrentTreeNode

    data class FileNode(
        override val path: String,
        override val name: String,
        override val depth: Int,
        val fileIndex: Int,
        val sizeBytes: Long
    ) : TorrentTreeNode {
        override val totalBytes: Long get() = sizeBytes
        override val fileIndices: List<Int> get() = listOf(fileIndex)
    }
}

data class TorrentSelectionSummary(
    val selectedFiles: Int,
    val totalFiles: Int,
    val selectedBytes: Long,
    val totalBytes: Long
)

object TorrentFileTree {

    /**
     * Builds a deterministic, folder-first sorted tree from flat [TorrentFileEntry] paths.
     */
    fun build(files: List<TorrentFileEntry>): List<TorrentTreeNode> {
        val root = MutableFolder(path = "", name = "", depth = -1)
        for (entry in files) {
            val normalized = entry.path.replace('\\', '/').trim('/')
            val parts = normalized.split('/').filter { it.isNotEmpty() }
            if (parts.isEmpty()) continue
            var current = root
            for (i in 0 until parts.lastIndex) {
                val seg = parts[i]
                val nextPath = if (current.path.isEmpty()) seg else "${current.path}/$seg"
                current = current.folders.getOrPut(seg) {
                    MutableFolder(path = nextPath, name = seg, depth = i)
                }
            }
            val fileName = parts.last()
            val filePath = if (current.path.isEmpty()) fileName else "${current.path}/$fileName"
            current.files += TorrentTreeNode.FileNode(
                path = filePath,
                name = fileName,
                depth = parts.lastIndex,
                fileIndex = entry.index,
                sizeBytes = entry.sizeBytes.coerceAtLeast(0L)
            )
        }
        return root.toImmutableChildren()
    }

    /**
     * Flattens visible nodes for Compose lists, honoring [expandedFolders].
     */
    fun flattenVisible(
        roots: List<TorrentTreeNode>,
        expandedFolders: Set<String>
    ): List<TorrentTreeNode> {
        val out = mutableListOf<TorrentTreeNode>()
        fun visit(nodes: List<TorrentTreeNode>) {
            for (node in nodes) {
                out += node
                if (node is TorrentTreeNode.Folder && node.path in expandedFolders) {
                    visit(node.children)
                }
            }
        }
        visit(roots)
        return out
    }

    /**
     * Returns all folder paths in the tree (useful for defaulting folders to expanded).
     */
    fun allFolderPaths(roots: List<TorrentTreeNode>): Set<String> {
        val out = mutableSetOf<String>()
        fun visit(nodes: List<TorrentTreeNode>) {
            for (node in nodes) {
                if (node is TorrentTreeNode.Folder) {
                    out += node.path
                    visit(node.children)
                }
            }
        }
        visit(roots)
        return out
    }

    fun folderSelectionState(
        folder: TorrentTreeNode.Folder,
        priorities: Map<Int, TorrentFilePriority>
    ): FolderSelectionState {
        if (folder.fileIndices.isEmpty()) return FolderSelectionState.NONE
        var selectedCount = 0
        for (idx in folder.fileIndices) {
            val prio = priorities[idx] ?: TorrentFilePriority.NORMAL
            if (prio != TorrentFilePriority.IGNORE) selectedCount++
        }
        return when (selectedCount) {
            0 -> FolderSelectionState.NONE
            folder.fileIndices.size -> FolderSelectionState.ALL
            else -> FolderSelectionState.PARTIAL
        }
    }

    fun summarize(
        files: List<TorrentFileEntry>,
        priorities: Map<Int, TorrentFilePriority>
    ): TorrentSelectionSummary {
        var selectedFiles = 0
        var selectedBytes = 0L
        var totalBytes = 0L
        for (file in files) {
            val size = file.sizeBytes.coerceAtLeast(0L)
            totalBytes += size
            val prio = priorities[file.index] ?: file.priority
            if (prio != TorrentFilePriority.IGNORE) {
                selectedFiles++
                selectedBytes += size
            }
        }
        return TorrentSelectionSummary(
            selectedFiles = selectedFiles,
            totalFiles = files.size,
            selectedBytes = selectedBytes,
            totalBytes = totalBytes
        )
    }

    /**
     * Formats the resolved save destination shown in the Add-Torrent sheet.
     */
    fun formatSaveDestination(
        baseFolderLabel: String,
        rootName: String,
        sortDownloadsByType: Boolean
    ): String {
        val base = baseFolderLabel.trim().trimEnd('/').ifBlank { "Downloads" }
        val root = rootName.trim().trim('/').ifBlank { "Torrent" }
        return if (sortDownloadsByType) "$base/Torrents/$root" else "$base/$root"
    }

    private class MutableFolder(
        val path: String,
        val name: String,
        val depth: Int
    ) {
        val folders = sortedMapOf<String, MutableFolder>(String.CASE_INSENSITIVE_ORDER)
        val files = mutableListOf<TorrentTreeNode.FileNode>()

        fun toImmutableChildren(): List<TorrentTreeNode> {
            val folderNodes = folders.values.map { child ->
                val children = child.toImmutableChildren()
                TorrentTreeNode.Folder(
                    path = child.path,
                    name = child.name,
                    depth = child.depth,
                    totalBytes = children.sumOf { it.totalBytes },
                    fileIndices = children.flatMap { it.fileIndices },
                    children = children
                )
            }
            val fileNodes = files.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            return folderNodes + fileNodes
        }
    }
}
