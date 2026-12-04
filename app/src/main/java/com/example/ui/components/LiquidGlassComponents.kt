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
 * Living Liquid Glass ambient backdrop with subtle drifting aurora light fields
 * so transparent iPhone-style glass surfaces visibly float over living depth.
 */
@Composable
fun NovaWallpaperBackground(
    isIncognito: Boolean,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") backdropBlur: Dp = 0.dp
) {
    val glass = LocalNovaGlassColors.current

    Box(modifier = modifier.fillMaxSize()) {
        if (glass.isDark) {
            val drawableId = if (isIncognito) {
                R.drawable.img_incognito_bg_1795429851061
            } else {
                R.drawable.img_liquid_glass_bg_1795429831472
            }
            Image(
                painter = painterResource(id = drawableId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            val scrimBrush = remember(glass.isIncognito) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.24f),
                        Color.Black.copy(alpha = 0.12f),
                        Color.Black.copy(alpha = 0.34f)
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBrush)
            )
        } else {
            val lightBgBrush = remember {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFC0CEE6),
                        Color(0xFFCCC8E3),
                        Color(0xFFB8D2E8),
                        Color(0xFFC5D0E6)
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(lightBgBrush)
            )
        }

        // Cached ambient aurora light orbs (zero per-frame allocations / zero idle GPU churn)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val orb1 = Offset(x = w * 0.28f, y = h * 0.23f)
                    val orb2 = Offset(x = w * 0.78f, y = h * 0.64f)
                    val orbAlpha = if (glass.isDark) 0.16f else 0.14f
                    val brush1 = Brush.radialGradient(
                        colors = listOf(glass.accentStart.copy(alpha = orbAlpha), Color.Transparent),
                        center = orb1,
                        radius = (w * 0.65f).coerceAtLeast(1f)
                    )
                    val brush2 = Brush.radialGradient(
                        colors = listOf(glass.accentEnd.copy(alpha = orbAlpha * 0.9f), Color.Transparent),
                        center = orb2,
                        radius = (w * 0.60f).coerceAtLeast(1f)
                    )
                    onDrawBehind {
                        drawCircle(brush = brush1, radius = w * 0.65f, center = orb1)
                        drawCircle(brush = brush2, radius = w * 0.60f, center = orb2)
                    }
                }
        )
    }
}

/**
 * Crystal-clear translucent Liquid Glass card / container with whisper-thin refractive rim.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    strong: Boolean = false,
    accentBorder: Boolean = false,
    elevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val baseFill = if (strong) glass.glassSurfaceStrong else glass.glassSurface
    val fillBrush = remember(baseFill, strong) {
        Brush.verticalGradient(
            colors = listOf(
                baseFill.copy(alpha = (baseFill.alpha * 1.02f).coerceAtMost(0.98f)),
                baseFill.copy(alpha = (baseFill.alpha * (if (strong) 0.96f else 0.92f)).coerceAtLeast(0.55f))
            )
        )
    }

    val borderBrush = remember(
        accentBorder,
        glass.isDark,
        glass.accentStart,
        glass.accentEnd,
        glass.glassBorderTop,
        glass.glassBorderBottom
    ) {
        if (accentBorder) {
            Brush.linearGradient(
                listOf(
                    glass.accentStart.copy(alpha = 0.56f),
                    Color.White.copy(alpha = if (glass.isDark) 0.24f else 0.48f),
                    glass.accentEnd.copy(alpha = 0.46f)
                )
            )
        } else {
            Brush.verticalGradient(listOf(glass.glassBorderTop, glass.glassBorderBottom))
        }
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (glass.isDark) 0.34f else 0.14f),
                spotColor = glass.glowColor
            )
            .clip(shape)
            .background(fillBrush)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val topSpecularBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (glass.isDark) 0.08f else 0.12f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = (h * 0.28f).coerceAtLeast(12f)
                )
                val strongSheenBrush = if (strong && w > 0f && h > 0f) {
                    val bandX = 0.42f * w
                    Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (glass.isDark) 0.055f else 0.065f),
                            glass.accentStart.copy(alpha = if (glass.isDark) 0.05f else 0.045f),
                            Color.Transparent
                        ),
                        start = Offset(bandX - w * 0.35f, 0f),
                        end = Offset(bandX + w * 0.35f, h * 0.85f)
                    )
                } else null
                onDrawWithContent {
                    drawRect(brush = topSpecularBrush)
                    if (strongSheenBrush != null) {
                        drawRect(brush = strongSheenBrush)
                    }
                    drawContent()
                }
            }
            .border(
                width = 0.95.dp,
                brush = borderBrush,
                shape = shape
            ),
        content = content
    )
}

/**
 * Rich colorful Pro floating capsule with cosmic cyan/violet glow, dual-tone rim,
 * and glossy GPU gradient sheen (zero RuntimeShader or blur overhead).
 */
