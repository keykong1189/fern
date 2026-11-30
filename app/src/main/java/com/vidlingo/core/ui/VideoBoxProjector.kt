package com.vidlingo.core.ui

import com.vidlingo.core.model.BboxCodec
import com.vidlingo.core.model.NormalizedBox

data class ProjectedBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/** 把整帧归一化 bbox 映射到显示区域；横竖屏/全屏都用同一口径。
 *  v3.4：Fill=Crop 时用 max 缩放 + 负偏移（画面被裁切），与 PlayerView 的 ZOOM 对齐；
 *  Fill=Fit 保持历史 min 缩放 + 正偏移（含黑边），兼容旧调用。 */
object VideoBoxProjector {
    fun projectBox(
        box: NormalizedBox,
        videoWidth: Int,
        videoHeight: Int,
        containerWidth: Int,
        containerHeight: Int,
        fill: VideoFill = VideoFill.Fit,
    ): ProjectedBox? {
        if (videoWidth <= 0 || videoHeight <= 0 || containerWidth <= 0 || containerHeight <= 0) return null
        val sx = containerWidth.toFloat() / videoWidth.toFloat()
        val sy = containerHeight.toFloat() / videoHeight.toFloat()
        val scale = if (fill == VideoFill.Crop) maxOf(sx, sy) else minOf(sx, sy)
        val renderedWidth = videoWidth * scale
        val renderedHeight = videoHeight * scale
        // Crop：画面溢出容器，offset 为负（裁掉的部分在容器外）；Fit：居中留黑边，offset 非负。
        val offsetX = (containerWidth - renderedWidth) / 2f
        val offsetY = (containerHeight - renderedHeight) / 2f
        val normalized = BboxCodec.clamp(box)
        return ProjectedBox(
            left = offsetX + normalized.x * renderedWidth,
            top = offsetY + normalized.y * renderedHeight,
            right = offsetX + (normalized.x + normalized.w) * renderedWidth,
            bottom = offsetY + (normalized.y + normalized.h) * renderedHeight,
        )
    }

    /** 把显示区域内两个容器像素点反投影为整帧归一化 box；Crop/Fit 共用同一口径。 */
    fun unprojectBox(
        x1: Float, y1: Float, x2: Float, y2: Float,
        videoWidth: Int, videoHeight: Int,
        containerWidth: Int, containerHeight: Int,
        fill: VideoFill = VideoFill.Crop,
    ): NormalizedBox? {
        if (videoWidth <= 0 || videoHeight <= 0 || containerWidth <= 0 || containerHeight <= 0) return null
        val sx = containerWidth.toFloat() / videoWidth.toFloat()
        val sy = containerHeight.toFloat() / videoHeight.toFloat()
        val scale = if (fill == VideoFill.Crop) maxOf(sx, sy) else minOf(sx, sy)
        val renderedWidth = videoWidth * scale
        val renderedHeight = videoHeight * scale
        val offsetX = (containerWidth - renderedWidth) / 2f
        val offsetY = (containerHeight - renderedHeight) / 2f
        val fx1 = ((minOf(x1, x2) - offsetX) / renderedWidth).coerceIn(0f, 1f)
        val fy1 = ((minOf(y1, y2) - offsetY) / renderedHeight).coerceIn(0f, 1f)
        val fx2 = ((maxOf(x1, x2) - offsetX) / renderedWidth).coerceIn(0f, 1f)
        val fy2 = ((maxOf(y1, y2) - offsetY) / renderedHeight).coerceIn(0f, 1f)
        return BboxCodec.clamp(NormalizedBox(fx1, fy1, fx2 - fx1, fy2 - fy1))
    }

    /** 兼容旧调用：Crop 反投影。 */
    fun unprojectBoxForCrop(
        x1: Float, y1: Float, x2: Float, y2: Float,
        videoWidth: Int, videoHeight: Int,
        containerWidth: Int, containerHeight: Int,
    ): NormalizedBox? = unprojectBox(
        x1, y1, x2, y2, videoWidth, videoHeight, containerWidth, containerHeight, VideoFill.Crop,
    )
}
