package org.skink.browser.ui.theme

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Strict desktop-tablet layout gate: returns true only on tablet-sized devices
 * (`smallestScreenWidthDp >= 600`) whose current window width is also at least `600.dp`.
 * Phones rotated into landscape stay strictly on the compact phone layout, and narrow
 * split-screen windows on tablets collapse to compact.
 */
@Composable
fun isDesktopTabletLayout(maxWidth: Dp): Boolean =
    LocalConfiguration.current.smallestScreenWidthDp >= 600 && maxWidth >= 600.dp

/**
 * Returns true on phones rotated into landscape (`!isDesktopTabletLayout && ORIENTATION_LANDSCAPE`),
 * letting UI chrome tighten vertical height and handle camera cutouts without altering
 * portrait phones or tablets.
 */
@Composable
fun isPhoneLandscape(maxWidth: Dp): Boolean =
    !isDesktopTabletLayout(maxWidth) &&
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

/**
 * Chrome Refresh (Material 3) inspired surface and content tokens for Skink Browser's
 * tab strip, toolbar, omnibox, and tab switcher.
 */
@Immutable
data class ChromeColors(
    val tabStrip: Color,
    val toolbar: Color,
    val activeTab: Color,
    val omnibox: Color,
    val omniboxFocusRing: Color,
    val tabDivider: Color,
    val iconTint: Color,
    val iconDisabledTint: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val progressTrack: Color,
    val progressIndicator: Color,
    val newTabButtonBg: Color,
    val tabHoverBg: Color,
    val isPrivate: Boolean = false
)

val LightChromeColors = ChromeColors(
    tabStrip = Color(0xFFD3E3FD),
    toolbar = Color(0xFFFFFFFF),
    activeTab = Color(0xFFFFFFFF),
    omnibox = Color(0xFFF0F4F9),
    omniboxFocusRing = Color(0xFF0B57D0),
    tabDivider = Color(0xFFA8C7FA),
    iconTint = Color(0xFF444746),
    iconDisabledTint = Color(0xFF444746).copy(alpha = 0.38f),
    primaryText = Color(0xFF1F1F1F),
    secondaryText = Color(0xFF5E5E5E),
    progressTrack = Color(0xFFD3E3FD),
    progressIndicator = Color(0xFF0B57D0),
    newTabButtonBg = Color(0xFFA8C7FA).copy(alpha = 0.35f),
    tabHoverBg = Color(0xFFFFFFFF).copy(alpha = 0.45f),
    isPrivate = false
)

val DarkChromeColors = ChromeColors(
    tabStrip = Color(0xFF1F2022),
    toolbar = Color(0xFF35363A),
    activeTab = Color(0xFF35363A),
    omnibox = Color(0xFF202124),
    omniboxFocusRing = Color(0xFF8AB4F8),
    tabDivider = Color(0xFF4A4C50),
    iconTint = Color(0xFFC4C7C5),
    iconDisabledTint = Color(0xFFC4C7C5).copy(alpha = 0.38f),
    primaryText = Color(0xFFE3E3E3),
    secondaryText = Color(0xFF9AA0A6),
    progressTrack = Color(0xFF2A2B2E),
    progressIndicator = Color(0xFF8AB4F8),
    newTabButtonBg = Color(0xFF4A4C50).copy(alpha = 0.45f),
    tabHoverBg = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    isPrivate = false
)

/**
 * Distinct dark violet surface tint for private browsing tabs so private mode is
 * unmistakable at a glance while keeping strong text and icon contrast.
 */
val PrivateChromeColors = ChromeColors(
    tabStrip = Color(0xFF1B1626),
    toolbar = Color(0xFF2F2842),
    activeTab = Color(0xFF2F2842),
    omnibox = Color(0xFF1E192B),
    omniboxFocusRing = Color(0xFFB9A6F5),
    tabDivider = Color(0xFF4E4368),
    iconTint = Color(0xFFD5CCE8),
    iconDisabledTint = Color(0xFFD5CCE8).copy(alpha = 0.38f),
    primaryText = Color(0xFFEDE8F7),
    secondaryText = Color(0xFFACA2C4),
    progressTrack = Color(0xFF261F36),
    progressIndicator = Color(0xFFB9A6F5),
    newTabButtonBg = Color(0xFF4E4368).copy(alpha = 0.55f),
    tabHoverBg = Color(0xFFB9A6F5).copy(alpha = 0.12f),
    isPrivate = true
)

val LocalChromeColors = staticCompositionLocalOf { LightChromeColors }

object ChromeThemeTokens {
    val colors: ChromeColors
        @Composable
        @ReadOnlyComposable
        get() = LocalChromeColors.current
}
