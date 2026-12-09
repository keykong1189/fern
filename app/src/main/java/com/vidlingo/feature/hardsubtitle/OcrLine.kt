package com.vidlingo.feature.hardsubtitle

/** 识别来源：同一行可能被多个模型各识别一次，择优时需要知道是谁输出的。 */
enum class OcrRecognizer { LATIN, CHINESE, UNKNOWN }

/** OCR 行：坐标归一化到输入 bitmap（裁剪区域）的 0..1。 */
data class OcrLine(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val source: OcrRecognizer = OcrRecognizer.UNKNOWN,
)
