package com.vidlingo.feature.hardsubtitle

/** OCR 行：坐标归一化到输入 bitmap（裁剪区域）的 0..1。 */
data class OcrLine(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)
