package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

@Immutable
data class NovaGlassColors(
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val glowColor: Color,
    val chipActiveBg: Color,
    val isDark: Boolean,
    val isIncognito: Boolean
) {
    val glassBorder: Color
        get() = if (isDark) glassBorderTop else glassBorderBottom
    val glassBorderStrong: Color
        get() = (if (isDark) glassBorderTop else glassBorderBottom).let {
            it.copy(alpha = (it.alpha * 1.45f).coerceAtMost(1f))
        }
}

val LocalNovaGlassColors = compositionLocalOf {
    NovaGlassColors(
        glassSurface = Color(0xFF0F0F12),
        glassSurfaceStrong = Color(0xFF18181B),
        glassBorderTop = Color(0xFF27272A),
        glassBorderBottom = Color(0xFF27272A),
        accentStart = ElectricCyan,
        accentEnd = LuminousViolet,
        glowColor = Color(0x14000000),
        chipActiveBg = Color(0xFF27272A),
        isDark = true,
        isIncognito = false
    )
}

private val NovaDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFAFAFA),
    onPrimary = Color(0xFF09090B),
    primaryContainer = Color(0xFF27272A),
    onPrimaryContainer = Color(0xFFFAFAFA),
    secondary = Color(0xFF27272A),
    onSecondary = Color(0xFFFAFAFA),
    secondaryContainer = Color(0xFF18181B),
    onSecondaryContainer = Color(0xFFE4E4E7),
    tertiary = Color(0xFFA1A1AA),
    onTertiary = Color(0xFF09090B),
    background = DeepCosmicBg,
    onBackground = TextPrimaryDark,
    surface = DeepCosmicSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DeepCosmicElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0xFF27272A),
    error = CoralDanger,
    onError = Color(0xFFFFFFFF)
)

private val NovaIncognitoColorScheme = darkColorScheme(
    primary = Color(0xFFFAFAFA),
    onPrimary = Color(0xFF09090B),
    primaryContainer = Color(0xFF27272A),
    onPrimaryContainer = Color(0xFFFAFAFA),
    secondary = Color(0xFF1C1C1F),
    onSecondary = Color(0xFFE4E4E7),
    secondaryContainer = Color(0xFF18181B),
    onSecondaryContainer = Color(0xFFE4E4E7),
    tertiary = Color(0xFFA1A1AA),
    onTertiary = Color(0xFF09090B),
    background = IncognitoBg,
    onBackground = TextPrimaryDark,
    surface = IncognitoSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = IncognitoElevated,
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF2E2E32),
    error = CoralDanger,
    onError = Color(0xFFFFFFFF)
)

private val NovaLightColorScheme = lightColorScheme(
    primary = Color(0xFF09090B),
    onPrimary = Color(0xFFFAFAFA),
    primaryContainer = Color(0xFFF4F4F5),
    onPrimaryContainer = Color(0xFF09090B),
    secondary = Color(0xFFF4F4F5),
    onSecondary = Color(0xFF18181B),
    secondaryContainer = Color(0xFFECECEF),
    onSecondaryContainer = Color(0xFF18181B),
    tertiary = Color(0xFF52525B),
    onTertiary = Color.White,
    background = FrostLightBg,
    onBackground = FrostOnBg,
    surface = FrostLightSurface,
    onSurface = FrostOnBg,
    surfaceVariant = FrostLightElevated,
    onSurfaceVariant = FrostOnSurfaceVariant,
    outline = Color(0xFFE4E4E7),
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Composable
fun resolveEffectiveDarkTheme(
    themeMode: AppThemeMode,
    isIncognito: Boolean
): Boolean {
    val systemDark = isSystemInDarkTheme()
    return when {
        isIncognito -> true
        themeMode == AppThemeMode.DARK -> true
        themeMode == AppThemeMode.LIGHT -> false
        else -> systemDark
    }
}

@Composable
fun NovaBrowserTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    isIncognito: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = resolveEffectiveDarkTheme(themeMode = themeMode, isIncognito = isIncognito)

    // Keep Android status bar and navigation bar icon contrast synced cleanly on theme change only
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(useDark) {
            val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !useDark
            insetsController.isAppearanceLightNavigationBars = !useDark
        }
    }

    val colorScheme = when {
        isIncognito -> NovaIncognitoColorScheme
        useDark -> NovaDarkColorScheme
        else -> NovaLightColorScheme
    }

    val targetGlass = when {
        isIncognito -> NovaGlassColors(
            glassSurface = Color(0xFF101012),
            glassSurfaceStrong = Color(0xFF18181B),
            glassBorderTop = Color(0xFF2E2E32),
            glassBorderBottom = Color(0xFF27272A),
            accentStart = IncognitoAccent,
            accentEnd = Color(0xFFA1A1AA),
            glowColor = Color(0x18000000),
            chipActiveBg = Color(0xFF27272A),
            isDark = true,
            isIncognito = true
        )
        useDark -> NovaGlassColors(
            glassSurface = Color(0xFF0F0F12),
            glassSurfaceStrong = Color(0xFF18181B),
            glassBorderTop = Color(0xFF27272A),
            glassBorderBottom = Color(0xFF27272A),
            accentStart = ElectricCyan,
            accentEnd = LuminousViolet,
            glowColor = Color(0x14000000),
            chipActiveBg = Color(0xFF27272A),
            isDark = true,
            isIncognito = false
        )
        else -> NovaGlassColors(
            glassSurface = Color(0xFFFFFFFF),
            glassSurfaceStrong = Color(0xFFFFFFFF),
            glassBorderTop = Color(0xFFE4E4E7),
            glassBorderBottom = Color(0xFFE4E4E7),
            accentStart = FrostPrimary,
            accentEnd = FrostSecondary,
            glowColor = Color(0x0A000000),
            chipActiveBg = Color(0xFFF4F4F5),
            isDark = false,
            isIncognito = false
        )
    }

    val animSpec = tween<Color>(durationMillis = 150)
    val animatedSurface by animateColorAsState(targetGlass.glassSurface, animSpec, label = "glass_surface")
    val animatedSurfaceStrong by animateColorAsState(targetGlass.glassSurfaceStrong, animSpec, label = "glass_strong")
    val animatedBorderTop by animateColorAsState(targetGlass.glassBorderTop, animSpec, label = "glass_border_top")
    val animatedBorderBottom by animateColorAsState(targetGlass.glassBorderBottom, animSpec, label = "glass_border_bottom")
    val animatedAccentStart by animateColorAsState(targetGlass.accentStart, animSpec, label = "glass_accent_start")
    val animatedAccentEnd by animateColorAsState(targetGlass.accentEnd, animSpec, label = "glass_accent_end")

    val glassColors = targetGlass.copy(
        glassSurface = animatedSurface,
        glassSurfaceStrong = animatedSurfaceStrong,
        glassBorderTop = animatedBorderTop,
        glassBorderBottom = animatedBorderBottom,
        accentStart = animatedAccentStart,
        accentEnd = animatedAccentEnd
    )

    CompositionLocalProvider(LocalNovaGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NovaTypography
        ) {
            CompositionLocalProvider(LocalContentColor provides colorScheme.onSurface) {
                content()
            }
        }
    }
}
