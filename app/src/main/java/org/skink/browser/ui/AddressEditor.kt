package org.skink.browser.ui

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.HistoryEntry
import org.skink.browser.data.SearchEngineEntry
import org.skink.browser.ui.screens.AddressSuggestionPanel
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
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
    val chrome = ChromeThemeTokens.colors
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .statusBarsPadding()
            .navigationBarsPadding(),
        color = chrome.toolbar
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
                    tint = chrome.iconTint,
                    onClick = onClose
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(CircleShape)
                        .then(
                            if (isFocused) {
                                Modifier.border(1.5.dp, chrome.omniboxFocusRing, CircleShape)
                            } else {
                                Modifier
                            }
                        ),
                    shape = CircleShape,
                    color = chrome.omnibox
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = SkinkSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(SkinkSizes.iconXs),
                            tint = chrome.secondaryText
                        )
                        Spacer(Modifier.width(SkinkSpacing.sm))
                        BasicTextField(
                            state = urlInputState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = TextStyle(
                                color = chrome.primaryText,
                                fontSize = MaterialTheme.typography.bodyMedium.fontSize
                            ),
                            cursorBrush = SolidColor(chrome.omniboxFocusRing),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            onKeyboardAction = KeyboardActionHandler { onSubmit(urlInputState.text.toString()) },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                .onFocusChanged { isFocused = it.isFocused },
                            decorator = { inner ->
                                if (urlInputState.text.isEmpty()) {
                                    Text(
                                        "Search or enter address",
                                        color = chrome.secondaryText,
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
                                tint = chrome.iconTint,
                                onClick = onVoiceSearch
                            )
                        } else {
                            SkinkTouchIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Clear address",
                                tint = chrome.iconTint,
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
                ) { Text("Go", color = chrome.omniboxFocusRing) }
            }
            HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.5f))
            Box(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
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
