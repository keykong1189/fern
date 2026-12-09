package com.vidlingo.feature.hardsubtitle

import org.junit.Assert.assertEquals
import org.junit.Test

/** 验收：同一行只留一条；按语种与文本质量择优；相邻行不误并；阅读顺序不变。 */
class OcrLinePolicyTest {
    private fun line(
        text: String,
        top: Float,
        bottom: Float = top + 0.08f,
        left: Float = 0.1f,
        right: Float = 0.9f,
        source: OcrRecognizer = OcrRecognizer.UNKNOWN,
    ) = OcrLine(text, left, top, right, bottom, source)

    @Test
    fun `combines bilingual lines in reading order and deduplicates`() {
        val latin = listOf(line("Hello world", 0.2f))
        val chinese = listOf(line("你好世界", 0.4f))
        val duplicate = listOf(line("HELLO  WORLD", 0.2f))

        val result = OcrLinePolicy.combine(listOf(latin, chinese, duplicate))

        assertEquals(listOf("Hello world", "你好世界"), result.map { it.text })
    }

    @Test
    fun `same row keeps latin model result for pure latin subtitle`() {
        val latin = listOf(line("bought", 0.3f, source = OcrRecognizer.LATIN))
        val chinese = listOf(line("Ubought", 0.3f, source = OcrRecognizer.CHINESE))

        val result = OcrLinePolicy.combine(listOf(latin, chinese))

        assertEquals(listOf("bought"), result.map { it.text })
    }

    @Test
    fun `same row keeps chinese model result for chinese subtitle`() {
        val latin = listOf(line("??", 0.3f, source = OcrRecognizer.LATIN))
        val chinese = listOf(line("早上好", 0.3f, source = OcrRecognizer.CHINESE))

        val result = OcrLinePolicy.combine(listOf(latin, chinese))

        assertEquals(listOf("早上好"), result.map { it.text })
    }

    @Test
    fun `same row keeps cjk variant of mixed subtitle`() {
        val latin = listOf(line("bought", 0.3f, source = OcrRecognizer.LATIN))
        val chinese = listOf(line("bought 买了", 0.3f, source = OcrRecognizer.CHINESE))

        val result = OcrLinePolicy.combine(listOf(latin, chinese))

        assertEquals(listOf("bought 买了"), result.map { it.text })
    }

    @Test
    fun `adjacent rows are not merged`() {
        val latin = listOf(
            line("first line", 0.2f, source = OcrRecognizer.LATIN),
            line("second line", 0.45f, source = OcrRecognizer.LATIN),
        )

        val result = OcrLinePolicy.combine(listOf(latin))

        assertEquals(listOf("first line", "second line"), result.map { it.text })
    }

    @Test
    fun `three rows keep reading order and pick per row`() {
        val latin = listOf(
            line("Ufirst", 0.2f, source = OcrRecognizer.CHINESE),
            line("first", 0.2f, source = OcrRecognizer.LATIN),
            line("second", 0.45f, source = OcrRecognizer.LATIN),
        )
        val chinese = listOf(line("第二行", 0.45f, source = OcrRecognizer.CHINESE))

        val result = OcrLinePolicy.combine(listOf(latin, chinese))

        assertEquals(listOf("first", "第二行"), result.map { it.text })
    }

    @Test
    fun `within same language cleaner text wins`() {
        val latin = listOf(
            line("b?u?ght", 0.3f, source = OcrRecognizer.LATIN),
            line("bought", 0.3f, source = OcrRecognizer.LATIN),
        )

        val result = OcrLinePolicy.combine(listOf(latin))

        assertEquals(listOf("bought"), result.map { it.text })
    }

    @Test
    fun `empty recognizer results are ignored`() {
        assertEquals(emptyList<OcrLine>(), OcrLinePolicy.combine(listOf(emptyList(), emptyList())))
    }
}
