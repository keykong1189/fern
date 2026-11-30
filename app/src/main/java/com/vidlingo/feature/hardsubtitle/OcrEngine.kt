package com.vidlingo.feature.hardsubtitle

import android.graphics.Bitmap
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.vidlingo.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.withContext
import javax.inject.Inject

interface OcrEngine {
    suspend fun recognize(bitmap: Bitmap): List<OcrLine>
}

/** ML Kit Text Recognition v2：拉丁 + 中文模型并行，合并去重后按阅读顺序输出。 */
class MlKitOcrEngine @Inject constructor(
    private val dispatchers: DispatcherProvider,
) : OcrEngine {
    private val latin: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val chinese: TextRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    override suspend fun recognize(bitmap: Bitmap): List<OcrLine> = withContext(dispatchers.io) {
        if (bitmap.width <= 0 || bitmap.height <= 0) return@withContext emptyList()
        val image = InputImage.fromBitmap(bitmap, 0)
        val results = listOf(latin, chinese)
            .mapNotNull { recognizer -> runCatching { Tasks.await(recognizer.process(image)) }.getOrNull() }
            .map { result ->
                result.textBlocks.flatMap { block -> block.lines }.mapNotNull { line ->
                    val text = line.text.trim()
                    val rect = line.boundingBox ?: return@mapNotNull null
                    if (text.isBlank()) return@mapNotNull null
                    OcrLine(
                        text = text,
                        left = (rect.left.coerceAtLeast(0) / bitmap.width.toFloat()).coerceIn(0f, 1f),
                        top = (rect.top.coerceAtLeast(0) / bitmap.height.toFloat()).coerceIn(0f, 1f),
                        right = (rect.right.coerceAtMost(bitmap.width) / bitmap.width.toFloat()).coerceIn(0f, 1f),
                        bottom = (rect.bottom.coerceAtMost(bitmap.height) / bitmap.height.toFloat()).coerceIn(0f, 1f),
                    )
                }
            }
        return@withContext OcrLinePolicy.combine(results)
    }
}
