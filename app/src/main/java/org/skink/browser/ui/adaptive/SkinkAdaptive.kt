package org.skink.browser.ui.adaptive

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration

/** Window width classes based on the Android adaptive-apps guidance (600dp / 840dp). */
enum class SkinkWidthClass { COMPACT, MEDIUM, EXPANDED }

/** Window height classes used for landscape and split-screen adjustments (480dp / 900dp). */
enum class SkinkHeightClass { COMPACT, MEDIUM, EXPANDED }

@Immutable
data class SkinkWindowInfo(
    val widthClass: SkinkWidthClass,
    val heightClass: SkinkHeightClass,
    val widthDp: Int,
    val heightDp: Int
) {
    val isCompact: Boolean get() = widthClass == SkinkWidthClass.COMPACT
    val isTablet: Boolean get() = widthClass != SkinkWidthClass.COMPACT
    val supportsTwoPane: Boolean get() = widthClass == SkinkWidthClass.EXPANDED
    val isExpandedWidth: Boolean get() = widthClass == SkinkWidthClass.EXPANDED
    val isLandscape: Boolean get() = widthDp > heightDp
    val isShort: Boolean get() = heightClass == SkinkHeightClass.COMPACT
}

@Composable
fun rememberSkinkWindowInfo(): SkinkWindowInfo {
    val config = LocalConfiguration.current
    val width = config.screenWidthDp
    val height = config.screenHeightDp
    val smallest = config.smallestScreenWidthDp
    return remember(width, height, smallest) {
        val info = skinkWindowInfoFor(width, height)
        if (smallest < 600 && info.widthClass != SkinkWidthClass.COMPACT) {
            info.copy(widthClass = SkinkWidthClass.COMPACT)
        } else {
            info
        }
    }
}

fun skinkWindowInfoFor(widthDp: Int, heightDp: Int): SkinkWindowInfo {
    val widthClass = when {
        widthDp >= 840 -> SkinkWidthClass.EXPANDED
        widthDp >= 600 -> SkinkWidthClass.MEDIUM
        else -> SkinkWidthClass.COMPACT
    }
    val heightClass = when {
        heightDp >= 900 -> SkinkHeightClass.EXPANDED
        heightDp >= 480 -> SkinkHeightClass.MEDIUM
        else -> SkinkHeightClass.COMPACT
    }
    return SkinkWindowInfo(widthClass, heightClass, widthDp, heightDp)
}

/** Top-level destinations. Phones reach them through the browser menu; tablets get a rail. */
enum class SkinkDestination(val label: String) {
    BROWSER("Browser"),
    DOWNLOADS("Downloads"),
    BOOKMARKS("Bookmarks"),
    HISTORY("History"),
    EXTENSIONS("Extensions"),
    FILES("Files"),
    SETTINGS("Settings");

    val icon: ImageVector
        get() = when (this) {
            BROWSER -> Icons.Rounded.Language
            DOWNLOADS -> Icons.Rounded.Download
            BOOKMARKS -> Icons.Rounded.Bookmark
            HISTORY -> Icons.Rounded.History
            EXTENSIONS -> Icons.Rounded.Extension
            FILES -> Icons.Rounded.Folder
            SETTINGS -> Icons.Rounded.Settings
        }
}
