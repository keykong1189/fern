package com.vidlingo.feature.hardsubtitle

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vidlingo.core.database.HardCue
import com.vidlingo.core.model.NormalizedBox
import com.vidlingo.core.ui.VidLingoTheme
import com.vidlingo.core.ui.VideoBoxProjector
import com.vidlingo.core.ui.theme.VidLingoColors

/** 硬字幕遮挡层：坐标经 projectBox 处理黑边与缩放，全屏时随容器尺寸重算。 */
@Composable
fun HardSubtitleOverlay(
    activeCue: HardCue?,
    selectionBox: NormalizedBox?,
    videoSize: Pair<Int, Int>,
    containerSize: IntSize,
    /**
     * v3.5.6：拖拽中的实时框，单位是容器像素，直接来自 pointerInput 的 dragStart/dragEnd。
     * 这里刻意不再经过归一化/反投影，保证视觉边界与手指严格重合；松手时才反投影入库。
     */
    liveRect: Rect? = null,
    /** v3.4：画面填充模式，须与 AdaptiveVideoContainer/PlayerView 保持一致，否则框选错位。 */
    fill: com.vidlingo.core.ui.VideoFill = com.vidlingo.core.ui.VideoFill.Fit,
    modifier: Modifier = Modifier,
) {
    if (activeCue == null && selectionBox == null && liveRect == null) return
    Canvas(modifier.fillMaxSize()) {
        val mask = activeCue?.let {
            VideoBoxProjector.projectBox(
                box = NormalizedBox(it.bboxX, it.bboxY, it.bboxW, it.bboxH),
                videoWidth = videoSize.first,
                videoHeight = videoSize.second,
                containerWidth = containerSize.width,
                containerHeight = containerSize.height,
                fill = fill,
            )
        }
        if (mask != null) {
            val maskTopLeft = Offset(mask.left, mask.top)
            val maskSize = Size(mask.right - mask.left, mask.bottom - mask.top)
            drawRoundRect(
                color = VidLingoColors.SubtitleMask.copy(alpha = 0.78f),
                topLeft = maskTopLeft,
                size = maskSize,
                cornerRadius = CornerRadius(8.dp.toPx()),
            )
            drawRoundRect(
                color = VidLingoColors.IndigoBright.copy(alpha = 0.7f),
                topLeft = maskTopLeft,
                size = maskSize,
                cornerRadius = CornerRadius(8.dp.toPx()),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
        val selection = selectionBox?.let {
            VideoBoxProjector.projectBox(
                box = it,
                videoWidth = videoSize.first,
                videoHeight = videoSize.second,
                containerWidth = containerSize.width,
                containerHeight = containerSize.height,
                fill = fill,
            )
        }
        if (selection != null) {
            val topLeft = Offset(selection.left, selection.top)
            val size = Size(selection.right - selection.left, selection.bottom - selection.top)
            drawRect(color = Color.Red.copy(alpha = 0.12f), topLeft = topLeft, size = size)
            drawRect(
                color = Color.Red,
                topLeft = topLeft,
                size = size,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        // v3.5.6：实时反馈。抽屉式跟随，红底半透明 + 虚线边界，松手前一直可见。
        if (liveRect != null && !liveRect.isEmpty) {
            val topLeft = Offset(liveRect.left, liveRect.top)
            val size = Size(liveRect.width, liveRect.height)
            drawRect(color = Color(0x55E53935), topLeft = topLeft, size = size)
            drawRect(
                color = Color(0xFFFF6B60),
                topLeft = topLeft,
                size = size,
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(8.dp.toPx(), 5.dp.toPx()),
                    ),
                ),
            )
        }
    }
}

@Preview(widthDp = 360, heightDp = 200, showBackground = true)
@Composable
private fun HardSubtitleOverlayPreview() = VidLingoTheme {
    HardSubtitleOverlay(
        activeCue = HardCue(
            id = "hard:m1:0:1000", mediaItemId = "m1", startMs = 0, endMs = 1_000,
            text = "I think so.", bboxX = 0.1f, bboxY = 0.75f, bboxW = 0.8f, bboxH = 0.15f,
        ),
        selectionBox = null,
        videoSize = 1600 to 900,
        containerSize = IntSize(360, 203),
    )
}
