package com.vidlingo.feature.hardsubtitle

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrLinePolicyTest {
    @Test
    fun `combines bilingual lines in reading order and deduplicates`() {
        val latin = listOf(OcrLine("Hello world", 0.1f, 0.2f, 0.9f, 0.3f))
        val chinese = listOf(OcrLine("你好世界", 0.1f, 0.4f, 0.9f, 0.5f))
        val duplicate = listOf(OcrLine("HELLO  WORLD", 0.1f, 0.2f, 0.9f, 0.3f))

        val result = OcrLinePolicy.combine(listOf(latin, chinese, duplicate))

        assertEquals(listOf("Hello world", "你好世界"), result.map { it.text })
    }

    @Test
    fun `empty recognizer results are ignored`() {
        assertEquals(emptyList<OcrLine>(), OcrLinePolicy.combine(listOf(emptyList(), emptyList())))
    }
}
