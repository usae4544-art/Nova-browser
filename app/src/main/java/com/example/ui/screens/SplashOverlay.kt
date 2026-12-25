package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.consumeAllTouches
import com.example.ui.theme.LocalNovaGlassColors
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val FlagshipEaseOut = CubicBezierEasing(0.16f, 1.0f, 0.3f, 1.0f)

@Composable
fun SplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val glass = LocalNovaGlassColors.current
    val isDark = glass.isDark

    val bgColor = if (isDark) Color(0xFF090A0D) else Color(0xFFF6F7FA)
    val domeColor = if (isDark) Color(0xFF1A1E28) else Color(0xFFFFFFFF)
    val auraColor = if (isDark) Color(0xFF283556) else Color(0xFFD6E2FA)
    val tileTop = if (isDark) Color(0xFF1A1D26) else Color(0xFFFFFFFF)
    val tileBottom = if (isDark) Color(0xFF0E1015) else Color(0xFFEDF0F6)
    val tileRimTop = if (isDark) Color(0xFF6B778F) else Color(0xFFFFFFFF)
    val tileRimBottom = if (isDark) Color(0xFF2E3543) else Color(0xFFD2D9E5)
    val wordColor = if (isDark) Color(0xFFF6F7FA) else Color(0xFF0D111A)
    val subColor = if (isDark) Color(0xFF848C9C) else Color(0xFF6C7584)

    val tileProgress = remember { Animatable(0f) }
    val tileAlpha = remember { Animatable(0f) }
    val auraAlpha = remember { Animatable(0f) }
    val specularSweep = remember { Animatable(-0.35f) }
    val wordProgress = remember { Animatable(0f) }
    val subProgress = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            launch { auraAlpha.animateTo(1f, tween(520, easing = FlagshipEaseOut)) }
            launch { tileAlpha.animateTo(1f, tween(340, easing = FlagshipEaseOut)) }
            launch { tileProgress.animateTo(1f, tween(680, easing = FlagshipEaseOut)) }
            launch {
                delay(240L)
                wordProgress.animateTo(1f, tween(560, easing = FlagshipEaseOut))
            }
            launch {
                delay(360L)
                subProgress.animateTo(1f, tween(500, easing = FlagshipEaseOut))
            }
            launch {
                delay(380L)
                specularSweep.animateTo(1.35f, tween(680, easing = FlagshipEaseOut))
            }
            delay(1180L)
            launch { auraAlpha.animateTo(0f, tween(280)) }
            exitProgress.animateTo(1f, tween(320, easing = FlagshipEaseOut))
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(260, easing = FlagshipEaseOut))
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .consumeAllTouches()
                .graphicsLayer { alpha = 1f - exitProgress.value }
                .background(bgColor)
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val center = Offset(w * 0.5f, h * 0.46f)
                    val domeBrush = Brush.radialGradient(
                        colors = listOf(domeColor.copy(alpha = 0.88f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.36f),
                        radius = (w * 0.92f).coerceAtLeast(1f)
                    )
                    val auraBrush = Brush.radialGradient(
                        colors = listOf(auraColor, Color.Transparent),
                        center = center,
                        radius = (w * 0.62f).coerceAtLeast(1f)
                    )
                    onDrawBehind {
                        drawRect(brush = domeBrush)
                        if (auraAlpha.value > 0.01f) {
                            drawCircle(
                                brush = auraBrush,
                                radius = w * 0.62f,
                                center = center,
                                alpha = auraAlpha.value * (if (isDark) 0.52f else 0.38f)
                            )
                        }
                    }
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer {
                    val liftExit = exitProgress.value * 24.dp.toPx()
                    translationY = -liftExit
                }
            ) {
                val tileShape = RoundedCornerShape(26.dp)
                val blurDp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    ((1f - tileProgress.value) * 8f).coerceAtLeast(0f).dp
                } else {
                    0.dp
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(104.dp)
                        .graphicsLayer {
                            val enterScale = 0.87f + 0.13f * tileProgress.value
                            val exitScale = 1f + 0.07f * exitProgress.value
                            scaleX = enterScale * exitScale
                            scaleY = enterScale * exitScale
                            translationY = (1f - tileProgress.value) * 18.dp.toPx()
                            alpha = tileAlpha.value
                        }
                        .then(
                            if (blurDp > 0.25.dp) {
                                Modifier.blur(blurDp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                            } else {
                                Modifier
                            }
                        )
                        .shadow(
                            elevation = if (isDark) 24.dp else 18.dp,
                            shape = tileShape,
                            ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.14f),
                            spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.12f)
                        )
                        .clip(tileShape)
                        .background(Brush.verticalGradient(listOf(tileTop, tileBottom)))
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(listOf(tileRimTop.copy(alpha = 0.78f), tileRimBottom)),
                            shape = tileShape
                        )
                        .drawWithContent {
                            drawContent()
                            val p = specularSweep.value
                            if (p > -0.3f && p < 1.3f) {
                                val w = size.width
                                val h = size.height
                                val cx = p * w
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = if (isDark) 0.18f else 0.30f),
                                            Color.Transparent
                                        ),
                                        start = Offset(cx - w * 0.28f, 0f),
                                        end = Offset(cx + w * 0.28f, h)
                                    )
                                )
                            }
                        }
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nova_icon_fg),
                        contentDescription = stringResource(R.string.cd_nova_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(19.dp))
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Masked baseline wipe reveal (classic flagship typography entrance)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.clip(RoundedCornerShape(0.dp))
                ) {
                    Text(
                        text = stringResource(R.string.nova_brand_display),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        letterSpacing = 9.sp,
                        color = wordColor,
                        modifier = Modifier.graphicsLayer {
                            translationY = (1f - wordProgress.value) * 38.dp.toPx()
                            alpha = wordProgress.value
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.clip(RoundedCornerShape(0.dp))
                ) {
                    Text(
                        text = stringResource(R.string.nova_brand_subtitle),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        letterSpacing = 4.5.sp,
                        color = subColor,
                        modifier = Modifier.graphicsLayer {
                            translationY = (1f - subProgress.value) * 14.dp.toPx()
                            alpha = subProgress.value * 0.88f
                        }
                    )
                }
            }
        }
    }
}
