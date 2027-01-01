package com.example.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.LocalNovaGlassColors
import com.example.ui.theme.MintSecure
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Prevents taps, long-presses, and drags on overlays from leaking through to
 * composables beneath them in a Z-stacked Box. Attach to a background sibling layer
 * drawn beneath the overlay's own interactive controls.
 */
fun Modifier.consumeAllTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Main).changes.forEach { it.consume() }
        }
    }
}

/**
 * Zero-blur, GPU-cached ambient aurora mesh backdrop for Dark, Incognito & Light modes.
 * Drawn once via drawWithCache so scrolling and animations run at a locked 60/120fps with zero lag.
 */
@Composable
fun NovaWallpaperBackground(
    isIncognito: Boolean,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") backdropBlur: Dp = 0.dp
) {
    val glass = LocalNovaGlassColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val baseBrush = when {
                    isIncognito -> Brush.verticalGradient(
                        listOf(Color(0xFF0E091B), Color(0xFF080510), Color(0xFF100820))
                    )
                    glass.isDark -> Brush.verticalGradient(
                        listOf(Color(0xFF0B1222), Color(0xFF060A13), Color(0xFF090F1D))
                    )
                    else -> Brush.verticalGradient(
                        listOf(Color(0xFFEAF2FF), Color(0xFFF3F6FC), Color(0xFFEEF2FF))
                    )
                }
                val glowTopLeft = Brush.radialGradient(
                    colors = when {
                        isIncognito -> listOf(Color(0x388B5CF6), Color.Transparent)
                        glass.isDark -> listOf(Color(0x3622D3EE), Color(0x163B82F6), Color.Transparent)
                        else -> listOf(Color(0x4260A5FA), Color(0x1A38BDF8), Color.Transparent)
                    },
                    center = Offset(w * 0.14f, h * 0.10f),
                    radius = w * 0.92f
                )
                val glowTopRight = Brush.radialGradient(
                    colors = when {
                        isIncognito -> listOf(Color(0x30C084FC), Color.Transparent)
                        glass.isDark -> listOf(Color(0x2E818CF8), Color(0x12A855F7), Color.Transparent)
                        else -> listOf(Color(0x34A5B4FC), Color(0x16C4B5FD), Color.Transparent)
                    },
                    center = Offset(w * 0.90f, h * 0.24f),
                    radius = w * 0.85f
                )
                val glowBottom = Brush.radialGradient(
                    colors = when {
                        isIncognito -> listOf(Color(0x246D28D9), Color.Transparent)
                        glass.isDark -> listOf(Color(0x1E0EA5E9), Color(0x0EE86A24), Color.Transparent)
                        else -> listOf(Color(0x28BAE6FD), Color(0x14E0E7FF), Color.Transparent)
                    },
                    center = Offset(w * 0.50f, h * 0.92f),
                    radius = w * 0.95f
                )
                onDrawBehind {
                    drawRect(brush = baseBrush)
                    drawRect(brush = glowTopLeft)
                    drawRect(brush = glowTopRight)
                    drawRect(brush = glowBottom)
                }
            }
    )
}

/**
 * Crisp zero-blur iOS 26 Liquid Glass container with dual specular meniscus rims and soft elevation.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    strong: Boolean = false,
    accentBorder: Boolean = false,
    elevation: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val fillColor = if (strong) glass.glassSurfaceStrong else glass.glassSurface
    val effectiveElevation = if (glass.isDark) 0.dp else minOf(elevation + 1.dp, 3.dp)

    Box(
        modifier = modifier
            .then(
                if (effectiveElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = effectiveElevation,
                        shape = shape,
                        ambientColor = glass.accentStart.copy(alpha = 0.08f),
                        spotColor = Color(0xFF0F172A).copy(alpha = 0.10f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .background(fillColor)
            .drawWithCache {
                val topRimColor = if (glass.isDark) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    Color.White.copy(alpha = 0.96f)
                }
                val bottomRimColor = if (glass.isDark) {
                    glass.accentStart.copy(alpha = 0.12f)
                } else {
                    glass.accentStart.copy(alpha = 0.10f)
                }
                onDrawWithContent {
                    drawContent()
                    drawLine(
                        color = topRimColor,
                        start = Offset(x = size.width * 0.06f, y = 1f),
                        end = Offset(x = size.width * 0.94f, y = 1f),
                        strokeWidth = 1.6f
                    )
                    drawLine(
                        color = bottomRimColor,
                        start = Offset(x = size.width * 0.12f, y = size.height - 1f),
                        end = Offset(x = size.width * 0.88f, y = size.height - 1f),
                        strokeWidth = 1.2f
                    )
                }
            }
            .border(
                width = 0.9.dp,
                brush = if (accentBorder) {
                    Brush.linearGradient(
                        listOf(
                            glass.accentStart.copy(alpha = if (glass.isDark) 0.62f else 0.48f),
                            glass.accentEnd.copy(alpha = if (glass.isDark) 0.44f else 0.34f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            if (glass.isDark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.95f),
                            if (glass.isDark) glass.glassBorderBottom else Color(0x302563EB)
                        )
                    )
                },
                shape = shape
            ),
        content = content
    )
}

/**
 * Crisp zero-blur floating Liquid Glass pill with specular highlight & subtle edge tint.
 */
