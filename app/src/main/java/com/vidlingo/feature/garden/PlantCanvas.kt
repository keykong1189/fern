package com.vidlingo.feature.garden

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Terracotta = Color(0xFFC86A50)
private val TerracottaDark = Color(0xFFA5523C)
private val LeafGreen = Color(0xFF6B8E23)
private val LeafLight = Color(0xFF8FBC8F)
private val LeafDeep = Color(0xFF557025)
private val Olive = Color(0xFF7C8B3E)
private val BudPink = Color(0xFFD98C7D)
private val BloomPale = Color(0xFFF2E3D5)
private val Dew = Color(0xFFDCEAE6)
private val Withered = Color(0xFFB9A66A)

private data class Palette(
    val stem: Color,
    val leaf: Color,
    val deep: Color,
    val bloom: Color,
    val dew: Color,
)

private fun paletteOf(withered: Boolean): Palette = if (withered) {
    Palette(
        stem = Withered,
        leaf = Withered.copy(alpha = 0.82f),
        deep = Withered.copy(alpha = 0.9f),
        bloom = Withered.copy(alpha = 0.75f),
        dew = Withered.copy(alpha = 0.5f),
    )
} else {
    Palette(
        stem = LeafGreen,
        leaf = LeafLight,
        deep = LeafDeep,
        bloom = BudPink,
        dew = Dew,
    )
}

/**
 * v1.8.3 温室图鉴视觉：Canvas 极简剪影，按植物名字分派独立绘制函数。
 * 1 破土 / 2 长叶 / 3 结苞 / 4 微绽 / 5 盛开；8 个品种各有独立形态。
 */
@Composable
fun PlantCanvas(
    level: Int,
    withered: Boolean,
    modifier: Modifier = Modifier,
    variety: String = "蕨芽",
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val potTop = h * 0.68f
        val growth = level.coerceIn(1, 5) / 5f
        val p = paletteOf(withered)

        drawPot(w, h, potTop, withered)
        drawVariety(variety, w, h, potTop, growth, p)
    }
}

/** 唯一分派入口：图鉴条目名 → 对应绘制函数，未知名回退到蕨芽。 */
private fun DrawScope.drawVariety(
    variety: String,
    w: Float,
    h: Float,
    potTop: Float,
    growth: Float,
    p: Palette,
) {
    when (variety) {
        "晨露苔" -> drawMoss(w, h, potTop, growth, p)
        "橄榄枝" -> drawOlive(w, h, potTop, growth, p)
        "夜来香" -> drawNightBloom(w, h, potTop, growth, p)
        "仙人掌" -> drawCactus(w, h, potTop, growth, p)
        "铃兰" -> drawLilyOfValley(w, h, potTop, growth, p)
        "燕麦草" -> drawOat(w, h, potTop, growth, p)
        "苔玫瑰" -> drawMossRose(w, h, potTop, growth, p)
        else -> drawFern(w, h, potTop, growth, p)
    }
}

private fun DrawScope.drawPot(w: Float, h: Float, potTop: Float, withered: Boolean) {
    val potBottom = h * 0.94f
    drawPath(
        Path().apply {
            moveTo(w * 0.26f, potTop)
            lineTo(w * 0.74f, potTop)
            lineTo(w * 0.67f, potBottom)
            quadraticTo(w * 0.5f, potBottom + h * 0.03f, w * 0.33f, potBottom)
            close()
        },
        if (withered) TerracottaDark.copy(alpha = 0.75f) else Terracotta,
    )
    drawLine(
        TerracottaDark.copy(alpha = 0.7f),
        Offset(w * 0.24f, potTop),
        Offset(w * 0.76f, potTop),
        strokeWidth = h * 0.022f,
    )
}

/** 蕨芽（默认）：主干 + 羽状细叶 + 顶端卷芽。 */
private fun DrawScope.drawFern(w: Float, h: Float, potTop: Float, growth: Float, p: Palette) {
    val top = potTop - h * (0.10f + 0.40f * growth)
    val stemPath = Path().apply {
        moveTo(w * 0.5f, potTop)
        quadraticTo(w * 0.42f, (potTop + top) / 2f, w * 0.52f, top)
    }
    drawPath(stemPath, p.stem, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.026f))
    val pairs = 1 + (3 * growth).toInt()
    for (i in 0 until pairs) {
        val t = (i + 1f) / (pairs + 1f)
        val y = potTop - (potTop - top) * t
        val x = w * (0.5f - 0.05f * t + 0.02f * t * t)
        val len = w * (0.09f + 0.05f * (1f - t))
        ellipseLeaf(Offset(x - len * 0.32f, y), len, w * 0.035f, -38f, p.leaf)
        ellipseLeaf(Offset(x + len * 0.32f, y - h * 0.01f), len, w * 0.035f, 38f, p.deep)
    }
    if (growth >= 0.8f) {
        drawCircle(p.deep, w * 0.03f, Offset(w * 0.52f, top))
    }
}

