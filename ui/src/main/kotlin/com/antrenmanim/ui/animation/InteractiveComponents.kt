package com.antrenmanim.ui.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.antrenmanim.ui.theme.GymColors
import com.antrenmanim.ui.theme.GymRadii
import kotlinx.coroutines.delay

/**
 * Basma ölçek animasyonlu ana buton (phase deferral ile graphicsLayer üzerinde çalışır).
 */
@Composable
fun PressScaleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    reduceMotion: Boolean = false,
    shape: Shape = RoundedCornerShape(GymRadii.Button),
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = GymColors.NeonLime,
        contentColor = GymColors.OnNeon,
        disabledContainerColor = GymColors.SurfaceHighlight,
        disabledContentColor = GymColors.TextTertiary
    ),
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 15.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) 0.94f else 1f,
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "btn_press_scale"
    )

    Button(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        shape = shape,
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun PressScaleOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    reduceMotion: Boolean = false,
    shape: Shape = RoundedCornerShape(GymRadii.Button),
    borderColor: Color = GymColors.Outline,
    contentColor: Color = GymColors.TextPrimary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !reduceMotion) 0.94f else 1f,
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = 0.55f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "outlined_btn_press_scale"
    )

    OutlinedButton(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        shape = shape,
        border = BorderStroke(1.2.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = contentColor,
            containerColor = GymColors.Surface.copy(alpha = 0.78f)
        ),
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

@Composable
fun PressScaleCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
    containerColor: Color = GymColors.Surface,
    border: BorderStroke? = BorderStroke(1.dp, GymColors.Outline),
    shape: Shape = RoundedCornerShape(GymRadii.Card),
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.97f else 1f,
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "card_press_scale"
    )

    Surface(
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = shape,
        color = containerColor,
        border = border,
        interactionSource = interactionSource,
        content = content
    )
}

/**
 * Kart açılışlarında deterministik stagger animasyonu (graphicsLayer üzerinde -> recomposition yok).
 */
@Composable
fun StaggeredReveal(
    index: Int,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }

    LaunchedEffect(index, reduceMotion) {
        if (reduceMotion) {
            progress.snapTo(1f)
        } else {
            val delayMs = (index.coerceAtMost(8) * 55L)
            delay(delayMs)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 28f
            val s = 0.96f + 0.04f * p
            scaleX = s
            scaleY = s
        }
    ) {
        content()
    }
}
