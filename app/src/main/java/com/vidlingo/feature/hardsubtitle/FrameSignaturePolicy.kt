package com.vidlingo.feature.hardsubtitle

/**
 * 字幕区域的轻量帧签名：相邻抽帧画面完全相同时直接复用 OCR 结果，
 * 不再重复跑拉丁 + 中文两套模型。静态字幕在视频里往往持续数秒，
 * 这是硬字幕 OCR 最大的一块可省算力；画面变化（含淡入淡出）会换签名并重新识别。
 */
object FrameSignaturePolicy {
    const val COLS = 32
    const val ROWS = 16

    /**
     * @param sample 取 ARGB 像素；调用方直接从 Bitmap 采样，不整帧拷到堆上。
     */
    fun signature(width: Int, height: Int, sample: (x: Int, y: Int) -> Int): Long {
        if (width <= 0 || height <= 0) return 0L
        var hash = 1_469_598_103_934_665_603L // FNV-1a 64 offset basis
        hash = (hash xor width.toLong()) * 1_099_511_628_211L
        hash = (hash xor height.toLong()) * 1_099_511_628_211L
        for (row in 0 until ROWS) {
            val y = (row.toLong() * height / ROWS).toInt().coerceIn(0, height - 1)
            for (col in 0 until COLS) {
                val x = (col.toLong() * width / COLS).toInt().coerceIn(0, width - 1)
                val argb = sample(x, y)
                val r = (argb shr 16) and 0xFF
                val g = (argb shr 8) and 0xFF
                val b = argb and 0xFF
                val luminance = (r * 299 + g * 587 + b * 114) / 1_000
                hash = (hash xor luminance.toLong()) * 1_099_511_628_211L
            }
        }
        return hash
    }
}
