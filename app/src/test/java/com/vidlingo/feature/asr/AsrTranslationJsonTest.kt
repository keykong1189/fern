package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrTranslationJsonTest {
    @Test
    fun `parses translations with fenced json`() {
        val raw = """```json {"translations":["你好","世界"]} ```"""
        assertEquals(listOf("你好", "世界"), AsrTranslationJson.parse(raw, 2))
    }

    @Test
    fun `falls back to blanks for missing or short arrays`() {
        assertEquals(listOf("只有一个", ""), AsrTranslationJson.parse("""{"translations":["只有一个"]}""", 2))
        assertEquals(listOf("", ""), AsrTranslationJson.parse("not json", 2))
    }

    @Test
    fun `prompt asks for same count and json only`() {
        val prompt = AsrTranslationJson.systemPrompt()
        assert(prompt.contains("JSON"))
        assert(prompt.contains("数量一致"))
    }
}