/** 晨露苔：贴着盆沿的圆润叶片 + 露珠。 */
private fun DrawScope.drawMoss(w: Float, h: Float, potTop: Float, growth: Float, p: Palette) {
    val count = 3 + (3 * growth).toInt()
    for (i in 0 until count) {
        val t = if (count == 1) 0.5f else i / (count - 1f)
        val x = w * (0.30f + 0.40f * t)
        val y = potTop - h * (0.005f + 0.02f * (i % 2))
        drawCircle(if (i % 2 == 0) p.leaf else p.deep, w * 0.075f, Offset(x, y))
    }
    if (growth >= 0.4f) {
        val dewCount = 1 + (2 * growth).toInt()
        for (i in 0 until dewCount) {
            val x = w * (0.38f + 0.12f * i)
            drawCircle(p.dew, w * 0.022f, Offset(x, potTop - h * 0.035f))
        }
    }
}

/** 橄榄枝：弯曲细枝 + 两侧柳叶 + 顶端小果实。 */
private fun DrawScope.drawOlive(w: Float, h: Float, potTop: Float, growth: Float, p: Palette) {
    val top = potTop - h * (0.14f + 0.44f * growth)
    val branch = Path().apply {
        moveTo(w * 0.5f, potTop)
        cubicTo(w * 0.36f, potTop - h * 0.16f, w * 0.72f, (potTop + top) / 2f, w * 0.63f, top)
    }
    drawPath(branch, p.stem, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.017f))
    val leaves = 1 + (3 * growth).toInt()
    for (i in 0 until leaves) {
        val t = (i + 1f) / (leaves + 1f)
        val y = potTop - (potTop - top) * t
        val x = w * (0.5f + 0.11f * t * t)
        val len = w * (0.10f + 0.04f * (1f - t))
        val side = if (i % 2 == 0) -1f else 1f
        ellipseLeaf(Offset(x + side * len * 0.34f, y), len, w * 0.028f, side * 42f, p.leaf)
    }
    if (growth >= 0.6f) {
        drawCircle(Olive, w * 0.032f, Offset(w * 0.63f, top - h * 0.005f))
        drawCircle(Olive.copy(alpha = 0.8f), w * 0.026f, Offset(w * 0.57f, top + h * 0.03f))
    }
}

/** 夜来香：高茎 + 阔叶 + 顶端五角淡色花冠。 */
private fun DrawScope.drawNightBloom(w: Float, h: Float, potTop: Float, growth: Float, p: Palette) {
    val top = potTop - h * (0.16f + 0.48f * growth)
    drawLine(p.stem, Offset(w * 0.5f, potTop), Offset(w * 0.5f, top + h * 0.02f), strokeWidth = w * 0.024f)
    ellipseLeaf(Offset(w * 0.41f, potTop - h * 0.08f), w * 0.14f, w * 0.045f, -24f, p.leaf)
    ellipseLeaf(Offset(w * 0.59f, potTop - h * 0.15f), w * 0.14f, w * 0.045f, 24f, p.deep)
    if (growth < 0.45f) {
        drawCircle(p.bloom, w * 0.05f * growth, Offset(w * 0.5f, top))
    } else {
        val outer = w * (0.05f + 0.055f * growth)
        star(Offset(w * 0.5f, top), outer, outer * 0.46f, 5, BloomPale)
        drawCircle(p.bloom, outer * 0.28f, Offset(w * 0.5f, top))
    }
}

/** 仙人掌：直立柱状 + 侧臂 + 短刺。 */
private fun DrawScope.drawCactus(w: Float, h: Float, potTop: Float, growth: Float, p: Palette) {
    val bodyH = h * (0.12f + 0.42f * growth)
    val bodyW = w * 0.20f
    val top = potTop - bodyH
    val cx = w * 0.5f
    drawRoundRect(
        p.deep,
        topLeft = Offset(cx - bodyW / 2f, top),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(bodyW / 2f),
    )
    if (growth >= 0.5f) {
        val armY = potTop - bodyH * 0.55f
        val armW = w * 0.085f
        drawRoundRect(
            p.deep,
            topLeft = Offset(cx + bodyW * 0.28f, armY),
            size = Size(w * 0.10f, armW),
            cornerRadius = CornerRadius(armW / 2f),
        )
        drawRoundRect(
            p.deep,
            topLeft = Offset(cx + bodyW * 0.28f + w * 0.10f - armW, armY - bodyH * 0.22f),
            size = Size(armW, bodyH * 0.30f),
            cornerRadius = CornerRadius(armW / 2f),
        )
    }
    val spineCount = 2 + (3 * growth).toInt()
    for (i in 0 until spineCount) {
        val y = top + bodyH * (i + 1f) / (spineCount + 1f)
        drawLine(p.leaf, Offset(cx - bodyW * 0.5f, y), Offset(cx - bodyW * 0.5f - w * 0.035f, y - h * 0.01f), w * 0.008f)
        drawLine(p.leaf, Offset(cx + bodyW * 0.5f, y), Offset(cx + bodyW * 0.5f + w * 0.035f, y - h * 0.01f), w * 0.008f)
    }
    if (growth >= 0.8f) {
        drawCircle(p.bloom, w * 0.045f, Offset(cx, top + h * 0.01f))
    }
}

