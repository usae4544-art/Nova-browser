package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.consumeAllTouches
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Hardware-watch inspired Obsidian Pro boot screen with zero blur passes:
 * crisp 60-tick bezel sweep ring, sharp emblem lock-in, and fast handover to UI.
 */
@Composable
fun SplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val dialProgress = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(0.76f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            launch {
                contentAlpha.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
            }
            launch {
                emblemScale.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
            }
            dialProgress.animateTo(1f, animationSpec = tween(520, easing = LinearOutSlowInEasing))
            delay(150L)
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF101727),
                            Color(0xFF070A12),
                            Color(0xFF030408)
                        )
                    )
                )
                .consumeAllTouches(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = contentAlpha.value
                }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(164.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val p = dialProgress.value.coerceIn(0f, 1f)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerRadius = (size.minDimension / 2f) - 6.dp.toPx()

                        // Precision watch-dial perimeter ticks
                        val tickCount = 60
                        for (i in 0 until tickCount) {
                            val angleDeg = i * (360f / tickCount) - 90f
                            val rad = (angleDeg * PI / 180.0).toFloat()
                            val isCardinal = i % 5 == 0
                            val len = if (isCardinal) 8.dp.toPx() else 4.dp.toPx()
                            val r1 = outerRadius
                            val r2 = outerRadius - len
                            val lit = (i.toFloat() / tickCount) <= p
                            val tickColor = when {
                                lit && isCardinal -> Color(0xFF38BDF8)
                                lit -> Color(0xFFEF4444).copy(alpha = 0.85f)
                                else -> Color(0xFF334155).copy(alpha = 0.45f)
                            }
                            drawLine(
                                color = tickColor,
                                start = Offset(center.x + cos(rad) * r2, center.y + sin(rad) * r2),
                                end = Offset(center.x + cos(rad) * r1, center.y + sin(rad) * r1),
                                strokeWidth = if (isCardinal) 2.2.dp.toPx() else 1.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        val ringRadius = outerRadius - 14.dp.toPx()
                        val ringTopLeft = Offset(center.x - ringRadius, center.y - ringRadius)
                        val ringSize = Size(ringRadius * 2f, ringRadius * 2f)

                        drawCircle(
                            color = Color(0xFF1E293B),
                            radius = ringRadius,
                            center = center,
                            style = Stroke(width = 3.dp.toPx())
                        )

                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    Color(0xFFFF3B5C),
                                    Color(0xFF38BDF8),
                                    Color(0xFF818CF8),
                                    Color(0xFFFF3B5C)
                                ),
                                center = center
                            ),
                            startAngle = -90f + (p * 75f),
                            sweepAngle = 360f * p,
                            useCenter = false,
                            topLeft = ringTopLeft,
                            size = ringSize,
                            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                val s = emblemScale.value
                                scaleX = s
                                scaleY = s
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF141B2D), Color(0xFF0A0E19))
                                )
                            )
                            .border(
                                width = 1.2.dp,
                                brush = Brush.linearGradient(
                                    listOf(Color(0xFF38BDF8), Color(0xFFFF3B5C))
                                ),
                                shape = CircleShape
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_nova_icon_fg),
                            contentDescription = stringResource(R.string.cd_nova_logo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(66.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = stringResource(R.string.nova_brand_display),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 4.sp,
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFFF8FAFC), Color(0xFF38BDF8), Color(0xFFFF4D6D))
                        )
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                val lineProgress = dialProgress.value.coerceIn(0.15f, 1f)
                Box(
                    modifier = Modifier
                        .width((124f * lineProgress).dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFFFF3B5C), Color(0xFF38BDF8))
                            )
                        )
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.nova_brand_subtitle),
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.6.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFF94A3B8)
                )
            }
        }
    }
}
