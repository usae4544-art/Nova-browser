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
        glassSurface = Color(0xFF14171C),
        glassSurfaceStrong = Color(0xFF1A1E25),
        glassBorderTop = Color(0xFF262B34),
        glassBorderBottom = Color(0xFF222730),
        accentStart = ElectricCyan,
        accentEnd = LuminousViolet,
        glowColor = Color(0x14000000),
        chipActiveBg = Color(0x244F8EF7),
        isDark = true,
        isIncognito = false
    )
}

private val NovaDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1B2B48),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = LuminousViolet,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF252445),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = AuroraMagenta,
    onTertiary = Color(0xFFFFFFFF),
    background = DeepCosmicBg,
    onBackground = TextPrimaryDark,
    surface = DeepCosmicSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DeepCosmicElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0xFF2E3440),
    error = CoralDanger,
    onError = Color(0xFFFFFFFF)
)

private val NovaIncognitoColorScheme = darkColorScheme(
    primary = IncognitoHighlight,
    onPrimary = Color(0xFF1C1033),
    primaryContainer = Color(0xFF2E2147),
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = IncognitoAccent,
    onSecondary = Color(0xFF180E2B),
    secondaryContainer = Color(0xFF281D3D),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = Color(0xFFC084FC),
    onTertiary = Color(0xFF1B0D30),
    background = IncognitoBg,
    onBackground = TextPrimaryDark,
    surface = IncognitoSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = IncognitoElevated,
    onSurfaceVariant = Color(0xFFB8AECA),
    outline = Color(0xFF392E4D),
    error = CoralDanger,
    onError = Color(0xFFFFFFFF)
)

private val NovaLightColorScheme = lightColorScheme(
    primary = FrostPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = FrostSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEFF6FF),
    onSecondaryContainer = Color(0xFF1E40AF),
    tertiary = FrostTertiary,
    onTertiary = Color.White,
    background = FrostLightBg,
    onBackground = FrostOnBg,
    surface = FrostLightSurface,
    onSurface = FrostOnBg,
    surfaceVariant = FrostLightElevated,
    onSurfaceVariant = FrostOnSurfaceVariant,
    outline = Color(0xFFD1D5DB),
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
            glassSurface = IncognitoSurface,
            glassSurfaceStrong = Color(0xFF1E1928),
            glassBorderTop = Color(0xFF332945),
            glassBorderBottom = Color(0xFF2B223B),
            accentStart = IncognitoAccent,
            accentEnd = Color(0xFF7C3AED),
            glowColor = Color(0x1A000000),
            chipActiveBg = Color(0x2BA78BFA),
            isDark = true,
            isIncognito = true
        )
        useDark -> NovaGlassColors(
            glassSurface = DeepCosmicSurface,
            glassSurfaceStrong = Color(0xFF1A1E25),
            glassBorderTop = Color(0xFF262B34),
            glassBorderBottom = Color(0xFF222730),
            accentStart = ElectricCyan,
            accentEnd = LuminousViolet,
            glowColor = Color(0x14000000),
            chipActiveBg = Color(0x244F8EF7),
            isDark = true,
            isIncognito = false
        )
        else -> NovaGlassColors(
            glassSurface = FrostLightSurface,
            glassSurfaceStrong = FrostLightSurface,
            glassBorderTop = Color(0xFFE5E7EB),
            glassBorderBottom = Color(0xFFDDE2E9),
            accentStart = FrostPrimary,
            accentEnd = FrostTertiary,
            glowColor = Color(0x0D0F172A),
            chipActiveBg = Color(0x1A2563EB),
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