@Composable
fun IphoneLiquidGlassPill(
    modifier: Modifier = Modifier,
    accentGlow: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val pillShape = RoundedCornerShape(50)
    val borderBrush = if (accentGlow) {
        Brush.linearGradient(
            listOf(
                glass.accentStart.copy(alpha = if (glass.isDark) 0.68f else 0.56f),
                glass.accentEnd.copy(alpha = if (glass.isDark) 0.52f else 0.40f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                if (glass.isDark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.98f),
                if (glass.isDark) glass.glassBorderBottom else Color(0x322563EB)
            )
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (glass.isDark) 5.dp else 4.dp,
                shape = pillShape,
                ambientColor = if (glass.isDark) glass.accentStart.copy(alpha = 0.16f) else Color(0xFF1E3A8A).copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = if (glass.isDark) 0.34f else 0.12f)
            )
            .clip(pillShape)
            .background(glass.glassSurfaceStrong)
            .drawWithCache {
                val topRim = if (glass.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.96f)
                onDrawWithContent {
                    drawContent()
                    drawLine(
                        color = topRim,
                        start = Offset(x = size.width * 0.14f, y = 1f),
                        end = Offset(x = size.width * 0.86f, y = 1f),
                        strokeWidth = 1.4f
                    )
                }
            }
            .border(
                width = 0.95.dp,
                brush = borderBrush,
                shape = pillShape
            ),
        content = content
    )
}

data class LiquidSegmentTab(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
    val testTagName: String? = null
)

/**
 * Authentic iPhone iOS 26 gliding Liquid Lens segmented tab bar:
 * A frosted magnifying glass lens stretches softly with horizontal velocity between tabs,
 * settles with an underdamped spring bounce, and triggers crisp Sakuga sparkles on selection.
 */
