package com.vidlingo.feature.media

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path

/**
 * 打卡日历的「树叶」矢量：打卡一天点亮一片。
 * 未打卡为低透明剪影，打卡按当天序号从浅绿到深绿，避免原先的方格感。
 */
@Composable
fun LeafDay(
    lit: Boolean,
    dayIndex: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val color = if (!lit) Color(0xFF9AA79A).copy(alpha = 0.28f)
        else Color(0xFF6B8E23).copy(alpha = 0.55f + 0.45f * (dayIndex + 1) / 7f)
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.78f)
            quadraticTo(w * 0.10f, h * 0.26f, w * 0.82f, h * 0.14f)
            quadraticTo(w * 0.94f, h * 0.66f, w * 0.18f, h * 0.78f)
            close()
        }
        drawPath(path, color)
        drawLine(
            color = color.copy(alpha = if (lit) 0.5f else 0.25f),
            start = Offset(w * 0.20f, h * 0.77f),
            end = Offset(w * 0.78f, h * 0.20f),
            strokeWidth = w * 0.035f,
        )
    }
}
