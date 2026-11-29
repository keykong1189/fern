package com.vidlingo.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vidlingo.core.ui.theme.VidLingoColors

/** v3.3：视频舞台留白填充方式。 */
enum class BackdropStyle { WarmGlow, PlainBlack }

/**
 * v3.4 画面适配策略：
 * - [VideoFill.Crop]：画面填满舞台、按比例裁掉溢出部分（横屏视频竖屏看裁左右，竖屏视频横屏看裁上下），
 *   彻底消除大面积暗色留白。真正的裁切由调用方同步设置 PlayerView 的 resizeMode=CROP 完成。
 * - [VideoFill.Fit]：按视频真实比例等比缩放、不裁切，保留黑边给学习面板（历史兼容，默认不再使用）。
 */
enum class VideoFill { Crop, Fit }

/**
 * 按 [fill] 决定画面如何铺进舞台。
 * 字幕叠加层必须作为 overlayContent 传入，才会贴在视频画面底部而非屏幕底部。
 */
@Composable
fun AdaptiveVideoContainer(
    videoWidth: Int,
    videoHeight: Int,
    modifier: Modifier = Modifier,
    /** v3.1.1：非沉浸全屏时给画面本身一个大圆角，与深色舞台融合。 */
    cornerRadius: Dp = 0.dp,
    /**
     * v3.3 P0：画面在舞台内的对齐方式（仅 Fit 模式生效；Crop 模式画面铺满，对齐无意义）。
     */
    alignment: Alignment = Alignment.Center,
    /** v3.3 P0：舞台留白底色，默认暖深色微光而非纯黑（仅 Fit 模式可能露出）。 */
    backdrop: BackdropStyle = BackdropStyle.WarmGlow,
    /** v3.4：默认 Crop 填满，杜绝大面积无效暗色留白。 */
    fill: VideoFill = VideoFill.Crop,
    onContainerSizeChanged: (IntSize) -> Unit = {},
    playerContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit = {},
) {
    val backdropBrush = when (backdrop) {
        BackdropStyle.WarmGlow -> Brush.verticalGradient(
            listOf(VidLingoColors.VideoBackdrop, Color(0xFF161C15)),
        )
        BackdropStyle.PlainBlack -> null
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(if (backdropBrush != null) Modifier.background(backdropBrush) else Modifier.background(Color.Black)),
        contentAlignment = alignment,
    ) {
        val w = videoWidth.coerceAtLeast(1)
        val h = videoHeight.coerceAtLeast(1)
        val videoRatio = w.toFloat() / h.toFloat()
        val containerRatio = maxWidth.value / maxHeight.value.coerceAtLeast(1f)
        val (videoW, videoH) = if (fill == VideoFill.Crop) {
            // v3.4：画面铺满舞台，溢出交给 PlayerView 的 resizeMode=CROP 裁切。
            maxWidth to maxHeight
        } else if (videoRatio > containerRatio) {
            maxWidth to (maxWidth / videoRatio)
        } else {
            (maxHeight * videoRatio) to maxHeight
        }

        Box(
            modifier = Modifier
                .size(videoW, videoH)
                .then(if (cornerRadius > 0.dp) Modifier.clip(RoundedCornerShape(cornerRadius)) else Modifier)
                .onSizeChanged(onContainerSizeChanged),
            contentAlignment = Alignment.Center,
        ) {
            playerContent()
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                overlayContent()
            }
        }
    }
}
