package org.skink.browser.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.skink.browser.downloads.DownloadCategories
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.FileConflictPolicy
import org.skink.browser.torrent.TorrentFileEntry
import org.skink.browser.torrent.TorrentPolicySettings
import org.skink.browser.ui.adaptive.rememberSkinkWindowInfo
import org.skink.browser.ui.components.SkinkNumberStepper
import org.skink.browser.ui.components.SkinkSectionDivider
import org.skink.browser.ui.components.SkinkSettingSwitchRow
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.formatBytes
import org.skink.browser.ui.components.formatDateTime
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.SkinkElevation
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.downloads.DownloadFolderAccess
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDownloadDialog(
    isPrivateTab: Boolean,
    queueNames: List<String>,
    onDismiss: () -> Unit,
    onStartHttp: (DownloadRequest) -> Unit,
    onStartMagnet: (String, Boolean, Boolean) -> Unit,
    onPickTorrentFile: () -> Unit
) {
    val windowInfo = rememberSkinkWindowInfo()
    val context = LocalContext.current
    var url by remember { mutableStateOf("") }
    var segments by remember { mutableStateOf(8) }
    var speedLimitKib by remember { mutableStateOf("") }
    var proxyUrl by remember { mutableStateOf("") }
    var checksum by remember { mutableStateOf("") }
    var sessionLimitMib by remember { mutableStateOf("") }
    var openWithPackage by remember { mutableStateOf("") }
    var retries by remember { mutableStateOf(5) }
    var priority by remember { mutableStateOf(0) }
    var conflictPolicy by remember { mutableStateOf(FileConflictPolicy.AUTO_RENAME) }
    var semanticNaming by remember { mutableStateOf(true) }
    var queueName by remember { mutableStateOf(queueNames.firstOrNull() ?: "Main") }
    var sequential by remember { mutableStateOf(false) }
    var streaming by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var scheduled by remember { mutableStateOf(false) }
    var allowedWeekdays by remember { mutableIntStateOf(0x7f) }
    val scheduleCalendar = remember {
        Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
    var scheduleLabel by remember { mutableStateOf(formatDateTime(scheduleCalendar.timeInMillis)) }

    val trimmed = url.trim()
    val isMagnet = trimmed.startsWith("magnet:?", ignoreCase = true)
    val isSupportedUrl = trimmed.startsWith("http://", true) ||
        trimmed.startsWith("https://", true) ||
        trimmed.startsWith("ftp://", true)
    val canStart = isMagnet || isSupportedUrl

    val chrome = ChromeThemeTokens.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = if (windowInfo.isCompact) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .padding(SkinkSpacing.lg)
                    .widthIn(max = SkinkSizes.dialogMaxWidth)
                    .fillMaxWidth()
                    .heightIn(max = SkinkSizes.dialogMaxHeight)
            },
            shape = if (windowInfo.isCompact) RectangleShape else RoundedCornerShape(16.dp),
            color = chrome.activeTab,
            tonalElevation = SkinkElevation.bar
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (windowInfo.isCompact) Modifier.fillMaxSize() else Modifier)
                    .systemBarsPadding()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = SkinkSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkinkTouchIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close add download",
                        onClick = onDismiss
                    )
                    Text(
                        text = "Add download",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(horizontal = SkinkSpacing.sm)
                    )
                }
                HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.md)
                ) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Link or magnet link") },
                        placeholder = { Text("https://… or magnet:?xt=…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (trimmed.isNotBlank() && !canStart) {
                        Text(
                            "Enter an http, https, ftp, or magnet link.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (isPrivateTab) {
                        Text(
                            "This download is private. It is hidden from normal downloads and is not saved after the private session ends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkinkThemeTokens.semantic.mutedText
                        )
                    }

                    if (isMagnet) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = sequential, onCheckedChange = { sequential = it })
                            Text("Download pieces in order (sequential)", style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = streaming, onCheckedChange = { streaming = it })
                            Text("Streaming-oriented download (prioritise early pieces)", style = MaterialTheme.typography.bodyMedium)
                        }
                        Surface(
                            color = SkinkThemeTokens.semantic.warning.copy(alpha = 0.12f),
                            shape = SkinkShapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(SkinkSpacing.md), verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = SkinkThemeTokens.semantic.warning,
                                    modifier = Modifier.size(SkinkSizes.iconSm)
                                )
                                Spacer(Modifier.width(SkinkSpacing.sm))
                                Text(
                                    "Peers in the torrent swarm can see your IP address. Uploads run only on unmetered networks and stop at the seeding ratio in Settings.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    } else {
                        Text(
                            "Connections",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Parallel connections", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "1 to 32. Servers that support ranges can use more connections. More connections do not always increase speed.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                            SkinkNumberStepper(
                                value = segments,
                                onValueChange = { segments = it.coerceIn(1, 32) },
                                range = 1..32
                            )
                        }
                        Text(
                            "Add to queue",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                        ) {
                            queueNames.ifEmpty { listOf("Main") }.forEach { name ->
                                FilterChip(
                                    selected = queueName == name,
                                    onClick = { queueName = name },
                                    label = { Text(name) },
                                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                )
                            }
                        }

                        TextButton(
                            onClick = { showAdvanced = !showAdvanced },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) {
                            Text(if (showAdvanced) "Hide advanced options" else "Advanced options")
                            Icon(
                                Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(SkinkSizes.iconSm)
                            )
                        }

                        if (showAdvanced) {
                            SkinkSectionDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Retry attempts", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                SkinkNumberStepper(
                                    value = retries,
                                    onValueChange = { retries = it.coerceIn(0, 999) },
                                    range = 0..20
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Priority", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                SkinkNumberStepper(
                                    value = priority,
                                    onValueChange = { priority = it.coerceIn(-100, 100) },
                                    range = -100..100,
                                    step = 10
                                )
                            }
                            Text(
                                "If the file already exists",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                            ) {
                                listOf(
                                    FileConflictPolicy.AUTO_RENAME to "Rename",
                                    FileConflictPolicy.OVERWRITE to "Overwrite",
                                    FileConflictPolicy.SKIP to "Skip"
                                ).forEach { (policy, label) ->
                                    FilterChip(
                                        selected = conflictPolicy == policy,
                                        onClick = { conflictPolicy = policy },
                                        label = { Text(label) },
                                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                    )
                                }
                            }
                            SkinkSettingSwitchRow(
                                title = "Use page title for the file name",
                                subtitle = "Rename generic URLs and correct the extension from the file contents",
                                checked = semanticNaming,
                                onCheckedChange = { semanticNaming = it }
                            )
                            OutlinedTextField(
                                value = speedLimitKib,
                                onValueChange = { speedLimitKib = it.filter(Char::isDigit) },
                                label = { Text("Speed limit (KiB/s, empty for unlimited)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = checksum,
                                onValueChange = { checksum = it },
                                label = { Text("Expected SHA-256 checksum (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = proxyUrl,
                                onValueChange = { proxyUrl = it },
                                label = { Text("Proxy URL (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = sessionLimitMib,
                                onValueChange = { sessionLimitMib = it.filter(Char::isDigit) },
                                label = { Text("Session data limit (MiB, empty for unlimited)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = openWithPackage,
                                onValueChange = { openWithPackage = it },
                                label = { Text("Open with app package after completion (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            SkinkSettingSwitchRow(
                                title = "Schedule download",
                                subtitle = "Start at a set time and on selected days",
                                checked = scheduled,
                                onCheckedChange = { scheduled = it }
                            )
                            if (scheduled) {
                                Text(
                                    "Start: $scheduleLabel",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                                    OutlinedButton(
                                        onClick = {
                                            DatePickerDialog(
                                                context,
                                                { _, year, month, day ->
                                                    scheduleCalendar.set(year, month, day)
                                                    scheduleLabel = formatDateTime(scheduleCalendar.timeInMillis)
                                                },
                                                scheduleCalendar.get(Calendar.YEAR),
                                                scheduleCalendar.get(Calendar.MONTH),
                                                scheduleCalendar.get(Calendar.DAY_OF_MONTH)
                                            ).show()
                                        },
                                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                    ) { Text("Pick date") }
                                    OutlinedButton(
                                        onClick = {
                                            TimePickerDialog(
                                                context,
                                                { _, hour, minute ->
                                                    scheduleCalendar.set(Calendar.HOUR_OF_DAY, hour)
                                                    scheduleCalendar.set(Calendar.MINUTE, minute)
                                                    scheduleLabel = formatDateTime(scheduleCalendar.timeInMillis)
                                                },
                                                scheduleCalendar.get(Calendar.HOUR_OF_DAY),
                                                scheduleCalendar.get(Calendar.MINUTE),
                                                false
                                            ).show()
                                        },
                                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                    ) { Text("Pick time") }
                                }
                                Text("Allowed days", style = MaterialTheme.typography.bodyMedium)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                                ) {
                                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { index, day ->
                                        val bit = 1 shl index
                                        FilterChip(
                                            selected = (allowedWeekdays and bit) != 0,
                                            onClick = { allowedWeekdays = allowedWeekdays xor bit },
                                            label = { Text(day) },
                                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onPickTorrentFile,
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Open .torrent") }
                    Spacer(Modifier.weight(1f))
                    Button(
                        enabled = canStart,
                        onClick = {
                            if (isMagnet) {
                                onStartMagnet(trimmed, sequential, streaming)
                            } else {
                                onStartHttp(
                                    DownloadRequest(
                                        url = trimmed,
                                        segments = segments.coerceIn(1, 32),
                                        speedLimitBytesPerSecond = (speedLimitKib.toLongOrNull() ?: 0L) * 1024L,
                                        proxyUrl = proxyUrl.trim(),
                                        expectedChecksum = checksum.trim(),
                                        queueName = queueName.ifBlank { "Main" },
                                        priority = priority.coerceIn(-100, 100),
                                        fileConflictPolicy = conflictPolicy,
                                        enableSemanticNaming = semanticNaming,
                                        sessionDataLimitBytes = (sessionLimitMib.toLongOrNull() ?: 0L) * 1024L * 1024L,
                                        completionIntentPackage = openWithPackage.trim(),
                                        maxRetries = retries.coerceIn(0, 999),
                                        scheduledAtMs = if (scheduled) scheduleCalendar.timeInMillis else 0L,
                                        allowedWeekdays = if (scheduled) allowedWeekdays.takeIf { it != 0 } ?: 0x7f else 0x7f,
                                        isPrivateTab = isPrivateTab
                                    )
                                )
                            }
                        },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text(if (isMagnet) "Add torrent" else "Start download") }
                }
            }
        }
    }
}

@Composable
fun TorrentConfigurationDialog(
    policy: TorrentPolicySettings,
    onSave: (TorrentPolicySettings) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var askBeforeAdding by remember { mutableStateOf(policy.askBeforeAdding) }
    var uploadOnlyOnUnmetered by remember { mutableStateOf(policy.uploadOnlyOnUnmetered) }
    var stopRatio by remember { mutableStateOf(policy.stopSeedingAtRatio) }
    var maxConnections by remember { mutableStateOf(policy.maxConnections) }
    var moveCompletedToDir by remember { mutableStateOf(policy.moveCompletedToDir) }
    var moveFolderError by remember { mutableStateOf<String?>(null) }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        DownloadFolderAccess.takePersistablePermission(context, uri)
        val dir = DownloadFolderAccess.treeUriToDirectory(context, uri.toString())
        if (dir != null) {
            moveCompletedToDir = dir.absolutePath
            moveFolderError = null
        } else {
            moveFolderError = "This folder cannot be used for automatic torrent moves. Choose a folder on device storage."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Torrent settings") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                SkinkSettingSwitchRow(
                    title = "Ask before adding",
                    subtitle = "Confirm magnet links and .torrent files before they start",
                    checked = askBeforeAdding,
                    onCheckedChange = { askBeforeAdding = it }
                )
                SkinkSettingSwitchRow(
                    title = "Upload only on unmetered networks",
                    subtitle = "Pause seeding on mobile data",
                    checked = uploadOnlyOnUnmetered,
                    onCheckedChange = { uploadOnlyOnUnmetered = it }
                )
                Text(
                    "Stop seeding at ratio",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                ) {
                    listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 5.0f).forEach { ratio ->
                        FilterChip(
                            selected = stopRatio == ratio,
                            onClick = { stopRatio = ratio },
                            label = { Text(String.format(Locale.US, "%.1f", ratio)) },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = SkinkSpacing.lg, top = SkinkSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Max connections", style = MaterialTheme.typography.bodyLarge)
                    SkinkNumberStepper(
                        value = maxConnections,
                        onValueChange = { maxConnections = it },
                        range = 20..400,
                        step = 10
                    )
                }
                Text(
                    "Move completed torrents to",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
                ) {
                    OutlinedTextField(
                        value = moveCompletedToDir,
                        onValueChange = { moveCompletedToDir = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Leave empty to keep in place") }
                    )
                    TextButton(onClick = { folderLauncher.launch(null) }) { Text("Choose") }
                }
                moveFolderError?.let { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }
                Text(
                    "Peers can see your IP address while a torrent is active. The torrent session stops when no torrents are active.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    modifier = Modifier.padding(SkinkSpacing.lg)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        policy.copy(
                            askBeforeAdding = askBeforeAdding,
                            uploadOnlyOnUnmetered = uploadOnlyOnUnmetered,
                            stopSeedingAtRatio = stopRatio,
                            maxConnections = maxConnections.coerceIn(20, 400),
                            moveCompletedToDir = moveCompletedToDir.trim()
                        )
                    )
                },
                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) { Text("Cancel") }
        }
    )
}

@Composable
fun TorrentFileSelectionDialog(
    fileName: String,
    files: List<TorrentFileEntry>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Int>) -> Unit
) {
    var selected by remember(files) { mutableStateOf(files.map { it.index }.toSet()) }
    val selectedBytes = files.filter { it.index in selected }.sumOf { it.sizeBytes }
    val totalBytes = files.sumOf { it.sizeBytes }

    val chrome = ChromeThemeTokens.colors
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(SkinkSpacing.lg)
                .widthIn(max = SkinkSizes.dialogMaxWidth)
                .fillMaxWidth()
                .heightIn(max = SkinkSizes.dialogMaxHeight),
            shape = RoundedCornerShape(16.dp),
            color = chrome.activeTab,
            tonalElevation = SkinkElevation.bar
        ) {
            Column(modifier = Modifier.padding(SkinkSpacing.lg)) {
                Text("Choose files", style = MaterialTheme.typography.titleLarge)
                Text(
                    fileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(SkinkSpacing.sm))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { selected = files.map { it.index }.toSet() },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Select all") }
                    TextButton(
                        onClick = { selected = emptySet() },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Select none") }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${selected.size}/${files.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SkinkThemeTokens.semantic.mutedText
                    )
                }
                Text(
                    "Selected ${formatBytes(selectedBytes)} of ${formatBytes(totalBytes)}",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = chrome.secondaryText,
                    modifier = Modifier.padding(bottom = SkinkSpacing.sm)
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(bottom = SkinkSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ChromeTagChip(label = "IP visible to swarm", accent = SkinkThemeTokens.semantic.warning)
                    ChromeTagChip(label = "Unmetered upload only", accent = chrome.omniboxFocusRing)
                    ChromeTagChip(label = "Stop at 1.0 ratio")
                }
                HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.5f))
                LazyColumn(modifier = Modifier.heightIn(max = SkinkSizes.dialogListMaxHeight)) {
                    items(files, key = { it.index }) { file ->
                        val checked = file.index in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SkinkSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selected = if (isChecked) selected + file.index else selected - file.index
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    file.path,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${formatBytes(file.sizeBytes)} · ${if (checked) "Selected" else "Not selected"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                Spacer(Modifier.height(SkinkSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Cancel") }
                    Spacer(Modifier.width(SkinkSpacing.sm))
                    Button(
                        enabled = selected.isNotEmpty(),
                        onClick = { onConfirm(selected) },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Add torrent") }
                }
            }
        }
    }
}
