package com.vidlingo.core.ui

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.vidlingo.core.ui.theme.VidLingoColors

/**
 * 晨雾微光：透明度约 5% 的 radialGradient 光晕，无边界。
 * 浅色 = 暖黄 + 淡橄榄；深色 = 暗焦糖 + 深林绿。仅作背景层，不拦截点击。
 */
@Composable
fun MorningMistBackground(modifier: Modifier = Modifier) {
    val dark = LocalIsDarkTheme.current
    val warmBase = if (dark) VidLingoColors.GlowCaramelDark else VidLingoColors.GlowWarmLight
    val greenBase = if (dark) VidLingoColors.GlowForestDark else VidLingoColors.GlowOliveLight
    val transition = rememberInfiniteTransition(label = "mist_breath")
    val breath by transition.animateFloat(
        initialValue = 0.96f, targetValue = 1.06f,
        animationSpec = infiniteRepeatable<Float>(tween<Float>(7_200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mist_scale",
    )
    val glowLevel by transition.animateFloat(
        initialValue = 0.82f, targetValue = 1f,
        animationSpec = infiniteRepeatable<Float>(tween<Float>(8_400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mist_alpha",
    )
    val warm = warmBase.copy(alpha = warmBase.alpha * glowLevel)
    val green = greenBase.copy(alpha = greenBase.alpha * glowLevel)
    Canvas(modifier) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(warm, Color.Transparent),
                center = Offset(size.width * 0.16f, size.height * 0.02f),
                radius = size.width * 1.05f * breath,
            ),
            center = Offset(size.width * 0.16f, size.height * 0.02f),
            radius = size.width * 1.05f * breath,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(green, Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.14f),
                radius = size.width * 0.92f * breath,
            ),
            center = Offset(size.width * 0.92f, size.height * 0.14f),
            radius = size.width * 0.92f * breath,
        )
    }
}
