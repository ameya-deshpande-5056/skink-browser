package org.skink.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.skink.browser.browser.ReaderArticle
import org.skink.browser.ui.components.hostOf
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.isPhoneLandscape
import org.skink.browser.ui.theme.isDesktopTabletLayout

private enum class ReaderTone(val label: String, val bg: Color, val fg: Color, val muted: Color) {
    THEME("Theme", Color.Unspecified, Color.Unspecified, Color.Unspecified),
    LIGHT("Light", Color(0xFFFFFFFF), Color(0xFF1F1F1F), Color(0xFF5E5E5E)),
    SEPIA("Sepia", Color(0xFFF6F0E4), Color(0xFF2E261C), Color(0xFF6B5D4D)),
    DARK("Dark", Color(0xFF202124), Color(0xFFE3E3E3), Color(0xFF9AA0A6))
}

@Composable
fun ReaderModeOverlay(
    article: ReaderArticle,
    sourceUrl: String,
    isSpeaking: Boolean,
    onToggleReadAloud: () -> Unit,
    onStopReadAloud: () -> Unit,
    onTranslate: () -> Unit,
    onSavePdf: () -> Unit,
    onPrint: () -> Unit,
    onClose: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    var tone by remember { mutableStateOf(ReaderTone.THEME) }
    var useSerif by remember { mutableStateOf(false) }
    var fontScale by remember { mutableFloatStateOf(1.0f) }
    var showAppearance by remember { mutableStateOf(false) }

    val bg = if (tone == ReaderTone.THEME) chrome.activeTab else tone.bg
    val fg = if (tone == ReaderTone.THEME) chrome.primaryText else tone.fg
    val muted = if (tone == ReaderTone.THEME) chrome.secondaryText else tone.muted
    val host = remember(sourceUrl) { hostOf(sourceUrl) }
    val fontFamily = if (useSerif) FontFamily.Serif else FontFamily.SansSerif

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = bg
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
        ) {
            val isTablet = isDesktopTabletLayout(maxWidth)
            val phoneLandscape = isPhoneLandscape(maxWidth)
            val horizontalPad = if (isTablet) 24.dp else 20.dp
            val readingMaxWidth = if (phoneLandscape) 640.dp else 680.dp

            Column(modifier = Modifier.fillMaxSize()) {
                // Floating pill toolbar at top
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = if (phoneLandscape) 4.dp else 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = chrome.toolbar,
                        tonalElevation = 2.dp,
                        modifier = Modifier.border(1.dp, chrome.tabDivider.copy(alpha = 0.6f), CircleShape)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ReaderToolbarCircleButton(
                                icon = Icons.Rounded.TextFields,
                                contentDescription = "Typography and tone",
                                active = showAppearance,
                                onClick = { showAppearance = !showAppearance }
                            )
                            ReaderToolbarCircleButton(
                                icon = Icons.Rounded.Translate,
                                contentDescription = "Translate page",
                                onClick = onTranslate
                            )
                            ReaderToolbarCircleButton(
                                icon = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.RecordVoiceOver,
                                contentDescription = if (isSpeaking) "Stop read aloud" else "Read aloud",
                                active = isSpeaking,
                                onClick = onToggleReadAloud
                            )
                            ReaderToolbarCircleButton(
                                icon = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Save as PDF",
                                onClick = onSavePdf
                            )
                            ReaderToolbarCircleButton(
                                icon = Icons.Rounded.Print,
                                contentDescription = "Print",
                                onClick = onPrint
                            )
                            ReaderToolbarCircleButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Exit reader mode",
                                onClick = onClose
                            )
                        }
                    }
                }

                if (showAppearance) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = chrome.omnibox,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .widthIn(max = 440.dp)
                            .align(Alignment.CenterHorizontally)
                            .border(0.75.dp, chrome.tabDivider.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Tone", style = MaterialTheme.typography.labelMedium, color = chrome.secondaryText, modifier = Modifier.width(56.dp))
                                ReaderTone.entries.forEach { option ->
                                    FilterChip(
                                        selected = tone == option,
                                        onClick = { tone = option },
                                        label = { Text(option.label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.height(32.dp)
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Font", style = MaterialTheme.typography.labelMedium, color = chrome.secondaryText, modifier = Modifier.width(56.dp))
                                FilterChip(
                                    selected = !useSerif,
                                    onClick = { useSerif = false },
                                    label = { Text("Sans", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.height(32.dp)
                                )
                                FilterChip(
                                    selected = useSerif,
                                    onClick = { useSerif = true },
                                    label = { Text("Serif", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.height(32.dp)
                                )
                                Spacer(Modifier.weight(1f))
                                FilterChip(
                                    selected = false,
                                    onClick = { fontScale = (fontScale - 0.1f).coerceAtLeast(0.8f) },
                                    label = { Text("A-", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.height(32.dp)
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { fontScale = (fontScale + 0.1f).coerceAtMost(1.5f) },
                                    label = { Text("A+", style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.height(32.dp)
                                )
                            }
                        }
                    }
                }

                // Scrollable reading column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = readingMaxWidth)
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPad, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = (24f * fontScale).sp,
                                lineHeight = (32f * fontScale).sp
                            ),
                            color = fg
                        )
                        if (host.isNotBlank()) {
                            Text(
                                text = host,
                                style = MaterialTheme.typography.labelMedium,
                                color = muted
                            )
                        }
                        HorizontalDivider(thickness = 1.dp, color = chrome.tabDivider.copy(alpha = 0.45f))
                        article.paragraphs.forEach { p ->
                            Text(
                                text = p,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFamily = fontFamily,
                                    fontSize = (16f * fontScale).sp,
                                    lineHeight = (26f * fontScale).sp
                                ),
                                color = fg
                            )
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }

                // Docked Read Aloud mini-player when speaking
                if (isSpeaking) {
                    Surface(
                        color = chrome.toolbar,
                        tonalElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.75.dp, chrome.tabDivider.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = chrome.omniboxFocusRing,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Reading aloud",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = chrome.primaryText,
                                    maxLines = 1
                                )
                                Text(
                                    text = article.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = chrome.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ReaderToolbarCircleButton(
                                icon = Icons.Rounded.Stop,
                                contentDescription = "Stop reading aloud",
                                active = true,
                                onClick = onStopReadAloud
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderToolbarCircleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (active) chrome.omniboxFocusRing.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) chrome.omniboxFocusRing else chrome.iconTint,
            modifier = Modifier.size(18.dp)
        )
    }
}
