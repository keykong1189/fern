package com.vidlingo.core.mastery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v3.4.1 轻量查词浮层：解析优先级与本地兜底的纯逻辑单测。 */
class QuickGlossPolicyTest {

    @Test
    fun `内置词典给出音标与中文释义`() {
        val gloss = QuickGlossPolicy.resolve("think", contextZh = "我认为这很重要")
        assertEquals(QuickGloss.Source.LOCAL_DICTIONARY, gloss.source)
        assertEquals("/θɪŋk/", gloss.ipa)
        assertEquals("认为；思考", gloss.meaning)
        assertEquals("我认为这很重要", gloss.contextZh)
        assertTrue(gloss.hasLocalMeaning)
    }

    @Test
    fun `大小写与词形归一后仍能命中词典`() {
        val upper = QuickGlossPolicy.resolve("THINK")
        assertEquals(QuickGloss.Source.LOCAL_DICTIONARY, upper.source)
        assertEquals("认为；思考", upper.meaning)

        val inflected = QuickGlossPolicy.resolve("walked")
        assertEquals(QuickGloss.Source.LOCAL_DICTIONARY, inflected.source)
        assertEquals("走路（过去式）", inflected.meaning)
    }

    @Test
    fun `缩写和双写辅音变形仍能命中内置词典`() {
        listOf("can't", "didn't", "we're", "you're", "that's", "there's", "here's").forEach {
            val gloss = QuickGlossPolicy.resolve(it)
            assertEquals("$it 应命中本地词典", QuickGloss.Source.LOCAL_DICTIONARY, gloss.source)
            assertTrue("$it 应有中文释义", gloss.meaning.isNotBlank())
        }
        listOf("getting", "ended", "hoping", "two", "tubs").forEach {
            val gloss = QuickGlossPolicy.resolve(it)
            assertEquals("$it 应命中本地词典", QuickGloss.Source.LOCAL_DICTIONARY, gloss.source)
        }
    }

    @Test
    fun `不规则词还原后命中CEFR等级兜底`() {
        val gloss = QuickGlossPolicy.resolve("hid", levelOf = { word ->
            if (word == "hide") CefrLevel.B1 else null
        })
        assertEquals(QuickGloss.Source.CEFR_LEVEL, gloss.source)
        assertEquals(CefrLevel.B1, gloss.level)
    }

    @Test
    fun `缓存释义优先于内置词典且缺音标时由词典补齐`() {
        val gloss = QuickGlossPolicy.resolve(
            word = "think",
            cached = QuickGlossPolicy.CachedDefinition("think", "思索，认为（语境义）", ipa = ""),
        )
        assertEquals(QuickGloss.Source.CACHED, gloss.source)
        assertEquals("思索，认为（语境义）", gloss.meaning)
        assertEquals("/θɪŋk/", gloss.ipa)
    }

    @Test
    fun `缓存没有释义时降级到内置词典`() {
        val gloss = QuickGlossPolicy.resolve(
            word = "flower",
            cached = QuickGlossPolicy.CachedDefinition("flower", "", ipa = "/custom/"),
        )
        assertEquals(QuickGloss.Source.LOCAL_DICTIONARY, gloss.source)
        assertEquals("花", gloss.meaning)
    }

    @Test
    fun `词典未收录时用CEFR等级兜底且不编造中文释义`() {
        val gloss = QuickGlossPolicy.resolve("astronomer", levelOf = { CefrLevel.C2 })
        assertEquals(QuickGloss.Source.CEFR_LEVEL, gloss.source)
        assertEquals("CEFR C2 等级词（本地基础释义，点「详情」看完整解释）", gloss.meaning)
        assertEquals("", gloss.ipa)
        assertEquals(CefrLevel.C2, gloss.level)
    }

    @Test
    fun `完全未知词给出引导详情的提示`() {
        val gloss = QuickGlossPolicy.resolve("zzzqqqxyz")
        assertEquals(QuickGloss.Source.UNKNOWN, gloss.source)
        assertEquals("暂无本地释义，点「详情」联网查询", gloss.meaning)
        assertFalse(gloss.hasLocalMeaning)
    }

    @Test
    fun `内置词典规模足够覆盖高频词`() {
        assertTrue(QuickGlossPolicy.dictionarySize() >= 180)
    }
}
