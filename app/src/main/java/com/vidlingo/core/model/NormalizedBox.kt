package com.vidlingo.core.model

/** 归一化到 0..1 的矩形；x/y 是左上角，w/h 是宽高。 */
data class NormalizedBox(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
)

object BboxCodec {
    fun encode(box: NormalizedBox): String = listOf(box.x, box.y, box.w, box.h)
        .joinToString(",") { "%.4f".format(it) }

    fun decode(raw: String?): NormalizedBox? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(',')
        if (parts.size != 4) return null
        val values = parts.map { it.toFloatOrNull() ?: return null }
        if (values.any { !it.isFinite() }) return null
        return clamp(NormalizedBox(values[0], values[1], values[2], values[3]))
    }

    fun clamp(box: NormalizedBox): NormalizedBox {
        val left = box.x.coerceIn(0f, 1f)
        val top = box.y.coerceIn(0f, 1f)
        val right = (box.x + box.w).coerceIn(0f, 1f)
        val bottom = (box.y + box.h).coerceIn(0f, 1f)
        return NormalizedBox(
            x = minOf(left, right),
            y = minOf(top, bottom),
            w = kotlin.math.abs(right - left),
            h = kotlin.math.abs(bottom - top),
        )
    }
}