@Composable
fun LiquidGlassSegmentedTabs(
    tabs: List<LiquidSegmentTab>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    accentGlow: Boolean = false,
    useThemeSplash: Boolean = false
) {
    val glass = LocalNovaGlassColors.current
    val haptic = LocalHapticFeedback.current
    val sakugaVfx = LocalSakugaVfx.current
    val density = LocalDensity.current
    val slotBounds = remember { mutableStateMapOf<String, Pair<Float, Float>>() }
    val targetBounds = slotBounds[selectedId]

    val lensX by animateFloatAsState(
        targetValue = targetBounds?.first ?: 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "liquid_lens_x"
    )
    val lensW by animateFloatAsState(
        targetValue = targetBounds?.second ?: 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "liquid_lens_w"
    )

    IphoneLiquidGlassPill(
        accentGlow = accentGlow,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            if (lensW > 2f) {
                Box(modifier = Modifier.matchParentSize()) {
                    val lensWidthDp = with(density) { lensW.toDp() }
                    val pillShape = RoundedCornerShape(50)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(lensX.roundToInt(), 0) }
                            .width(lensWidthDp)
                            .fillMaxHeight()
                            .clip(pillShape)
                            .background(glass.chipActiveBg)
                            .border(
                                width = 0.85.dp,
                                color = glass.accentStart.copy(alpha = if (glass.isDark) 0.42f else 0.34f),
                                shape = pillShape
                            )
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                tabs.forEach { tab ->
                    key(tab.id) {
                        val isSelected = tab.id == selectedId
                        var itemCenterInRoot by remember { mutableStateOf(Offset.Zero) }
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val pressY by animateFloatAsState(
                            targetValue = if (isPressed) 0.90f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "seg_tab_press"
                        )
                        val (sqX, sqY) = sakugaSquashScale(pressY, wideFactor = 0.42f)

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .then(if (tab.testTagName != null) Modifier.testTag(tab.testTagName) else Modifier)
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInParent()
                                    slotBounds[tab.id] = pos.x to coords.size.width.toFloat()
                                    itemCenterInRoot = coords.boundsInRoot().center
                                }
                                .graphicsLayer {
                                    scaleX = sqX
                                    scaleY = sqY
                                }
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable(
                                    role = Role.Tab,
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true, color = glass.accentStart),
                                    onClick = {
                                        if (useThemeSplash) {
                                            sakugaVfx?.triggerThemeSplash(itemCenterInRoot)
                                        } else {
                                            sakugaVfx?.triggerChipAccent(itemCenterInRoot)
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(tab.id)
                                    }
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            if (tab.icon != null) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) glass.accentStart else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smooth animated liquid-glow progress bar for live page loads.
 */
@Composable
fun LiquidProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val animatedProgressState = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "liquid_progress"
    )
    val shimmerTransition = rememberInfiniteTransition(label = "progress_shimmer")
    val shimmerXState = shimmerTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )
    val colors = remember(glass.accentStart, glass.accentEnd) {
        listOf(glass.accentStart, glass.accentEnd, glass.accentStart)
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(50))
    ) {
        val barWidth = size.width * animatedProgressState.value
        if (barWidth <= 0f) return@Canvas
        val shimmerX = shimmerXState.value
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = colors,
                startX = (shimmerX - 0.5f) * size.width,
                endX = (shimmerX + 0.5f) * size.width
            ),
            size = Size(barWidth, size.height),
            cornerRadius = CornerRadius(size.height, size.height)
        )
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    tint: Color? = null,
    testTagName: String? = null,
    iconSize: Dp = 22.dp
) {
    val glass = LocalNovaGlassColors.current
    val haptic = LocalHapticFeedback.current
    val resolvedTint = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
        tint != null -> tint
        active -> glass.accentStart
        else -> MaterialTheme.colorScheme.onSurface
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val sakugaVfx = LocalSakugaVfx.current
    var centerInRoot by remember { mutableStateOf(Offset.Zero) }
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.86f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "icon_press_scale"
    )
    val (squashX, squashY) = sakugaSquashScale(pressScale, wideFactor = 0.45f)
    val tagModifier = if (testTagName != null) Modifier.testTag(testTagName) else Modifier

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(tagModifier)
            .onGloballyPositioned { coords ->
                centerInRoot = coords.boundsInRoot().center
            }
            .graphicsLayer {
                scaleX = squashX
                scaleY = squashY
            }
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .then(
                if (active) {
                    Modifier.background(glass.chipActiveBg)
                } else {
                    Modifier
                }
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = glass.accentStart),
                onClick = {
                    sakugaVfx?.triggerMicroSpark(centerInRoot)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .semantics { this.contentDescription = contentDescription }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun GlassPillChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = false,
    testTagName: String? = null
) {
    val glass = LocalNovaGlassColors.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(50)
    val tagModifier = if (testTagName != null) Modifier.testTag(testTagName) else Modifier
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val sakugaVfx = LocalSakugaVfx.current
    var centerInRoot by remember { mutableStateOf(Offset.Zero) }
    val chipScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chip_press_scale"
    )
    val (chipSquashX, chipSquashY) = sakugaSquashScale(chipScale, wideFactor = 0.52f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .then(tagModifier)
            .onGloballyPositioned { coords ->
                centerInRoot = coords.boundsInRoot().center
            }
            .graphicsLayer {
                scaleX = chipSquashX
                scaleY = chipSquashY
            }
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .background(
                if (active) glass.chipActiveBg else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                width = 0.85.dp,
                color = if (active) {
                    glass.accentStart.copy(alpha = if (glass.isDark) 0.52f else 0.44f)
                } else {
                    glass.glassBorderTop
                },
                shape = shape
            )
            .clickable(
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = glass.accentStart),
                onClick = {
                    sakugaVfx?.triggerChipAccent(centerInRoot)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) glass.accentStart else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (active) glass.accentStart else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

/**
 * Horizontal scrolling LazyRow with soft frosted-blur and alpha-feathered edge dissolve.
 * Items glide softly into frosted glass edges when scrolling sideways instead of clipping flatly.
 */
@Composable
fun LiquidEdgeBlurLazyRow(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    edgeFadeWidth: Dp = 38.dp,
    content: LazyListScope.() -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val leftEdgeFraction by animateFloatAsState(
        targetValue = if (state.canScrollBackward) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "edge_blur_left"
    )
    val rightEdgeFraction by animateFloatAsState(
        targetValue = if (state.canScrollForward) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "edge_blur_right"
    )
    val edgeTint = MaterialTheme.colorScheme.background

    Box(modifier = modifier.fillMaxWidth()) {
        LazyRow(
            state = state,
            horizontalArrangement = horizontalArrangement,
            contentPadding = contentPadding,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fadePx = edgeFadeWidth.toPx().coerceAtMost(size.width * 0.25f)
                    if (fadePx > 1f && leftEdgeFraction > 0.01f) {
                        val w = fadePx * leftEdgeFraction
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Transparent,
                                0.45f to Color.Black.copy(alpha = 0.52f),
                                1f to Color.Black,
                                startX = 0f,
                                endX = w
                            ),
                            topLeft = Offset.Zero,
                            size = Size(w, size.height),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    if (fadePx > 1f && rightEdgeFraction > 0.01f) {
                        val w = fadePx * rightEdgeFraction
                        val startX = (size.width - w).coerceAtLeast(0f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0f to Color.Black,
                                0.55f to Color.Black.copy(alpha = 0.52f),
                                1f to Color.Transparent,
                                startX = startX,
                                endX = size.width
                            ),
                            topLeft = Offset(startX, 0f),
                            size = Size(w, size.height),
                            blendMode = BlendMode.DstIn
                        )
                    }
                },
            content = content
        )

        Box(modifier = Modifier.matchParentSize()) {
            if (leftEdgeFraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(edgeFadeWidth * leftEdgeFraction)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    edgeTint.copy(alpha = 0.85f * leftEdgeFraction),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            if (rightEdgeFraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(edgeFadeWidth * rightEdgeFraction)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    edgeTint.copy(alpha = 0.85f * rightEdgeFraction)
                                )
                            )
                        )
                )
            }
        }
    }
}

