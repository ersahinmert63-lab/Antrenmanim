package com.antrenmanim.ui.animation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.antrenmanim.ui.theme.GymColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Özel çizim Canvas dinlenme / tutuş halkası.
 * - Son 10 saniyede renk neon lime -> amber -> neon kırmızıya geçer.
 * - Nabız (pulse) efekti ve set tamamlama dalga patlaması içerir.
 * - Her saniye değişiminde isteğe bağlı hafif haptic titreşim verir.
 */
@Composable
fun RestRingCanvas(
    progress: Float,
    remainingSeconds: Int,
    isUrgentLast10: Boolean,
    isHoldMode: Boolean,
    isPaused: Boolean,
    reduceMotion: Boolean,
    enableSecondHaptic: Boolean,
    celebrationPulseKey: Int,
    modifier: Modifier = Modifier,
    size: Dp = 248.dp,
    centerContent: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    // Son 10 saniyede her tam saniye değişiminde haptic
    LaunchedEffect(remainingSeconds, isUrgentLast10, isPaused, enableSecondHaptic) {
        if (enableSecondHaptic && isUrgentLast10 && !isPaused && remainingSeconds in 1..10) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ring_progress"
    )

    val targetColor = when {
        isUrgentLast10 && remainingSeconds <= 5 -> GymColors.NeonRed
        isUrgentLast10 -> GymColors.AmberWarning
        isHoldMode -> GymColors.ElectricCyan
        else -> GymColors.NeonLime
    }

    val ringColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 280),
        label = "ring_color"
    )

    val pulseTransition = rememberInfiniteTransition(label = "ring_pulse")
    val pulseFraction by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (!reduceMotion && isUrgentLast10 && !isPaused) 1f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (remainingSeconds <= 5) 450 else 720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ring_pulse_val"
    )

    val burst = remember { Animatable(0f) }
    LaunchedEffect(celebrationPulseKey) {
        if (celebrationPulseKey > 0 && !reduceMotion) {
            burst.snapTo(0f)
            burst.animateTo(1f, animationSpec = tween(620, easing = FastOutSlowInEasing))
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val strokeWidth = 14.dp.toPx()
                val glowWidth = 26.dp.toPx()
                val inset = strokeWidth * 1.4f
                val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                val arcTopLeft = Offset(inset, inset)
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val baseRadius = arcSize.width / 2f
                val trackStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                val activeStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                val glowStroke = Stroke(width = glowWidth, cap = StrokeCap.Round)

                onDrawBehind {
                    // Arka plan nabız halkası (son 10 sn)
                    if (isUrgentLast10 && !isPaused && !reduceMotion) {
                        val pulseRadius = baseRadius + 10.dp.toPx() * pulseFraction
                        drawCircle(
                            color = ringColor.copy(alpha = 0.22f * (1f - pulseFraction * 0.6f)),
                            radius = pulseRadius,
                            center = center,
                            style = Stroke(width = 4.dp.toPx())
                        )
                    }

                    // Set tamamlama dalga patlaması
                    val b = burst.value
                    if (b > 0f && b < 1f) {
                        drawCircle(
                            color = GymColors.NeonLime.copy(alpha = 0.55f * (1f - b)),
                            radius = baseRadius * (0.95f + 0.28f * b),
                            center = center,
                            style = Stroke(width = (8.dp.toPx() * (1f - b)).coerceAtLeast(1f))
                        )
                    }

                    // Track (zemin halka)
                    drawArc(
                        color = GymColors.SurfaceHighlight.copy(alpha = 0.72f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = trackStroke
                    )

                    // Yumuşak neon ışıma
                    val sweep = (animatedProgress * 360f).coerceAtLeast(if (animatedProgress > 0f) 2f else 0f)
                    if (sweep > 0f) {
                        drawArc(
                            color = ringColor.copy(alpha = if (isUrgentLast10) 0.26f + 0.14f * pulseFraction else 0.18f),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = glowStroke
                        )

                        // Ana ilerleme yayı (3 saat yönünde dikiş/seam olmaması için düz ringColor)
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = arcTopLeft,
                            size = arcSize,
                            style = activeStroke
                        )

                        // Uçtaki parlak gösterge noktası
                        val angleRad = ((-90f + sweep) * PI / 180.0)
                        val dotX = center.x + (baseRadius * cos(angleRad)).toFloat()
                        val dotY = center.y + (baseRadius * sin(angleRad)).toFloat()
                        drawCircle(
                            color = Color.White,
                            radius = 4.dp.toPx(),
                            center = Offset(dotX, dotY)
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        centerContent()
    }
}