/** 铃兰：弯枝下垂 + 若干小圆钟。 */
private fun DrawScope.drawLilyOfValley(w: Float, h: Float, potTop: Float, growth: Float, p: Palette) {
    val top = potTop - h * (0.18f + 0.44f * growth)
    val arch = Path().apply {
        moveTo(w * 0.5f, potTop)
        quadraticTo(w * 0.16f, top, w * 0.76f, top + h * 0.02f)
    }
    drawPath(arch, p.stem, style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.016f))
    ellipseLeaf(Offset(w * 0.40f, potTop - h * 0.045f), w * 0.13f, w * 0.04f, -20f, p.leaf)
    ellipseLeaf(Offset(w * 0.60f, potTop - h * 0.075f), w * 0.13f, w * 0.04f, 20f, p.deep)
    val bells = 1 + (3 * growth).toInt()
    for (i in 0 until bells) {
        val t = 0.42f + 0.5f * i / 3f
        val pos = quadPoint(Offset(w * 0.5f, potTop), Offset(w * 0.16f, top), Offset(w * 0.76f, top + h * 0.02f), t)
        val r = w * 0.038f
        drawLine(p.stem, pos, Offset(pos.x, pos.y + r * 1.3f), strokeWidth = w * 0.010f)
        drawCircle(BloomPale, r, Offset(pos.x, pos.y + r * 1.7f))
        drawCircle(p.bloom.copy(alpha = 0.5f), r * 0.35f, Offset(pos.x, pos.y + r * 2.4f))
    }
}

/** 燕麦草：细长草叶 + 顶端麦穗。 */
private fun DrawScope.drawOat(w: Float, h: Float, potTop: Float, growth: Float, p: Palette) {
    val blades = 2 + (2 * growth).toInt()
    for (i in 0 until blades) {
        val lean = (i - (blades - 1) / 2f) * 0.16f
        val top = potTop - h * (0.12f + 0.42f * growth) * (0.85f + 0.1f * i)
        val xTop = w * (0.5f + lean)
        drawLine(p.stem, Offset(w * 0.5f, potTop), Offset(xTop, top), strokeWidth = w * 0.015f)
        if (growth >= 0.4f) {
            for (g in 0..2) {
                val gy = top + h * 0.018f * g
                ellipseLeaf(Offset(xTop - w * 0.025f, gy), w * 0.05f, w * 0.018f, -55f, p.leaf)
                ellipseLeaf(Offset(xTop + w * 0.025f, gy), w * 0.05f, w * 0.018f, 55f, p.deep)
            }
        }
    }
}

/** 苔玫瑰：贴盆的层叠花瓣 + 中心小花。 */
private fun DrawScope.drawMossRose(w: Float, h: Float, potTop: Float, growth: Float, p: Palette) {
    val cy = potTop - h * (0.03f + 0.10f * growth)
    val ringR = w * (0.06f + 0.05f * growth)
    for (ring in 0..1) {
        val petals = if (ring == 0) 5 else 4
        val r = ringR * (if (ring == 0) 1f else 0.55f)
        for (i in 0 until petals) {
            val a = (i * 360f / petals + ring * 36f) * PI.toFloat() / 180f
            drawCircle(
                if ((i + ring) % 2 == 0) p.leaf else p.deep,
                w * (0.065f - ring * 0.012f),
                Offset(w * 0.5f + cos(a) * r, cy + sin(a) * r * 0.7f),
            )
        }
    }
    if (growth >= 0.6f) {
        drawCircle(p.bloom, w * 0.05f, Offset(w * 0.5f, cy))
        drawCircle(BloomPale, w * 0.022f, Offset(w * 0.5f, cy))
    }
}

private fun DrawScope.ellipseLeaf(
    center: Offset,
    length: Float,
    width: Float,
    angleDeg: Float,
    color: Color,
) {
    rotate(angleDeg, pivot = center) {
        drawOval(
            color,
            topLeft = Offset(center.x - length / 2f, center.y - width / 2f),
            size = Size(length, width),
        )
    }
}

private fun DrawScope.star(center: Offset, outer: Float, inner: Float, points: Int, color: Color) {
    val path = Path()
    for (i in 0 until points * 2) {
        val angle = (i * 180f / points - 90f) * PI.toFloat() / 180f
        val r = if (i % 2 == 0) outer else inner
        val x = center.x + cos(angle) * r
        val y = center.y + sin(angle) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}

private fun quadPoint(start: Offset, control: Offset, end: Offset, t: Float): Offset {
    val u = 1f - t
    return Offset(
        u * u * start.x + 2f * u * t * control.x + t * t * end.x,
        u * u * start.y + 2f * u * t * control.y + t * t * end.y,
    )
}
