package org.skink.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.skink.browser.data.ReadingListEntry
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.components.hostOf
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.isPhoneLandscape
import org.skink.browser.ui.theme.isTabletLayout
import org.skink.browser.ui.theme.SkinkSizes

private enum class ReadingListFilter(val label: String) {
    ALL("All"),
    OFFLINE("Saved offline"),
    LINK_ONLY("Link only")
}

@Composable
fun ReadingListOverlay(
    items: List<ReadingListEntry>,
    onDismiss: () -> Unit,
    onAddCurrentPage: () -> Unit,
    onSaveCurrentOffline: () -> Unit,
    onOpenItem: (ReadingListEntry) -> Unit,
    onRemoveItem: (ReadingListEntry) -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    var filter by remember { mutableStateOf(ReadingListFilter.ALL) }
    val filtered = remember(items, filter) {
        when (filter) {
            ReadingListFilter.ALL -> items
            ReadingListFilter.OFFLINE -> items.filter { it.offlineFileName != null }
            ReadingListFilter.LINK_ONLY -> items.filter { it.offlineFileName == null }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .imePadding()
                .clickable(onClick = onDismiss)
        ) {
            val isTablet = isTabletLayout(maxWidth)
            val phoneLandscape = isPhoneLandscape(maxWidth)
            Surface(
                modifier = if (isTablet) {
                    Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .border(1.dp, chrome.tabDivider.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                        .clickable(enabled = false) {}
                } else {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .heightIn(max = 620.dp)
                        .clickable(enabled = false) {}
                },
                shape = if (isTablet) RoundedCornerShape(24.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = chrome.omnibox
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!isTablet) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(chrome.tabDivider)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(chrome.toolbar)
                            .padding(horizontal = 16.dp, vertical = if (phoneLandscape) 4.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Reading list",
                            style = MaterialTheme.typography.titleMedium,
                            color = chrome.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onSaveCurrentOffline) {
                            Text("Save offline", color = chrome.omniboxFocusRing)
                        }
                        TextButton(onClick = onAddCurrentPage) {
                            Text("Add page", color = chrome.omniboxFocusRing)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(chrome.toolbar)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReadingListFilter.entries.forEach { opt ->
                            val count = when (opt) {
                                ReadingListFilter.ALL -> items.size
                                ReadingListFilter.OFFLINE -> items.count { it.offlineFileName != null }
                                ReadingListFilter.LINK_ONLY -> items.count { it.offlineFileName == null }
                            }
                            FilterChip(
                                selected = filter == opt,
                                onClick = { filter = opt },
                                label = {
                                    Text(
                                        "${opt.label} $count",
                                        style = MaterialTheme.typography.labelMedium.tabular()
                                    )
                                },
                                modifier = Modifier.height(34.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.5f))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        if (filtered.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().height(SkinkSizes.emptyStateMinHeight)) {
                                SkinkStateView(
                                    kind = UiStateKind.EMPTY,
                                    title = if (items.isEmpty()) "No saved pages yet" else "No matching pages",
                                    message = if (items.isEmpty()) "Add the current page to read it later or save an offline snapshot." else "Try another filter."
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = chrome.activeTab,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(0.5.dp, chrome.tabDivider.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    filtered.forEachIndexed { index, item ->
                                        val isOffline = item.offlineFileName != null
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenItem(item) }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(chrome.omnibox),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (isOffline) Icons.Rounded.CloudDone else Icons.Rounded.Link,
                                                    contentDescription = null,
                                                    tint = if (isOffline) Color(0xFF1E8E3E) else chrome.iconTint,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = item.title.ifBlank { hostOf(item.url) },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = chrome.primaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    ChromeTagChip(
                                                        label = if (isOffline) "Saved offline" else "Link only",
                                                        accent = if (isOffline) Color(0xFF1E8E3E) else chrome.secondaryText
                                                    )
                                                    Text(
                                                        text = hostOf(item.url),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = chrome.secondaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            ReadingCircleAction(
                                                icon = Icons.Rounded.Delete,
                                                contentDescription = "Remove ${item.title}",
                                                tint = MaterialTheme.colorScheme.error,
                                                onClick = { onRemoveItem(item) }
                                            )
                                        }
                                        if (index < filtered.lastIndex) {
                                            HorizontalDivider(
                                                thickness = 1.dp,
                                                color = chrome.tabDivider.copy(alpha = 0.35f),
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingCircleAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(chrome.omnibox)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint ?: chrome.iconTint,
            modifier = Modifier.size(18.dp)
        )
    }
}
