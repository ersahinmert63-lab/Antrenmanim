package com.antrenmanim.ui.animation

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.antrenmanim.ui.theme.GymColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class MascotState {
    IDLE,
    WORKING,
    REST_CALM,
    REST_URGENT_10S,
    SET_COMPLETE,
    WORKOUT_COMPLETE
}

/**
 * Rive dosyası üretilemediği için şeffaf biçimde sunulan, state-machine tabanlı
 * etkileşimli Compose Canvas antrenman maskotu (100% deterministik).
 *
 * Durumlar:
 * - REST_CALM: sakin nefes alma ve rahat gözler
 * - REST_URGENT_10S: hızlanan enerji halkası, amber/kırmızı odak vizörü
 * - SET_COMPLETE / WORKOUT_COMPLETE: zıplayan sevinç pozu ve 12 deterministik enerji kıvılcımı
 */
@Composable
fun WorkoutMascotCanvas(
    state: MascotState,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp
) {
    val stateTransition = updateTransition(targetState = state, label = "mascot_state")

    val accentColor by stateTransition.animateColor(
        transitionSpec = { tween(280) },
        label = "mascot_accent"
    ) { target ->
        when (target) {
            MascotState.IDLE -> GymColors.TextSecondary
            MascotState.WORKING -> GymColors.NeonLime
            MascotState.REST_CALM -> GymColors.ElectricCyan
            MascotState.REST_URGENT_10S -> GymColors.NeonRed
            MascotState.SET_COMPLETE -> GymColors.NeonLime
            MascotState.WORKOUT_COMPLETE -> GymColors.AmberWarning
        }
    }

    val jumpOffset by stateTransition.animateFloat(
        transitionSpec = {
            if (reduceMotion) tween(0) else spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        },
        label = "mascot_jump"
    ) { target ->
        when (target) {
            MascotState.SET_COMPLETE, MascotState.WORKOUT_COMPLETE -> -1f
            MascotState.REST_URGENT_10S -> -0.35f
            else -> 0f
        }
    }

    val sparkSpread by stateTransition.animateFloat(
        transitionSpec = { tween(if (reduceMotion) 0 else 420, easing = FastOutSlowInEasing) },
        label = "mascot_sparks"
    ) { target ->
        when (target) {
            MascotState.SET_COMPLETE, MascotState.WORKOUT_COMPLETE -> 1f
            else -> 0f
        }
    }

    val infinite = rememberInfiniteTransition(label = "mascot_loop")
    val breath by infinite.animateFloat(
        initialValue = 0f,
        targetValue = if (reduceMotion) 0f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    MascotState.REST_URGENT_10S -> 420
                    MascotState.WORKING -> 900
                    else -> 1800
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mascot_breath"
    )

    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = if (reduceMotion) 0f else 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    MascotState.REST_URGENT_10S -> 1200
                    MascotState.WORKOUT_COMPLETE -> 2200
                    else -> 4800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "mascot_orbit"
    )

    Spacer(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val baseRadius = this.size.minDimension * 0.34f
                val strokeThin = 2.5.dp.toPx()
                val ringStroke = Stroke(width = strokeThin, cap = StrokeCap.Round)

                onDrawBehind {
                    val cx = this.size.width / 2f
                    val cy = this.size.height / 2f + jumpOffset * 5.dp.toPx() - breath * (
                        if (state == MascotState.REST_URGENT_10S) 3.dp.toPx() else 2.dp.toPx()
                        )
                    val radius = baseRadius * (1f + breath * 0.05f)

                    // Dış dönen enerji yayı
                    drawArc(
                        color = accentColor.copy(alpha = if (state == MascotState.REST_URGENT_10S) 0.85f else 0.45f),
                        startAngle = orbitAngle,
                        sweepAngle = if (state == MascotState.REST_URGENT_10S) 140f else 90f,
                        useCenter = false,
                        topLeft = Offset(cx - radius * 1.32f, cy - radius * 1.32f),
                        size = Size(radius * 2.64f, radius * 2.64f),
                        style = ringStroke
                    )
                    drawArc(
                        color = accentColor.copy(alpha = 0.28f),
                        startAngle = orbitAngle + 180f,
                        sweepAngle = 70f,
                        useCenter = false,
                        topLeft = Offset(cx - radius * 1.32f, cy - radius * 1.32f),
                        size = Size(radius * 2.64f, radius * 2.64f),
                        style = ringStroke
                    )

                    // Gövde (yuvarlatılmış atletik çekirdek)
                    val bodyW = radius * 1.85f
                    val bodyH = radius * 1.55f
                    drawRoundRect(
                        color = GymColors.SurfaceElevated,
                        topLeft = Offset(cx - bodyW / 2f, cy - bodyH / 2f),
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(bodyH * 0.44f, bodyH * 0.44f)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(cx - bodyW / 2f, cy - bodyH / 2f),
                        size = Size(bodyW, bodyH),
                        cornerRadius = CornerRadius(bodyH * 0.44f, bodyH * 0.44f),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // İç vizör ekranı
                    val visorW = bodyW * 0.72f
                    val visorH = bodyH * 0.46f
                    drawRoundRect(
                        color = GymColors.Background,
                        topLeft = Offset(cx - visorW / 2f, cy - visorH / 2f - 1.dp.toPx()),
                        size = Size(visorW, visorH),
                        cornerRadius = CornerRadius(visorH * 0.42f, visorH * 0.42f)
                    )

                    // Gözler — duruma göre ifade değişimi
                    val eyeSpacing = visorW * 0.24f
                    val eyeY = cy - 1.dp.toPx()
                    when (state) {
                        MascotState.SET_COMPLETE, MascotState.WORKOUT_COMPLETE -> {
                            // Mutlu yay gözler (^ ^)
                            drawArc(
                                color = accentColor,
                                startAngle = 190f,
                                sweepAngle = 160f,
                                useCenter = false,
                                topLeft = Offset(cx - eyeSpacing - 6.dp.toPx(), eyeY - 3.dp.toPx()),
                                size = Size(12.dp.toPx(), 10.dp.toPx()),
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = accentColor,
                                startAngle = 190f,
                                sweepAngle = 160f,
                                useCenter = false,
                                topLeft = Offset(cx + eyeSpacing - 6.dp.toPx(), eyeY - 3.dp.toPx()),
                                size = Size(12.dp.toPx(), 10.dp.toPx()),
                                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        MascotState.REST_URGENT_10S -> {
                            // Odaklanmış keskin göz çizgileri (> <)
                            drawLine(
                                color = accentColor,
                                start = Offset(cx - eyeSpacing - 5.dp.toPx(), eyeY - 3.dp.toPx()),
                                end = Offset(cx - eyeSpacing + 4.dp.toPx(), eyeY + 2.dp.toPx()),
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = accentColor,
                                start = Offset(cx + eyeSpacing + 5.dp.toPx(), eyeY - 3.dp.toPx()),
                                end = Offset(cx + eyeSpacing - 4.dp.toPx(), eyeY + 2.dp.toPx()),
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        MascotState.REST_CALM -> {
                            // Sakin yarı kapalı dinlenme gözleri
                            drawLine(
                                color = accentColor,
                                start = Offset(cx - eyeSpacing - 4.dp.toPx(), eyeY),
                                end = Offset(cx - eyeSpacing + 4.dp.toPx(), eyeY),
                                strokeWidth = 2.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = accentColor,
                                start = Offset(cx + eyeSpacing - 4.dp.toPx(), eyeY),
                                end = Offset(cx + eyeSpacing + 4.dp.toPx(), eyeY),
                                strokeWidth = 2.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        else -> {
                            // Enerjik dairesel gözler
                            drawCircle(
                                color = accentColor,
                                radius = 3.8.dp.toPx(),
                                center = Offset(cx - eyeSpacing, eyeY)
                            )
                            drawCircle(
                                color = accentColor,
                                radius = 3.8.dp.toPx(),
                                center = Offset(cx + eyeSpacing, eyeY)
                            )
                        }
                    }

                    // Kutlama durumunda 12 deterministik enerji kıvılcımı
                    if (sparkSpread > 0.02f) {
                        for (i in 0 until 12) {
                            val angle = (i * 30.0) * PI / 180.0
                            val rInner = radius * (1.25f + 0.18f * sparkSpread)
                            val rOuter = radius * (1.42f + 0.30f * sparkSpread)
                            drawLine(
                                color = if (i % 2 == 0) accentColor else Color.White,
                                start = Offset(cx + (rInner * cos(angle)).toFloat(), cy + (rInner * sin(angle)).toFloat()),
                                end = Offset(cx + (rOuter * cos(angle)).toFloat(), cy + (rOuter * sin(angle)).toFloat()),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }
    )
}
