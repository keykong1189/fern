package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.model.NormalizedBox
import org.junit.Assert.assertEquals
import org.junit.Test

/** 验收：区域过滤只做减法；紧邻翻译行保留、外缘无关行剔除、空带兜底不丢字幕。 */
class OcrRegionPolicyTest {
    private val userBox = NormalizedBox(0f, 0.70f, 1f, 0.10f)
    private val sampleBox = OcrCropPolicy.expand(userBox)

    private fun line(text: String, top: Float, bottom: Float) =
        OcrLine(text, 0.1f, top, 0.9f, bottom)

    @Test
    fun `keeps core and adjacent translation line, drops remote lines`() {
        val lines = listOf(
            line("remote above", 0.02f, 0.08f),
            line("bought", 0.30f, 0.45f),
            line("买了", 0.50f, 0.65f),
            line("remote below", 0.92f, 0.98f),
        )

        val result = OcrRegionPolicy.filter(lines, userBox, sampleBox)

        assertEquals(listOf("bought", "买了"), result.map { it.text })
    }

    @Test
    fun `trusted band reaches part of expansion but not its edge`() {
        val lines = listOf(
            line("edge above", 0.10f, 0.16f),
            line("core", 0.40f, 0.50f),
            line("translation", 0.60f, 0.70f),
            line("edge below", 0.90f, 0.96f),
        )

        val result = OcrRegionPolicy.filter(lines, userBox, sampleBox)

        assertEquals(listOf("core", "translation"), result.map { it.text })
    }

    @Test
    fun `fallback keeps all lines when trusted band is empty`() {
        val lines = listOf(
            line("remote above", 0.02f, 0.08f),
            line("remote below", 0.92f, 0.98f),
        )

        val result = OcrRegionPolicy.filter(lines, userBox, sampleBox)

        assertEquals(lines, result)
    }

    @Test
    fun `horizontal position does not filter`() {
        val lines = listOf(
            line("far left", 0.30f, 0.45f).copy(left = 0.01f, right = 0.05f),
            line("far right", 0.50f, 0.65f).copy(left = 0.95f, right = 0.99f),
        )

        val result = OcrRegionPolicy.filter(lines, userBox, sampleBox)

        assertEquals(listOf("far left", "far right"), result.map { it.text })
    }

    @Test
    fun `empty input stays empty`() {
        assertEquals(
            emptyList<OcrLine>(),
            OcrRegionPolicy.filter(emptyList(), userBox, sampleBox),
        )
    }
}
