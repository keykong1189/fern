package com.vidlingo.core.ui.soft

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * v3.9：音频文件没有视频帧，Media3 的 SurfaceView 只会显示黑底。
 * 这里用 Soft Tactile 色板绘制音波舞台，明确说明「音频，无画面」，避免误以为播放失败。
 */
@Composable
fun SoftAudioStage(
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSoftPalette.current
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.coverStart, palette.coverEnd),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        ) {
            Canvas(Modifier.size(120.dp, 64.dp)) {
                val color = palette.growth
                val bars = 19
                val step = size.width / (bars + 1)
                for (i in 0 until bars) {
                    val t = (i + 1).toFloat() / (bars + 1).toFloat()
                    val amp = (kotlin.math.sin(t * kotlin.math.PI).toFloat() * 0.85f + 0.15f) * size.height * 0.42f
                    drawLine(
                        color = color,
                        start = Offset(step * (i + 1), size.center.y - amp),
                        end = Offset(step * (i + 1), size.center.y + amp),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            Text(
                label,
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                "音频文件 · 无视频画面",
                color = palette.textSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "字幕与跟读仍可正常使用",
                color = palette.growth,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