@Composable
fun IphoneLiquidGlassPill(
    modifier: Modifier = Modifier,
    accentGlow: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val pillShape = RoundedCornerShape(50)

    val glassBodyBrush = remember(glass.isDark, glass.isIncognito, accentGlow, glass.accentStart, glass.accentEnd) {
        if (glass.isDark) {
            if (glass.isIncognito) {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF331B5E).copy(alpha = 0.94f),
                        Color(0xFF211142).copy(alpha = 0.96f),
                        Color(0xFF170B30).copy(alpha = 0.97f)
                    )
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0F2954).copy(alpha = 0.94f),
                        Color(0xFF0B1C3D).copy(alpha = 0.96f),
                        Color(0xFF10244D).copy(alpha = 0.97f)
                    )
                )
            }
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFFE6F0FE),
                    Color(0xFFD7E8FC),
                    Color(0xFFE1EAFF)
                )
            )
        }
    }

    val refractiveRimBrush = remember(glass.isDark, glass.isIncognito, accentGlow, glass.accentStart, glass.accentEnd) {
        val secondaryGlow = if (glass.isIncognito) glass.accentEnd else Color(0xFF60A5FA)
        if (accentGlow) {
            Brush.linearGradient(
                colors = listOf(
                    glass.accentStart.copy(alpha = if (glass.isDark) 0.78f else 0.72f),
                    Color.White.copy(alpha = if (glass.isDark) 0.34f else 0.72f),
                    secondaryGlow.copy(alpha = if (glass.isDark) 0.66f else 0.62f)
                )
            )
        } else if (glass.isDark) {
            Brush.linearGradient(
                colors = listOf(
                    glass.accentStart.copy(alpha = 0.56f),
                    Color.White.copy(alpha = 0.24f),
                    secondaryGlow.copy(alpha = 0.46f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF93C5FD).copy(alpha = 0.75f),
                    Color.White.copy(alpha = 0.85f),
                    Color(0xFF60A5FA).copy(alpha = 0.65f)
                )
            )
        }
    }

    val ambientShadowColor = if (glass.isIncognito) glass.accentEnd else Color(0xFF2563EB)
    Box(
        modifier = modifier
            .shadow(
                elevation = if (accentGlow) 12.dp else 8.dp,
                shape = pillShape,
                ambientColor = ambientShadowColor.copy(alpha = if (glass.isDark) 0.34f else 0.20f),
                spotColor = glass.accentStart.copy(alpha = if (glass.isDark) 0.46f else 0.28f)
            )
            .clip(pillShape)
            .background(glassBodyBrush)
            .drawWithCache {
                val w = size.width
                val h = size.height
                val sheenEnd = if (glass.isIncognito) glass.accentEnd else Color(0xFF3B82F6)
                val sheenBrush = Brush.horizontalGradient(
                    colors = listOf(
                        glass.accentStart.copy(alpha = if (glass.isDark) 0.14f else 0.12f),
                        Color.White.copy(alpha = if (glass.isDark) 0.08f else 0.18f),
                        sheenEnd.copy(alpha = if (glass.isDark) 0.14f else 0.10f)
                    )
                )
                val topRimGlow = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (glass.isDark) 0.11f else 0.26f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = (h * 0.45f).coerceAtLeast(10f)
                )
                onDrawWithContent {
                    if (w > 0f) {
                        drawRect(brush = sheenBrush)
                        drawRect(brush = topRimGlow)
                    }
                    drawContent()
                }
            }
            .border(
                width = if (accentGlow) 1.15.dp else 1.0.dp,
                brush = refractiveRimBrush,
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
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
        label = "liquid_lens_x"
    )
    val lensW by animateFloatAsState(
        targetValue = targetBounds?.second ?: 0f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 360f),
        label = "liquid_lens_w"
    )

    val distPx = if (targetBounds != null) abs(targetBounds.first - lensX) else 0f
    val maxStretchPx = with(density) { 18.dp.toPx() }
    val stretchPx = (distPx * 0.24f).coerceIn(0f, maxStretchPx)
    val stretchLeft = if (targetBounds != null && targetBounds.first < lensX) stretchPx * 0.5f else 0f
    val glideLiftScale = 1f + (stretchPx / with(density) { 96.dp.toPx() }).coerceIn(0f, 0.08f)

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
                    val lensWidthDp = with(density) { (lensW + stretchPx).toDp() }
                    val pillShape = RoundedCornerShape(50)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((lensX - stretchLeft).roundToInt(), 0) }
                            .width(lensWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleY = glideLiftScale
                            }
                            .clip(pillShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        glass.accentStart.copy(alpha = if (glass.isDark) 0.34f else 0.28f),
                                        glass.accentEnd.copy(alpha = if (glass.isDark) 0.28f else 0.22f)
                                    )
                                )
                            )
                            .border(
                                width = 0.9.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (glass.isDark) 0.38f else 0.50f),
                                        glass.accentStart.copy(alpha = 0.45f)
                                    )
                                ),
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
                if (active) {
                    Brush.horizontalGradient(
                        listOf(
                            glass.accentStart.copy(alpha = 0.24f),
                            glass.accentEnd.copy(alpha = 0.22f)
                        )
                    )
                } else {
                    Brush.verticalGradient(listOf(glass.glassSurface, glass.glassSurface.copy(alpha = glass.glassSurface.alpha * 0.85f)))
                }
            )
            .border(
                width = 0.9.dp,
                brush = if (active) {
                    Brush.horizontalGradient(
                        listOf(
                            glass.accentStart.copy(alpha = 0.52f),
                            glass.accentEnd.copy(alpha = 0.45f)
                        )
                    )
                } else {
                    Brush.verticalGradient(listOf(glass.glassBorderTop, glass.glassBorderBottom))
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
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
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
                        .blur(radius = 8.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    edgeTint.copy(alpha = 0.72f * leftEdgeFraction),
                                    glass.glassSurface.copy(alpha = 0.28f * leftEdgeFraction),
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
                        .blur(radius = 8.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    glass.glassSurface.copy(alpha = 0.28f * rightEdgeFraction),
                                    edgeTint.copy(alpha = 0.72f * rightEdgeFraction)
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
            accentGlow = true,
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
                modifier = Modifier
                    .drawWithCache {
                        val w = size.width
                        val sheenBrush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (glass.isDark) 0.08f else 0.09f),
                                glass.accentStart.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            startX = 0.22f * w,
                            endX = 0.78f * w
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(brush = sheenBrush)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 11.dp)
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
