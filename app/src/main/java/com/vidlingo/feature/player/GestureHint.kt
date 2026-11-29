package com.vidlingo.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 手势类型：左半屏亮度 / 右半屏音量。level 为 0..1 的当前档位。 */
data class GestureHint(val brightness: Boolean, val level: Float)

/** 极简中央指示器：一条竖线 + 小图标，松手 1 秒后由调用方移除状态触发淡出。 */
@Composable
fun GestureIndicator(hint: GestureHint?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = hint != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        val hint = hint ?: return@AnimatedVisibility
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Icon(
                imageVector = if (hint.brightness) Icons.Rounded.WbSunny else Icons.Rounded.VolumeUp,
                contentDescription = null,
                tint = Color.White,
            )
            Box(
                Modifier
                    .width(4.dp)
                    .height(96.dp)
                    .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(2.dp)),
            ) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxHeight(hint.level.coerceIn(0f, 1f))
                        .background(Color.White, RoundedCornerShape(2.dp)),
                )
            }
            Text("${(hint.level * 100).toInt()}%", color = Color.White, fontSize = 10.sp)
        }
    }
}
