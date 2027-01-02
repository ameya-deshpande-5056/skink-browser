package org.skink.browser.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.skink.browser.data.DarkModeOption
import org.skink.browser.data.TabGroupColor

/**
 * Centralized design tokens for Skink Browser.
 * Screens must reference these tokens instead of hard-coding colors, spacing, shapes, or durations.
 */
object SkinkSpacing {
    val none: Dp = 0.dp
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
    val xxxl: Dp = 48.dp
    val touchTargetMin: Dp = 48.dp
    val toolbarHeight: Dp = 56.dp
    val toolbarHeightCompact: Dp = 48.dp
    val addressBarHeight: Dp = 44.dp
    val progressHeight: Dp = 2.dp
    val stateIconSize: Dp = 40.dp
    val dividerThickness: Dp = 1.dp
}

/** Component dimensions. Keep every fixed size here so screens stay aligned. */
object SkinkSizes {
    val iconXs: Dp = 16.dp
    val iconSm: Dp = 20.dp
    val iconMd: Dp = 24.dp
    val iconLg: Dp = 32.dp
    val iconTile: Dp = 40.dp
    val iconTileLarge: Dp = 48.dp
    val badgeHeight: Dp = 22.dp
    val tabStripHeight: Dp = 48.dp
    val tabItemHeight: Dp = 48.dp
    val tabItemMaxWidth: Dp = 224.dp
    val tabItemMinWidth: Dp = 128.dp
    val tabCloseSize: Dp = 36.dp
    val tabPreviewHeight: Dp = 136.dp
    val tabPreviewThumbnailHeight: Dp = 72.dp
    val tabFaviconSize: Dp = 18.dp
    val activeBorder: Dp = 2.dp
    val navRailWidth: Dp = 80.dp
    val navRailItemHeight: Dp = 64.dp
    val settingsNavWidth: Dp = 248.dp
    val settingsNavWidthMedium: Dp = 212.dp
    val emptyStateMinHeight: Dp = 240.dp
    val listPaneWidth: Dp = 360.dp
    val sidePanelWidth: Dp = 380.dp
    val sidePanelMinWidth: Dp = 300.dp
    val sidePanelMaxWidth: Dp = 520.dp
    val detailPaneMinWidth: Dp = 420.dp
    val readableContentMaxWidth: Dp = 880.dp
    val dialogMaxWidth: Dp = 560.dp
    val sheetMaxWidth: Dp = 640.dp
    val popupWidth: Dp = 400.dp
    val popupMinHeight: Dp = 200.dp
    val popupMaxHeight: Dp = 560.dp
    val searchFieldHeight: Dp = 48.dp
    val downloadRowMinHeight: Dp = 76.dp
    val statTileMinWidth: Dp = 132.dp
    val progressBarHeight: Dp = 4.dp
    val segmentBarHeight: Dp = 6.dp
    val chipHeight: Dp = 36.dp
    val monogramBox: Dp = 36.dp
    val stepperButton: Dp = 40.dp
    val previewGridMinWidth: Dp = 156.dp
    val ntpTitletWidth: Dp = 96.dp
    val dialogMaxHeight: Dp = 620.dp
    val dialogListMaxHeight: Dp = 340.dp
    val stepperValueWidth: Dp = 44.dp
}

/** Corner radii. Material 3 shape slots are derived from these values. */
object SkinkRadii {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val pill: Dp = 999.dp
}

object SkinkElevation {
    val none: Dp = 0.dp
    val subtle: Dp = 1.dp
    val bar: Dp = 2.dp
}

object SkinkGroupColors {
    fun colorOf(color: TabGroupColor): Color = when (color) {
        TabGroupColor.BLUE -> Color(0xFF2563EB)
        TabGroupColor.GREEN -> Color(0xFF16A34A)
        TabGroupColor.ORANGE -> Color(0xFFEA580C)
        TabGroupColor.PURPLE -> Color(0xFF7C3AED)
        TabGroupColor.RED -> Color(0xFFDC2626)
        TabGroupColor.TEAL -> Color(0xFF0D9488)
    }
}

object SkinkMotion {
    const val fastMs: Int = 150
    const val standardMs: Int = 220
    const val slowMs: Int = 300
    val standardEasing = FastOutSlowInEasing

    fun durationMs(context: android.content.Context, baseMs: Int): Int {
        val scale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        return if (scale == 0f) 0 else baseMs
    }
}

val SkinkShapes = Shapes(
    extraSmall = RoundedCornerShape(SkinkRadii.xs),
    small = RoundedCornerShape(SkinkRadii.sm),
    medium = RoundedCornerShape(SkinkRadii.md),
    large = RoundedCornerShape(SkinkRadii.lg),
    extraLarge = RoundedCornerShape(SkinkRadii.xl)
)

val SkinkPillShape = RoundedCornerShape(SkinkRadii.pill)

// Platform sans-serif (Roboto on Android) keeps the APK small and respects system font metrics.
private val BaseText = TextStyle(fontFamily = FontFamily.SansSerif)

