package org.skink.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.skink.browser.downloads.DownloadFolderPromptReason
import org.skink.browser.downloads.DownloadFolderAccess
import org.skink.browser.ui.theme.SkinkSpacing

/**
 * Explains why Skink needs folder access before opening Android's SAF folder picker.
 */
@Composable
fun DownloadFolderPromptDialog(
    reason: DownloadFolderPromptReason,
    folderLabel: String,
    onChooseFolder: () -> Unit,
    onUseAppFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (reason == DownloadFolderPromptReason.ACCESS_LOST) {
                    "Download folder access lost"
                } else {
                    "Choose a download folder"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                if (reason == DownloadFolderPromptReason.ACCESS_LOST) {
                    Text(
                        "Skink cannot access ${folderLabel.ifBlank { "the selected folder" }}. " +
                            "Android may have revoked permission, or the folder may have moved or become unavailable.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Choose a new folder to continue. You can also use the app download folder.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        "Skink saves downloaded files in a folder you choose. " +
                            "Android's folder picker lets you pick Downloads, Documents, or another folder.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Skink keeps access to this folder so downloads and open, share, rename, and delete keep working after you restart the app.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text(
                    "Android does not allow apps to pick protected folders such as Android/data or Android/obb. " +
                        "If you do not choose a folder, Skink uses its app download folder instead.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onChooseFolder,
                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            ) { Text("Choose folder") }
        },
        dismissButton = {
            Row(
                modifier = Modifier.padding(top = SkinkSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
            ) {
                TextButton(
                    onClick = onUseAppFolder,
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Use app folder") }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        }
    )
}
