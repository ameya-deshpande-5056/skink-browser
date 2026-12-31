package org.skink.browser.ui.theme

import android.os.Build
import android.provider.Settings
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

/**
 * Centralized design tokens for Skink Browser.
 * Screens must reference these tokens instead of hard-coding colors, spacing, shapes, or durations.
 */
object SkinkSpacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp
    val touchTargetMin: Dp = 48.dp
    val toolbarHeight: Dp = 56.dp
    val addressBarHeight: Dp = 44.dp
    val progressHeight: Dp = 2.dp
    val stateIconSize: Dp = 40.dp
}

object SkinkElevation {
    val none: Dp = 0.dp
    val subtle: Dp = 1.dp
    val bar: Dp = 2.dp
}

object SkinkMotion {
    const val fastMs: Int = 150
    const val standardMs: Int = 220
    const val slowMs: Int = 300

    fun durationMs(context: android.content.Context, baseMs: Int): Int {
        val scale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        }.getOrDefault(1f)
        return if (scale == 0f) 0 else baseMs
    }
}

val SkinkShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

val SkinkTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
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
    outline = Color(0xFF918B9B),
    outlineVariant = Color(0xFF443F50),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

data class SkinkSemanticColors(
    val secure: Color,
    val warning: Color,
    val mutedText: Color,
    val divider: Color
)

private val LocalSemanticColors = staticCompositionLocalOf {
    SkinkSemanticColors(
        secure = Color(0xFF0F6B54),
        warning = Color(0xFFB25E09),
        mutedText = Color(0xFF5F6563),
        divider = Color(0xFFE0E3E1)
    )
}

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

    val semantic = if (dark) {
        SkinkSemanticColors(
            secure = Color(0xFF6CD6B7),
            warning = Color(0xFFFFB74D),
            mutedText = Color(0xFF9CA3A0),
            divider = Color(0xFF2B2F2D)
        )
    } else {
        SkinkSemanticColors(
            secure = Color(0xFF0F6B54),
            warning = Color(0xFFB25E09),
            mutedText = Color(0xFF5F6563),
            divider = Color(0xFFE0E3E1)
        )
    }

    CompositionLocalProvider(LocalSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SkinkTypography,
            shapes = SkinkShapes,
            content = content
        )
    }
}
