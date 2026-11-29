package com.vidlingo.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * v3.5「数据流向」提示：告诉用户刚才的动作流向了哪里。
 * 极简深色胶囊 + 可点击的「去复习 ->」，避免用户觉得播放器功能与生词本/复习脱节。
 */
data class FlowNotice(
    val message: String,
    val actionLabel: String = "去复习 ->",
    val onAction: () -> Unit = {},
)

/** 胶囊底色：与播放器控制区同一套深墨绿，浅/深主题下都可读。 */
private val NoticeSurface = Color(0xF20F1411)
private val NoticeText = Color(0xFFF1F5EE)
private val NoticeAccent = Color(0xFF9FD07B)

@Composable
fun FlowSnackbar(
    notice: FlowNotice?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    autoHideMillis: Long = 4_200,
    /** 听写弹窗等窄容器里铺满可用宽度，避免「去复习 ->」被圆角裁切。 */
    fillWidth: Boolean = false,
) {
    // 自动消失；文案不变时靠 key 区分同一条 notice 的重建。
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(autoHideMillis)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = notice != null,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(180)),
        modifier = modifier,
    ) {
        notice?.let { current ->
            Row(
                (if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                    .clip(RoundedCornerShape(22.dp))
                    .background(NoticeSurface)
                    .clickable { current.onAction() }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    current.message,
                    color = NoticeText,
                    fontSize = 13.sp,
                    maxLines = 2,
                    modifier = if (fillWidth) Modifier.weight(1f) else Modifier,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    current.actionLabel,
                    color = NoticeAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}
