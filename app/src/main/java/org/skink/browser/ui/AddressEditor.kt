package org.skink.browser.ui

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.HistoryEntry
import org.skink.browser.data.SearchEngineEntry
import org.skink.browser.ui.screens.AddressSuggestionPanel
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import org.skink.browser.ui.components.SkinkTouchIconButton

@Composable
fun AddressEditorContent(
    urlInputState: TextFieldState,
    suggestions: List<String> = emptyList(),
    historyMatches: List<HistoryEntry> = emptyList(),
    bookmarkMatches: List<BookmarkEntry> = emptyList(),
    clipboardUrl: String? = null,
    searchEngines: List<SearchEngineEntry> = emptyList(),
    currentTemplate: String = "",
    onSelectEngine: (SearchEngineEntry) -> Unit = {},
    onOpenUrl: (String) -> Unit = {},
    onSearchQuery: (String) -> Unit = {},
    onDismiss: () -> Unit = {},
    onClose: () -> Unit = {},
    onVoiceSearch: () -> Unit = {},
    onClearSuggestions: () -> Unit = {},
    onSubmit: (String) -> Unit = {}
) {
    val focusRequester = remember { FocusRequester() }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .systemBarsPadding()
            .imePadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .padding(SkinkSpacing.xs)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SkinkSpacing.xs, vertical = SkinkSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkinkTouchIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Close address bar",
                    onClick = onClose
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(SkinkSpacing.addressBarHeight)
                        .clip(SkinkShapes.extraLarge),
                    shape = SkinkShapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = SkinkSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(SkinkSizes.iconXs),
                            tint = SkinkThemeTokens.semantic.mutedText
                        )
                        Spacer(Modifier.width(SkinkSpacing.sm))
                        BasicTextField(
                            state = urlInputState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = MaterialTheme.typography.bodyMedium.fontSize
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            onKeyboardAction = KeyboardActionHandler { onSubmit(urlInputState.text.toString()) },
                            modifier = Modifier.weight(1f).focusRequester(focusRequester),
                            decorator = { inner ->
                                if (urlInputState.text.isEmpty()) {
                                    Text(
                                        "Search or enter address",
                                        color = SkinkThemeTokens.semantic.mutedText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                inner()
                            }
                        )
                        if (urlInputState.text.isEmpty()) {
                            SkinkTouchIconButton(
                                icon = Icons.Rounded.Mic,
                                contentDescription = "Voice search",
                                onClick = onVoiceSearch
                            )
                        } else {
                            SkinkTouchIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Clear address",
                                onClick = {
                                    urlInputState.clearText()
                                    onClearSuggestions()
                                }
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { onSubmit(urlInputState.text.toString()) },
                    enabled = urlInputState.text.isNotBlank(),
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Go") }
            }
            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
            Box(modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
                AddressSuggestionPanel(
                    query = urlInputState.text.toString(),
                    suggestions = suggestions,
                    historyMatches = historyMatches,
                    bookmarkMatches = bookmarkMatches,
                    clipboardUrl = clipboardUrl,
                    searchEngines = searchEngines,
                    currentTemplate = currentTemplate,
                    onSelectEngine = onSelectEngine,
                    onOpenUrl = { url -> onSubmit(url) },
                    onSearchQuery = { q -> onSubmit(q) },
                    onDismiss = onDismiss
                )
            }
        }
    }
}
