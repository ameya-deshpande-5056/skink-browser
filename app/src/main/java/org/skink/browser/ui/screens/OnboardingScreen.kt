package org.skink.browser.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.skink.browser.downloads.DownloadFolderAccess
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens

@Composable
fun OnboardingScreen(
    onRequestPermissions: (Array<String>) -> Unit,
    onFinish: () -> Unit,
    initialFolderUri: String = "",
    initialFolderLabel: String = "",
    onDownloadFolderSelected: (uri: String, label: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val needsNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    var selectedUri by remember(initialFolderUri) { mutableStateOf(initialFolderUri) }
    var selectedLabel by remember(initialFolderLabel) { mutableStateOf(initialFolderLabel) }
    val hasFolder = selectedUri.isNotBlank()

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val persisted = try {
            context.contentResolver.takePersistableUriPermission(uri, flags)
            true
        } catch (_: SecurityException) {
            DownloadFolderAccess.takePersistablePermission(context, uri).isSuccess
        }
        if (persisted) {
            val label = runCatching {
                DownloadFolderAccess.displayName(context, uri)
            }.getOrDefault("").ifBlank {
                Uri.decode(uri.lastPathSegment.orEmpty()).substringAfterLast(':').ifBlank { "Selected folder" }
            }
            selectedUri = uri.toString()
            selectedLabel = label
            onDownloadFolderSelected(uri.toString(), label)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SkinkSpacing.xl, vertical = SkinkSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(SkinkSpacing.lg)
        ) {
            Spacer(Modifier.height(SkinkSpacing.sm))
            Text("Welcome to Skink", style = MaterialTheme.typography.titleLarge)
            Text(
                "A lightweight browser with strict tracking protection and a built-in download manager. Choose a download folder below or configure optional permissions.",
                style = MaterialTheme.typography.bodyMedium,
                color = SkinkThemeTokens.semantic.mutedText
            )

            // Borderless 16.dp tonal download-folder setup card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasFolder) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = if (hasFolder) SkinkThemeTokens.semantic.secure else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Download folder", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (hasFolder) {
                                    "Saving to: ${selectedLabel.ifBlank { "Selected folder" }} · Sorted into category subfolders"
                                } else {
                                    "Choose a folder so downloads save to user-visible storage, automatically sorted into Videos, Music, Documents, and more."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SkinkThemeTokens.semantic.mutedText
                            )
                        }
                    }

                    Button(
                        onClick = { runCatching { folderPicker.launch(null) } },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (hasFolder) "Change folder" else "Choose download folder",
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            // Optional permissions grouped in a borderless tonal card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OnboardingPermissionRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Notifications",
                            description = "Show download progress and site notifications.",
                            granted = !needsNotifications,
                            actionLabel = "Allow",
                            onAction = { onRequestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) }
                        )
                        HorizontalDivider(
                            color = SkinkThemeTokens.semantic.divider,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    OnboardingPermissionRow(
                        icon = Icons.Rounded.Language,
                        title = "Default browser",
                        description = "Optional: open web links from other apps in Skink.",
                        granted = false,
                        actionLabel = "Open",
                        onAction = { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onFinish,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Text("Skip for now")
                }
                Button(
                    onClick = onFinish,
                    enabled = hasFolder,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Text("Continue")
                }
            }
        }
    }
}

@Composable
private fun OnboardingPermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.md)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText)
        }
        if (granted) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = "Allowed",
                tint = SkinkThemeTokens.semantic.secure
            )
        } else {
            TextButton(
                onClick = onAction,
                shape = CircleShape,
                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            ) {
                Text(actionLabel)
            }
        }
    }
}