val SkinkTypography = Typography(
    titleLarge = BaseText.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = BaseText.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = BaseText.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = BaseText.copy(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = BaseText.copy(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = BaseText.copy(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = BaseText.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = BaseText.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = BaseText.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
)

// Fixed calm neutral palette with a single teal-green accent for actions and state.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0F6B54),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2EFE5),
    onPrimaryContainer = Color(0xFF062E24),
    secondary = Color(0xFF4B635B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCEE8DE),
    onSecondaryContainer = Color(0xFF082019),
    background = Color(0xFFF9FAF9),
    onBackground = Color(0xFF191C1B),
    surface = Color(0xFFF9FAF9),
    onSurface = Color(0xFF191C1B),
    surfaceVariant = Color(0xFFECEFEE),
    onSurfaceVariant = Color(0xFF434947),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF3F5F4),
    surfaceContainer = Color(0xFFEDF0EF),
    surfaceContainerHigh = Color(0xFFE7EAE9),
    surfaceContainerHighest = Color(0xFFE1E4E3),
    surfaceDim = Color(0xFFD9DCDB),
    surfaceBright = Color(0xFFF9FAF9),
    outline = Color(0xFF737976),
    outlineVariant = Color(0xFFC3C9C6),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF6CD6B7),
    onPrimary = Color(0xFF00382B),
    primaryContainer = Color(0xFF005140),
    onPrimaryContainer = Color(0xFFD2EFE5),
    secondary = Color(0xFFB3CCC2),
    onSecondary = Color(0xFF1E352D),
    secondaryContainer = Color(0xFF344B43),
    onSecondaryContainer = Color(0xFFCEE8DE),
    background = Color(0xFF121413),
    onBackground = Color(0xFFE1E3E1),
    surface = Color(0xFF121413),
    onSurface = Color(0xFFE1E3E1),
    surfaceVariant = Color(0xFF202422),
    onSurfaceVariant = Color(0xFFC1C7C4),
    surfaceContainerLowest = Color(0xFF0C0F0E),
    surfaceContainerLow = Color(0xFF1A1D1C),
    surfaceContainer = Color(0xFF1E2220),
    surfaceContainerHigh = Color(0xFF282C2A),
    surfaceContainerHighest = Color(0xFF333735),
    surfaceDim = Color(0xFF121413),
    surfaceBright = Color(0xFF383C3A),
    outline = Color(0xFF8B928F),
    outlineVariant = Color(0xFF3F4543),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val PrivateColors = darkColorScheme(
    primary = Color(0xFFB9A6F5),
    onPrimary = Color(0xFF271754),
    primaryContainer = Color(0xFF3E2D6D),
    onPrimaryContainer = Color(0xFFE6DEFF),
    background = Color(0xFF14121B),
    onBackground = Color(0xFFE6E1EC),
    surface = Color(0xFF14121B),
    onSurface = Color(0xFFE6E1EC),
    surfaceVariant = Color(0xFF231F2E),
    onSurfaceVariant = Color(0xFFC7C2D1),
    surfaceContainerLowest = Color(0xFF0E0C15),
    surfaceContainerLow = Color(0xFF1B1824),
    surfaceContainer = Color(0xFF201C2B),
    surfaceContainerHigh = Color(0xFF2A2636),
    surfaceContainerHighest = Color(0xFF353041),
    surfaceDim = Color(0xFF14121B),
    surfaceBright = Color(0xFF3A3547),
    outline = Color(0xFF918B9B),
    outlineVariant = Color(0xFF443F50),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

/**
 * Semantic colours that stay stable across themes and dynamic colour. Every state also has
 * an icon and a text label so status never relies on colour alone.
 */
data class SkinkSemanticColors(
    val secure: Color,
    val warning: Color,
    val mutedText: Color,
    val divider: Color,
    val statusDownloading: Color,
    val statusQueued: Color,
    val statusPaused: Color,
    val statusCompleted: Color,
    val statusFailed: Color,
    val statusCanceled: Color
)

private val LightSemanticColors = SkinkSemanticColors(
    secure = Color(0xFF0F6B54),
    warning = Color(0xFFB25E09),
    mutedText = Color(0xFF5F6563),
    divider = Color(0xFFE0E3E1),
    statusDownloading = Color(0xFF0F6B54),
    statusQueued = Color(0xFF5F6563),
    statusPaused = Color(0xFF8A5A00),
    statusCompleted = Color(0xFF1F6E43),
    statusFailed = Color(0xFFBA1A1A),
    statusCanceled = Color(0xFF5F6563)
)

private val DarkSemanticColors = SkinkSemanticColors(
    secure = Color(0xFF6CD6B7),
    warning = Color(0xFFFFB74D),
    mutedText = Color(0xFF9CA3A0),
    divider = Color(0xFF2B2F2D),
    statusDownloading = Color(0xFF6CD6B7),
    statusQueued = Color(0xFF9CA3A0),
    statusPaused = Color(0xFFFFB74D),
    statusCompleted = Color(0xFF7DDC9B),
    statusFailed = Color(0xFFFFB4AB),
    statusCanceled = Color(0xFF9CA3A0)
)

private val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

object SkinkThemeTokens {
    val semantic: SkinkSemanticColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSemanticColors.current
}

@Composable
fun SkinkTheme(
    darkModeOption: DarkModeOption = DarkModeOption.SYSTEM,
    isPrivateTab: Boolean = false,
    allowDynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val dark = when (darkModeOption) {
        DarkModeOption.SYSTEM -> isSystemInDarkTheme()
        DarkModeOption.LIGHT -> false
        DarkModeOption.DARK -> true
    } || isPrivateTab

    val context = LocalContext.current
    val colorScheme = when {
        isPrivateTab -> PrivateColors
        allowDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        dark -> DarkColors
        else -> LightColors
    }

    val semantic = if (isPrivateTab) {
        DarkSemanticColors.copy(
            statusDownloading = PrivateColors.primary,
            secure = PrivateColors.primary
        )
    } else if (dark) DarkSemanticColors else LightSemanticColors

    val chromeColors = when {
        isPrivateTab -> PrivateChromeColors
        dark -> DarkChromeColors
        else -> LightChromeColors
    }

    CompositionLocalProvider(
        LocalSemanticColors provides semantic,
        LocalChromeColors provides chromeColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SkinkTypography,
            shapes = SkinkShapes,
            content = content
        )
    }
}
