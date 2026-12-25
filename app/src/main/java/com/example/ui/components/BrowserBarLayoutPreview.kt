package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNovaGlassColors
import com.example.ui.theme.MintSecure

/**
 * Interactive Live Preview showing exactly what happens to the browser viewport
 * when the user independently shows or hides the Top Floating Bar and Bottom Liquid Dock.
 */
@Composable
fun BrowserBarLayoutPreview(
    showTopBar: Boolean,
    showBottomBar: Boolean,
    onSetShowTopBar: (Boolean) -> Unit,
    onSetShowBottomBar: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalNovaGlassColors.current
    val haptic = LocalHapticFeedback.current

    val infiniteTransition = rememberInfiniteTransition(label = "live_preview_motion")
    val shimmerShift by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "preview_shimmer"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.52f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "preview_pulse"
    )
    val gentleScrollOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "preview_scroll"
    )

    val contentTopPadding by animateDpAsState(
        targetValue = if (showTopBar) 56.dp else 26.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "preview_top_inset"
    )
    val contentBottomPadding by animateDpAsState(
        targetValue = if (showBottomBar) 48.dp else 14.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "preview_bottom_inset"
    )

    val layoutSummary = when {
        showTopBar && showBottomBar -> "Both Top & Bottom floating bars active"
        showTopBar && !showBottomBar -> "Top Bar only · Full-bleed bottom + corner menu handle"
        !showTopBar && showBottomBar -> "Bottom Dock only · Clean edge-to-edge top view"
        else -> "Ultra Clean Full View · Both bars hidden (corner handle active)"
    }

    val viewportBg = if (glass.isDark) Color(0xFF0A0D12) else Color(0xFFF8FAFC)
    val cardBg = if (glass.isDark) Color(0xFF161B24) else Color(0xFFFFFFFF)
    val borderColor = if (glass.isDark) Color(0xFF262E3D) else Color(0xFFE2E8F0)

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("bars_live_preview_section")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(glass.accentStart.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = glass.accentStart,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = "Live Layout Preview",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MintSecure.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .graphicsLayer { alpha = pulseAlpha }
                        .background(MintSecure)
                )
                Text(
                    text = "Tap bars",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MintSecure
                )
            }
        }

        // Miniature Interactive Phone Browser Preview Frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(228.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            glass.accentStart.copy(alpha = if (glass.isDark) 0.16f else 0.10f),
                            MaterialTheme.colorScheme.surface,
                            glass.accentEnd.copy(alpha = if (glass.isDark) 0.14f else 0.08f)
                        )
                    )
                )
                .border(
                    width = 1.3.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            glass.accentStart.copy(alpha = 0.65f),
                            glass.glassBorderTop,
                            glass.accentEnd.copy(alpha = 0.48f)
                        )
                    ),
                    shape = RoundedCornerShape(26.dp)
                )
                .padding(8.dp)
        ) {
            // Miniature Webpage Viewport that dynamically expands when bars are hidden
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(19.dp))
                    .background(viewportBg)
                    .border(0.75.dp, borderColor, RoundedCornerShape(19.dp))
            ) {
                // Soft background ambient accent blobs
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(92.dp)
                        .offset(x = 22.dp, y = (-18).dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(glass.accentStart.copy(alpha = 0.18f), Color.Transparent)
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .size(84.dp)
                        .offset(x = (-18).dp, y = 20.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(glass.accentEnd.copy(alpha = 0.16f), Color.Transparent)
                            )
                        )
                )

                // Simulated Live Webpage Content inside preview (gentle vertical drift)
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = 12.dp,
                            end = 12.dp,
                            top = contentTopPadding,
                            bottom = contentBottomPadding
                        )
                        .graphicsLayer { translationY = gentleScrollOffset }
                ) {
                    // Simulated mini video player hero banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1.18f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        glass.accentStart.copy(alpha = if (glass.isDark) 0.34f else 0.22f),
                                        if (glass.isDark) Color(0xFF1E293B) else Color(0xFFE0ECFF),
                                        glass.accentEnd.copy(alpha = if (glass.isDark) 0.28f else 0.18f)
                                    )
                                )
                            )
                            .border(
                                width = 0.75.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        glass.accentStart.copy(alpha = 0.45f),
                                        glass.accentEnd.copy(alpha = 0.38f)
                                    )
                                ),
                                shape = RoundedCornerShape(13.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        // Subtle traveling highlight sheen
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .graphicsLayer { translationX = shimmerShift * 260f }
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = if (glass.isDark) 0.08f else 0.26f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.68f)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                                    glass.accentStart.copy(alpha = 0.55f)
                                                )
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.92f)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(glass.accentEnd.copy(alpha = 0.55f))
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(listOf(glass.accentStart, glass.accentEnd))
                                    )
                                    .graphicsLayer {
                                        val s = 0.94f + (pulseAlpha * 0.08f)
                                        scaleX = s
                                        scaleY = s
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Simulated webpage article rows
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.82f)
                    ) {
                        val tints = listOf(glass.accentStart, glass.accentEnd)
                        repeat(2) { idx ->
                            val chipTint = tints[idx]
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(cardBg)
                                    .border(0.6.dp, borderColor, RoundedCornerShape(11.dp))
                                    .padding(8.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 22.dp, height = 4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(chipTint.copy(alpha = 0.72f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.78f)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.94f)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f))
                                    )
                                }
                            }
                        }
                    }
                }

                // Mini Device Status Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "9:41",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            modifier = Modifier.size(9.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.BatteryFull,
                            contentDescription = null,
                            tint = MintSecure.copy(alpha = 0.9f),
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }

                // Mini Top Floating Liquid Glass Omnibox Pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = showTopBar,
                    enter = slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(start = 10.dp, end = 10.dp, top = 19.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(glass.glassSurfaceStrong.copy(alpha = if (glass.isDark) 0.84f else 0.92f))
                            .border(
                                width = 0.9.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        glass.accentStart.copy(alpha = 0.72f),
                                        glass.accentEnd.copy(alpha = 0.45f)
                                    )
                                ),
                                shape = RoundedCornerShape(50)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetShowTopBar(false)
                            }
                            .padding(horizontal = 9.dp)
                            .testTag("preview_mini_top_bar")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(15.dp)
                                    .clip(CircleShape)
                                    .background(MintSecure.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MintSecure,
                                    modifier = Modifier.size(9.dp)
                                )
                            }
                            Text(
                                text = "nova.browser",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(glass.accentStart.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = glass.accentStart,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                }

                // Mini Bottom Floating iPhone Liquid Glass Dock
                androidx.compose.animation.AnimatedVisibility(
                    visible = showBottomBar,
                    enter = slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .clip(RoundedCornerShape(50))
                            .background(glass.glassSurfaceStrong.copy(alpha = if (glass.isDark) 0.86f else 0.94f))
                            .border(
                                width = 0.95.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        glass.accentStart.copy(alpha = 0.65f),
                                        glass.glassBorderTop,
                                        glass.accentEnd.copy(alpha = 0.55f)
                                    )
                                ),
                                shape = RoundedCornerShape(50)
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetShowBottomBar(false)
                            }
                            .padding(horizontal = 10.dp)
                            .testTag("preview_mini_bottom_bar")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                tint = glass.accentStart,
                                modifier = Modifier.size(13.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = 7.dp, height = 1.5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(glass.accentStart)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            glass.accentStart.copy(alpha = 0.24f),
                                            glass.accentEnd.copy(alpha = 0.20f)
                                        )
                                    )
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = glass.accentStart,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(15.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(glass.accentStart.copy(alpha = 0.14f))
                                .border(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(listOf(glass.accentStart, glass.accentEnd)),
                                    shape = RoundedCornerShape(4.dp)
                                )
                        ) {
                            Text(
                                text = "4",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                // Mini Corner Quick-Access Handle Preview (shown automatically when Bottom Dock is hidden)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !showBottomBar,
                    enter = fadeIn() + scaleIn(initialScale = 0.72f),
                    exit = fadeOut() + scaleOut(targetScale = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        glass.accentStart.copy(alpha = 0.85f),
                                        glass.accentEnd.copy(alpha = 0.80f)
                                    )
                                )
                            )
                            .border(
                                width = 0.9.dp,
                                color = Color.White.copy(alpha = 0.55f),
                                shape = CircleShape
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetShowBottomBar(true)
                            }
                            .testTag("preview_corner_handle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Quick menu handle preview",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Animated Live Explanation Caption
        AnimatedContent(
            targetState = layoutSummary,
            transitionSpec = {
                (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 })
                    .togetherWith(fadeOut(tween(120)))
            },
            label = "bars_preview_caption"
        ) { caption ->
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = glass.accentStart,
                modifier = Modifier.testTag("bars_preview_summary")
            )
        }

        // Quick 1-Tap Layout Presets
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GlassPillChip(
                label = "Both",
                active = showTopBar && showBottomBar,
                onClick = {
                    onSetShowTopBar(true)
                    onSetShowBottomBar(true)
                },
                testTagName = "preset_bars_both",
                modifier = Modifier.weight(1f)
            )
            GlassPillChip(
                label = "Bottom",
                active = !showTopBar && showBottomBar,
                onClick = {
                    onSetShowTopBar(false)
                    onSetShowBottomBar(true)
                },
                testTagName = "preset_bars_bottom_only",
                modifier = Modifier.weight(1f)
            )
            GlassPillChip(
                label = "Top",
                active = showTopBar && !showBottomBar,
                onClick = {
                    onSetShowTopBar(true)
                    onSetShowBottomBar(false)
                },
                testTagName = "preset_bars_top_only",
                modifier = Modifier.weight(1f)
            )
            GlassPillChip(
                label = "Clean",
                active = !showTopBar && !showBottomBar,
                onClick = {
                    onSetShowTopBar(false)
                    onSetShowBottomBar(false)
                },
                testTagName = "preset_bars_clean",
                modifier = Modifier.weight(1f)
            )
        }
    }
}
