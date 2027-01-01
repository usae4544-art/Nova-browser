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
        glassSurface = Color(0xE80F172A),
        glassSurfaceStrong = Color(0xF5131E33),
        glassBorderTop = Color(0x3D93C5FD),
        glassBorderBottom = Color(0x2438BDF8),
        accentStart = ElectricCyan,
        accentEnd = LuminousViolet,
        glowColor = Color(0x2A22D3EE),
        chipActiveBg = Color(0x2922D3EE),
        isDark = true,
        isIncognito = false
    )
}

private val NovaDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF031720),
    primaryContainer = Color(0xFF122B46),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = LuminousViolet,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF1E2245),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = AuroraMagenta,
    onTertiary = Color(0xFF210B38),
    background = DeepCosmicBg,
    onBackground = TextPrimaryDark,
    surface = DeepCosmicSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = DeepCosmicElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = Color(0xFF2A3B58),
    error = CoralDanger,
    onError = Color(0xFFFFFFFF)
)

private val NovaIncognitoColorScheme = darkColorScheme(
    primary = IncognitoHighlight,
    onPrimary = Color(0xFF1E0E38),
    primaryContainer = Color(0xFF332054),
    onPrimaryContainer = Color(0xFFF5F3FF),
    secondary = IncognitoAccent,
    onSecondary = Color(0xFF1A0D30),
    secondaryContainer = Color(0xFF2A1A45),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = Color(0xFFE879F9),
    onTertiary = Color(0xFF260930),
    background = IncognitoBg,
    onBackground = TextPrimaryDark,
    surface = IncognitoSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = IncognitoElevated,
    onSurfaceVariant = Color(0xFFC4B8DC),
    outline = Color(0xFF423161),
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
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF312E81),
    tertiary = FrostTertiary,
    onTertiary = Color.White,
    background = FrostLightBg,
    onBackground = FrostOnBg,
    surface = FrostLightSurface,
    onSurface = FrostOnBg,
    surfaceVariant = FrostLightElevated,
    onSurfaceVariant = FrostOnSurfaceVariant,
    outline = Color(0xFFCFD9EA),
    error = Color(0xFFE11D48),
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
            glassSurface = Color(0xEC161026),
            glassSurfaceStrong = Color(0xF51D1533),
            glassBorderTop = Color(0x47C4B5FD),
            glassBorderBottom = Color(0x268B5CF6),
            accentStart = IncognitoAccent,
            accentEnd = Color(0xFF8B5CF6),
            glowColor = Color(0x2E8B5CF6),
            chipActiveBg = Color(0x33A78BFA),
            isDark = true,
            isIncognito = true
        )
        useDark -> NovaGlassColors(
            glassSurface = Color(0xEC0F1729),
            glassSurfaceStrong = Color(0xF5142038),
            glassBorderTop = Color(0x4293C5FD),
            glassBorderBottom = Color(0x2622D3EE),
            accentStart = ElectricCyan,
            accentEnd = LuminousViolet,
            glowColor = Color(0x2822D3EE),
            chipActiveBg = Color(0x2922D3EE),
            isDark = true,
            isIncognito = false
        )
        else -> NovaGlassColors(
            glassSurface = Color(0xEEFFFFFF),
            glassSurfaceStrong = Color(0xFAFFFFFF),
            glassBorderTop = Color(0xFFFFFFFF),
            glassBorderBottom = Color(0x382563EB),
            accentStart = FrostPrimary,
            accentEnd = FrostSecondary,
            glowColor = Color(0x1C2563EB),
            chipActiveBg = Color(0x1F2563EB),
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
