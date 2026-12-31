package org.skink.browser.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import org.skink.browser.downloads.DownloadEngine
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.DownloadScheduler
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.torrent.TorrentEngine
import org.skink.browser.torrent.TorrentItemState
import java.io.File

@Composable
fun DownloadsSheetContent(
    records: List<DownloadRecord>,
    torrents: List<TorrentItemState>,
    isPrivateTab: Boolean,
    engine: DownloadEngine,
    scheduler: DownloadScheduler,
    torrentEngine: TorrentEngine,
    onPickTorrentFile: () -> Unit,
    onOpenSourcePage: (String) -> Unit
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingMagnetConfirm by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Downloads & Torrents", style = MaterialTheme.typography.titleMedium)
            Row {
                TextButton(onClick = onPickTorrentFile) { Text(".torrent") }
                Button(onClick = { showAddDialog = true }) { Text("+ Add") }
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Filter by name, URL, or category…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider()

        val filteredRecords = records.filter {
            searchQuery.isBlank() ||
                it.targetPath.contains(searchQuery, true) ||
                it.url.contains(searchQuery, true) ||
                it.category.contains(searchQuery, true)
        }
        val filteredTorrents = torrents.filter {
            searchQuery.isBlank() || it.name.contains(searchQuery, true)
        }

        LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            items(filteredRecords, key = { "dl_${it.id}" }) { rec ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    val file = File(rec.targetPath)
                    Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${rec.category} · ${rec.status.name} · ${formatSize(rec.completedBytes)} / ${if (rec.totalBytes > 0) formatSize(rec.totalBytes) else "?"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (rec.errorMessage.isNotBlank()) {
                        Text(
                            rec.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (rec.totalBytes > 0 && rec.status.isActive) {
                        LinearProgressIndicator(
                            progress = { (rec.completedBytes.toFloat() / rec.totalBytes.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (rec.status.isActive) {
                            TextButton(onClick = { engine.pause(rec.id) }) { Text("Pause") }
                            TextButton(onClick = { engine.cancel(rec.id) }) { Text("Cancel") }
                        } else if (rec.status == DownloadStatus.PAUSED || rec.status == DownloadStatus.FAILED) {
                            TextButton(onClick = { engine.enqueue(rec.request.copy(existingId = rec.id)) }) { Text("Resume") }
                            if (rec.status == DownloadStatus.FAILED) {
                                TextButton(onClick = {
                                    onOpenSourcePage(rec.request.refreshTarget.ifBlank { rec.url })
                                }) { Text("Refresh Link") }
                            }
                        } else if (rec.status == DownloadStatus.COMPLETED && file.exists()) {
                            TextButton(onClick = {
                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(uri, "*/*")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching { context.startActivity(Intent.createChooser(intent, "Open with")) }
                            }) { Text("Open with") }
                        }
                        TextButton(onClick = { engine.removeRecord(rec.id, deleteFile = false) }) { Text("Remove") }
                    }
                }
                HorizontalDivider()
            }

            items(filteredTorrents, key = { "tr_${it.id}" }) { t ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("[Torrent] ${t.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${t.status.name} · ${formatSize(t.downloadedBytes)} / ${formatSize(t.totalBytes)} · Ratio ${"%.2f".format(t.ratio)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (t.totalBytes > 0 && t.status.isActive) {
                        LinearProgressIndicator(
                            progress = { (t.downloadedBytes.toFloat() / t.totalBytes.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (t.status.isActive) {
                            TextButton(onClick = { torrentEngine.pause(t.id) }) { Text("Pause") }
                        } else {
                            TextButton(onClick = { torrentEngine.resume(t.id) }) { Text("Resume") }
                        }
                        TextButton(onClick = { torrentEngine.recheck(t.id) }) { Text("Recheck") }
                        TextButton(onClick = { torrentEngine.remove(t.id, deleteFiles = false) }) { Text("Remove") }
                    }
                }
                HorizontalDivider()
            }
        }
    }

    if (showAddDialog) {
        var urlText by remember { mutableStateOf("") }
        var segmentsText by remember { mutableStateOf("8") }
        var sequential by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Download / Magnet") },
            text = {
                Column {
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        label = { Text("HTTP / HTTPS / FTP / magnet:? URL") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    if (urlText.startsWith("magnet:?", true)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = sequential, onCheckedChange = { sequential = it })
                            Text("Sequential download")
                        }
                        Text(
                            "Warning: BitTorrent peers can see your IP address.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        OutlinedTextField(
                            value = segmentsText,
                            onValueChange = { segmentsText = it.filter(Char::isDigit) },
                            label = { Text("Segments (1–32)") },
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = urlText.trim()
                    showAddDialog = false
                    if (trimmed.startsWith("magnet:?", true)) {
                        if (isPrivateTab || torrentEngine.policy.askBeforeAdding) {
                            pendingMagnetConfirm = trimmed
                        } else {
                            torrentEngine.addMagnet(trimmed, sequential = sequential, isPrivateTab = isPrivateTab)
                        }
                    } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("ftp://")) {
                        val segs = segmentsText.toIntOrNull()?.coerceIn(1, 32) ?: 8
                        scheduler.schedule(DownloadRequest(url = trimmed, segments = segs, isPrivateTab = isPrivateTab))
                    }
                }) { Text("Start") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingMagnetConfirm?.let { magnet ->
        AlertDialog(
            onDismissRequest = { pendingMagnetConfirm = null },
            title = { Text(if (isPrivateTab) "Private Tab Torrent Confirmation" else "Add Torrent?") },
            text = {
                Text(
                    buildString {
                        if (isPrivateTab) appendLine("You are adding a torrent from a Private Tab.")
                        appendLine("Warning: BitTorrent peers in the swarm will be able to see your IP address.")
                        append("Upload only on unmetered networks is ON; seeding stops at ratio 1.0.")
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingMagnetConfirm = null
                    torrentEngine.addMagnet(magnet, isPrivateTab = isPrivateTab)
                }) { Text("Add Torrent") }
            },
            dismissButton = {
                TextButton(onClick = { pendingMagnetConfirm = null }) { Text("Cancel") }
            }
        )
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KiB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MiB".format(mb)
    return "%.2f GiB".format(mb / 1024.0)
}
