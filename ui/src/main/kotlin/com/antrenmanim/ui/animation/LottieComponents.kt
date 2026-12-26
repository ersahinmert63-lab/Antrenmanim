package com.antrenmanim.ui.animation

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.antrenmanim.ui.R

@Composable
fun LottieCelebrationOverlay(
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp
) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_celebration))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        isPlaying = !reduceMotion,
        iterations = if (reduceMotion) 1 else LottieConstants.IterateForever,
        speed = 1.0f
    )

    LottieAnimation(
        composition = composition,
        progress = { if (reduceMotion) 0.45f else progress },
        modifier = modifier.size(size)
    )
}

@Composable
fun LottieEmptyStateAnimation(
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 160.dp
) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.lottie_empty_state))
    val progress by animateLottieCompositionAsState(
        composition = composition,
        isPlaying = !reduceMotion,
        iterations = if (reduceMotion) 1 else LottieConstants.IterateForever,
        speed = 0.85f
    )

    LottieAnimation(
        composition = composition,
        progress = { if (reduceMotion) 0.35f else progress },
        modifier = modifier.size(size)
    )
}
