package com.vidlingo.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.database.DensityBucket
import com.vidlingo.feature.analysis.VocabularyWorker

/** 难度分 → 绿/黄/红（可 JVM 单测的纯函数）。 */
fun heatmapColor(score: Float): Color = when {
    score >= 0.66f -> Color(0xFFE53935)
    score >= 0.33f -> Color(0xFFFB8C00)
    else -> Color(0xFF43A047)
}

/** 难度热力图：每 30 秒一桶，绿→黄→红；点击跳到该桶起点。 */
@Composable
fun DifficultyHeatmap(
    buckets: List<DensityBucket>,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (buckets.isEmpty()) return
    Row(
        modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("难", fontSize = 9.sp, color = Color.White)
        Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(3.dp))) {
            buckets.forEach { bucket ->
                val color = heatmapColor(bucket.difficultyScore)
                androidx.compose.foundation.layout.Box(
                    Modifier
                        .weight(1f)
                        .height(14.dp)
                        .padding(horizontal = 0.5.dp)
                        .background(color, RoundedCornerShape(2.dp))
                        .clickable { onSeek(bucket.bucketIndex * VocabularyWorker.BUCKET_MS) },
                )
            }
        }
    }
}
