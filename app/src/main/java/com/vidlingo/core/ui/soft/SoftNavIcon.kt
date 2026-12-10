package com.vidlingo.core.ui.soft

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.vidlingo.core.ui.BottomNavDestination

/** v3.9 自绘导航图标：统一 24 网格、2dp 圆头线稿，不使用 emoji 或 Unicode 图形。 */
@Composable
fun SoftNavIcon(
    destination: BottomNavDestination,
    selected: Boolean,
    modifier: Modifier = Modifier,
    selectedColor: Color = Color.Unspecified,
    normalColor: Color = Color.Unspecified,
) {
    val palette = LocalSoftPalette.current
    val color = if (selected) {
        if (selectedColor == Color.Unspecified) palette.growth else selectedColor
    } else {
        if (normalColor == Color.Unspecified) palette.textSecondary else normalColor
    }
    Canvas(modifier) {
        val s = size.minDimension / 24f
        val stroke = Stroke(width = 2f * s, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        val line: (Float, Float, Float, Float) -> Unit = { x1, y1, x2, y2 ->
            drawLine(color, Offset(x1 * s, y1 * s), Offset(x2 * s, y2 * s), stroke.width, stroke.cap)
        }
        when (destination) {
            BottomNavDestination.MEDIA -> {
                line(12f, 21f, 12f, 6f)
                Path().apply {
                    moveTo(12f * s, 14f * s)
                    quadraticTo(8f * s, 14f * s, 6f * s, 8f * s)
                    quadraticTo(10f * s, 8f * s, 12f * s, 14f * s)
                    drawPath(this, color, style = stroke)
                }
                Path().apply {
                    moveTo(12f * s, 11f * s)
                    quadraticTo(16f * s, 11f * s, 18f * s, 5f * s)
                    quadraticTo(14f * s, 5f * s, 12f * s, 11f * s)
                    drawPath(this, color, style = stroke)
                }
            }
            BottomNavDestination.REVIEW -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(5f * s, 3f * s),
                    size = androidx.compose.ui.geometry.Size(12f * s, 16f * s),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * s),
                    style = stroke,
                )
                line(8f, 8f, 14f, 8f)
                line(8f, 12f, 14f, 12f)
                line(8f, 16f, 11f, 16f)
                line(17f, 7f, 19f, 7f)
                line(19f, 7f, 19f, 21f)
                line(9f, 21f, 19f, 21f)
            }
            BottomNavDestination.VOCABULARY -> {
                Path().apply {
                    moveTo(12f * s, 6f * s)
                    cubicTo(9.8f * s, 4.4f * s, 7.2f * s, 4f * s, 5f * s, 4.5f * s)
                    lineTo(5f * s, 17.5f * s)
                    cubicTo(7.2f * s, 17f * s, 9.8f * s, 17.4f * s, 12f * s, 19f * s)
                    cubicTo(14.2f * s, 17.4f * s, 16.8f * s, 17f * s, 19f * s, 17.5f * s)
                    lineTo(19f * s, 4.5f * s)
                    cubicTo(16.8f * s, 4f * s, 14.2f * s, 4.4f * s, 12f * s, 6f * s)
                    close()
                    drawPath(this, color, style = stroke)
                }
                line(12f, 6f, 12f, 19f)
            }
            BottomNavDestination.SETTINGS -> {
                line(4f, 7f, 20f, 7f)
                line(4f, 12f, 20f, 12f)
                line(4f, 17f, 20f, 17f)
                drawCircle(color, 2f * s, Offset(9f * s, 7f * s), style = stroke)
                drawCircle(color, 2f * s, Offset(15f * s, 12f * s), style = stroke)
                drawCircle(color, 2f * s, Offset(8f * s, 17f * s), style = stroke)
            }
        }
    }
}
