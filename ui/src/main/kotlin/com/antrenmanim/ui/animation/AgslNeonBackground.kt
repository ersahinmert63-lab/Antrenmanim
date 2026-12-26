package com.antrenmanim.ui.animation

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import com.antrenmanim.ui.theme.GymColors

private const val NEON_GRADIENT_AGSL = """
uniform float2 iResolution;
uniform float iTime;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(iResolution, float2(1.0, 1.0));
    float t = iTime * 0.35;

    float2 p1 = float2(0.18 + 0.14 * sin(t * 0.8), 0.16 + 0.10 * cos(t * 0.6));
    float2 p2 = float2(0.84 + 0.12 * cos(t * 0.7), 0.78 + 0.12 * sin(t * 0.5));
    float2 p3 = float2(0.50 + 0.20 * sin(t * 0.4 + 1.4), 0.45 + 0.18 * cos(t * 0.45));

    float d1 = smoothstep(0.68, 0.0, length((uv - p1) * float2(1.0, 1.3)));
    float d2 = smoothstep(0.72, 0.0, length((uv - p2) * float2(1.0, 1.25)));
    float d3 = smoothstep(0.55, 0.0, length(uv - p3));

    half3 base = half3(0.039, 0.051, 0.071);      // #0A0D12 karbon
    half3 lime = half3(0.784, 1.0, 0.0);           // #C8FF00 neon lime
    half3 cyan = half3(0.0, 0.898, 1.0);           // #00E5FF elektrik cyan
    half3 slate = half3(0.085, 0.120, 0.170);

    half3 color = base;
    color += slate * (d3 * 0.55);
    color += lime * (d1 * 0.085);
    color += cyan * (d2 * 0.075);

    return half4(color, 1.0);
}
"""

/**
 * AGSL tabanlı hafif neon ışıma arka planı.
 * API 33+ ve shaderEnabled && !reduceMotion durumunda RuntimeShader kullanır,
 * diğer durumlarda hafif statik radyal degrade ile çizilir.
 */
@Composable
fun AgslNeonBackground(
    shaderEnabled: Boolean,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val useShader = shaderEnabled && !reduceMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    if (useShader) {
        AgslShaderContainer(modifier = modifier, content = content)
    } else {
        StaticNeonBackground(modifier = modifier, content = content)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslShaderContainer(
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shader = remember { RuntimeShader(NEON_GRADIENT_AGSL) }
    val brush = remember(shader) { ShaderBrush(shader) }
    val transition = rememberInfiniteTransition(label = "agsl_bg_time")
    val timeSec by transition.animateFloat(
        initialValue = 0f,
        targetValue = 120f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 120_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "agsl_time_value"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                shader.setFloatUniform("iResolution", size.width, size.height)
                onDrawBehind {
                    shader.setFloatUniform("iTime", timeSec)
                    drawRect(brush = brush)
                }
            },
        content = content
    )
}

@Composable
private fun StaticNeonBackground(
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val base = GymColors.Background
                val limeGlow = Brush.radialGradient(
                    colors = listOf(GymColors.NeonLime.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.12f),
                    radius = size.maxDimension * 0.55f
                )
                val cyanGlow = Brush.radialGradient(
                    colors = listOf(GymColors.ElectricCyan.copy(alpha = 0.07f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.82f),
                    radius = size.maxDimension * 0.55f
                )
                onDrawBehind {
                    drawRect(base)
                    drawRect(limeGlow)
                    drawRect(cyanGlow)
                }
            },
        content = content
    )
}