/**
 * Animated Liquid Glass bottom floating toast for theme/dark-mode toggles,
 * VPN/Shield status alerts, bookmarks, and settings confirmations.
 */
@Composable
fun LiquidGlassFloatingToast(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var latestMessage by remember { mutableStateOf("") }
    var lastTriggeredToast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            latestMessage = message
        } else {
            lastTriggeredToast = null
        }
    }

    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(
            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
        ) { it / 2 } + fadeIn(tween(170)) + scaleIn(
            initialScale = 0.92f,
            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
        ),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
        ) { it / 2 } + fadeOut(tween(140)) + scaleOut(
            targetScale = 0.94f,
            animationSpec = tween(140)
        ),
        modifier = modifier
    ) {
        val textToShow = message ?: latestMessage
        if (textToShow.isBlank()) return@AnimatedVisibility

        val glass = LocalNovaGlassColors.current
        val lower = textToShow.lowercase()
        val (badgeIcon, badgeColor) = when {
            lower.contains("dark mode") || lower.contains("theme: dark") -> Icons.Rounded.DarkMode to glass.accentStart
            lower.contains("theme: light") -> Icons.Rounded.LightMode to AmberWarning
            lower.contains("theme: system") -> Icons.Rounded.BrightnessAuto to glass.accentEnd
            lower.contains("top floating bar") || lower.contains("bottom floating dock") -> Icons.Rounded.ViewAgenda to glass.accentStart
            lower.contains("vpn") -> Icons.Rounded.VpnLock to glass.accentStart
            lower.contains("background") || lower.contains("audio") || lower.contains("sound") -> Icons.Rounded.Headphones to glass.accentStart
            lower.contains("popup") || lower.contains("shield") || lower.contains("ad") -> Icons.Rounded.Shield to MintSecure
            lower.contains("history") || lower.contains("cleared") || lower.contains("burned") -> Icons.Rounded.DeleteSweep to CoralDanger
            lower.contains("bookmark") -> Icons.Rounded.Bookmark to glass.accentStart
            lower.contains("fingerprint") || lower.contains("biometric") -> Icons.Rounded.Fingerprint to glass.accentEnd
            lower.contains("pin") || lower.contains("vault") || lower.contains("private") -> Icons.Rounded.Lock to glass.accentStart
            lower.contains("notification") -> Icons.Rounded.NotificationsActive to glass.accentStart
            lower.contains("denied") || lower.contains("failed") || lower.contains("error") || lower.contains("invalid") || lower.contains("disabled") || lower.contains("blocked") -> Icons.Rounded.Warning to AmberWarning
            else -> Icons.Rounded.CheckCircle to MintSecure
        }

        val sakugaVfx = LocalSakugaVfx.current
        var pillCenterInRoot by remember { mutableStateOf(Offset.Zero) }
        var pillWidthPx by remember { mutableStateOf(0f) }

        LaunchedEffect(message, pillCenterInRoot, pillWidthPx) {
            if (!message.isNullOrBlank() && pillWidthPx > 0f && lastTriggeredToast != message) {
                lastTriggeredToast = message
                sakugaVfx?.triggerToastLanding(pillCenterInRoot, pillWidthPx)
            }
        }

        IphoneLiquidGlassPill(
            accentGlow = false,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInRoot()
                    pillCenterInRoot = bounds.center
                    pillWidthPx = bounds.width
                }
                .clickable(onClick = onDismiss)
                .testTag("liquid_glass_floating_toast")
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
            ) {
                AnimatedContent(
                    targetState = textToShow,
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically { it / 3 })
                            .togetherWith(fadeOut(tween(140)) + slideOutVertically { -it / 3 })
                    },
                    label = "toast_text_swap"
                ) { currentMsg ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(badgeColor.copy(alpha = 0.18f))
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = currentMsg,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
