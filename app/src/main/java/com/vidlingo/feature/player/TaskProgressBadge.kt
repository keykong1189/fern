package com.vidlingo.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidlingo.core.task.TaskPhase
import com.vidlingo.core.task.TaskProgress
import com.vidlingo.core.ui.VidLingoTheme

/**
 * v3.1 P0：硬字幕识别进度的局部浮层组件。
 * 只受当前 VideoPlayerScreen 局部状态驱动；仅在 [TaskProgress.isVisible] 为真时渲染，
 * 且提供取消入口。绝不挂在 Activity 根节点，离开页面即被移除。
 */
@Composable
fun TaskProgressBadge(
    progress: TaskProgress?,
    label: String,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (progress == null || !progress.isVisible) return
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xE60A0E10))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$label ${progress.percent}%",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "取消识别", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        LinearProgressIndicator(
            progress = { (progress.percent.coerceIn(0, 100) / 100f) },
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF63C79A),
        )
        if (progress.label.isNotBlank()) {
            Text(progress.label, color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
        }
    }
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun TaskProgressBadgePreview() = VidLingoTheme {
    Box(Modifier.background(Color.Black)) {
        TaskProgressBadge(
            progress = TaskProgress(TaskPhase.RUNNING, 45, "第 3/8 段"),
            label = "硬字幕识别",
            onCancel = {},
        )
    }
}

@Preview(widthDp = 360, showBackground = true)
@Composable
private fun TaskProgressBadgeHiddenPreview() = VidLingoTheme {
    Box(Modifier.background(Color.Black)) {
        TaskProgressBadge(
            progress = TaskProgress(TaskPhase.TIMED_OUT, 45, "超时"),
            label = "硬字幕识别",
            onCancel = {},
        )
    }
}
