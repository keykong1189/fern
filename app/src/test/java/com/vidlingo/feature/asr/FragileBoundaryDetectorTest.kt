package com.vidlingo.feature.asr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 普适性防雷单测：不针对 re.mp4 的具体词对，而是验证封闭词类规则，
 * 覆盖用户担心的 a|beautiful / very|good / in|the 以及数词/序数派生。
 */
class FragileBoundaryDetectorTest {

    @Test
    fun `function words cannot end a cue`() {
        val fragile = listOf(
            "two", "many", "the", "a", "very", "in", "at", "to", "I", "could", "will",
            "my", "your", "every", "single", "is", "and", "of", "with", "this", "some",
        )
        fragile.forEach { assertTrue("'$it' must be fragile", !FragileBoundaryDetector.canEndCue(it)) }
    }

    @Test
    fun `content words can end a cue`() {
        val solid = listOf("tubs", "people", "movie", "beautiful", "good", "knew", "draw", "art", "day")
        solid.forEach { assertTrue("'$it' must be solid", FragileBoundaryDetector.canEndCue(it)) }
    }

    @Test
    fun `unseen numeral forms covered by shape rule`() {
        // 盲测思路：词表里没有 twenty-one / twelfth / 12th，靠词形规则兜住
        assertTrue(!FragileBoundaryDetector.canEndCue("twenty-one"))
        assertTrue(!FragileBoundaryDetector.canEndCue("twelfth"))
        assertTrue(!FragileBoundaryDetector.canEndCue("21st"))
        assertTrue(!FragileBoundaryDetector.canEndCue("thirty"))
    }

    @Test
    fun `phrase introducers never end a cue`() {
        // 短语防雷：part of / let the / kind of 的第一个词不能作句尾
        assertTrue(FragileBoundaryDetector.isFragile("Part", "Of"))
        assertTrue(FragileBoundaryDetector.isFragile("let", "The"))
        assertTrue(FragileBoundaryDetector.isFragile("let", "The"))
        assertTrue(FragileBoundaryDetector.isFragile("kind", "of"))
    }

    @Test
    fun `fragile only when right side is a content word`() {
        assertTrue(FragileBoundaryDetector.isFragile("two", "tubs"))
        assertTrue(FragileBoundaryDetector.isFragile("a", "beautiful"))
        assertTrue(FragileBoundaryDetector.isFragile("very", "good"))
        assertTrue(FragileBoundaryDetector.isFragile("in", "the"))
        // 右侧是标点/空 → 不是「虚词+实词」悬置
        assertFalse(FragileBoundaryDetector.isFragile("two", ""))
        // 左侧为实词时，即使右侧是虚词也不是脆弱切点
        assertFalse(FragileBoundaryDetector.isFragile("tubs", "of"))
    }
}
