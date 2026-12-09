package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrQualityTest {
    @Test
    fun `ambient captions are detected`() {
        assertTrue(AsrQuality.isAmbientCaption("[Birds]"))
        assertTrue(AsrQuality.isAmbientCaption("(crying)"))
        assertTrue(AsrQuality.isAmbientCaption("  (sad music)  "))
        assertTrue(AsrQuality.isAmbientCaption("[crickets chirping]"))
    }

    @Test
    fun `real speech is not filtered out`() {
        assertFalse(AsrQuality.isAmbientCaption("that's called art"))
        assertFalse(AsrQuality.isAmbientCaption("那叫艺术"))
        assertFalse(AsrQuality.isAmbientCaption("[laughs] loudly"))
        assertFalse(AsrQuality.isAmbientCaption("(2024) highlights"))
    }

    @Test
    fun `overlap duplicates are removed but distinct speech kept`() {
        val segments = listOf(
            AsrSegment(28_000L, 30_500L, "I bought your favorite snacks"),
            AsrSegment(29_000L, 30_500L, "I bought your favorite snacks"), // 重叠区重复
            AsrSegment(30_500L, 32_000L, "You never seen them before"),
            AsrSegment(32_000L, 34_000L, "Surprise"),
        )
        val deduped = AsrQuality.dedupeOverlap(segments)
        assertEquals(3, deduped.size)
        assertEquals("I bought your favorite snacks", deduped[0].text)
        assertEquals("You never seen them before", deduped[1].text)
        assertEquals("Surprise", deduped[2].text)
    }

    @Test
    fun `same text far apart in time is kept as two utterances`() {
        val segments = listOf(
            AsrSegment(0L, 2_000L, "thank you"),
            AsrSegment(60_000L, 62_000L, "thank you"),
        )
        assertEquals(2, AsrQuality.dedupeOverlap(segments).size)
    }

    @Test
    fun `usable segments drop hallucinations only`() {
        val segments = listOf(
            AsrSegment(0L, 2_000L, "[Birds]"),
            AsrSegment(2_000L, 4_000L, "that's called art"),
            AsrSegment(4_000L, 6_000L, "(crickets chirping)"),
        )
        val usable = AsrQuality.usableSegments(segments)
        assertEquals(1, usable.size)
        assertEquals("that's called art", usable.first().text)
        assertTrue(AsrQuality.usableSegments(listOf(segments.first(), segments.last())).isEmpty())
    }

    @Test
    fun `asterisk onomatopoeia hallucinations are filtered`() {
        assertTrue(AsrQuality.isAmbientCaption("*Slurp*"))
        assertTrue(AsrQuality.isAmbientCaption(" *hahaha* "))
        val usable = AsrQuality.usableSegments(
            listOf(AsrSegment(0L, 1_000L, "*Slurp*"), AsrSegment(1_000L, 3_000L, "Oh, baby")),
        )
        assertEquals(1, usable.size)
        assertEquals("Oh, baby", usable.first().text)
    }

    @Test
    fun `ambient prefix is stripped but real speech survives`() {
        assertEquals("Oh, baby.", AsrQuality.stripAmbientPrefix("*Slurp* Oh, baby."))
        assertEquals("Happy birthday", AsrQuality.stripAmbientPrefix("[music] Happy birthday"))
        assertEquals("that's called art", AsrQuality.stripAmbientPrefix("that's called art"))
    }

    @Test
    fun `long punctuation-free segments are treated as hallucination blobs`() {
        assertTrue(
            AsrQuality.isSuspiciouslyLong(
                AsrSegment(0L, 28_000L, "I bought your favorite snacks and everything you could find"),
            ),
        )
        assertFalse(AsrQuality.isSuspiciouslyLong(AsrSegment(0L, 28_000L, "Yes. No. Maybe.")))
        assertFalse(AsrQuality.isSuspiciouslyLong(AsrSegment(0L, 8_000L, "no punctuation here")))
    }

    @Test
    fun `consecutive hallucination loops collapse to first utterance`() {
        val segments = listOf(
            AsrSegment(69_000L, 70_000L, "heartless."),
            AsrSegment(71_000L, 72_000L, "heartless."),
            AsrSegment(73_000L, 74_000L, "heartless,"),
            AsrSegment(75_000L, 76_000L, "and the cutest."),
            AsrSegment(80_000L, 81_000L, "heartless."),
        )
        val deduped = AsrQuality.dedupeRepeats(segments)
        assertEquals(2, deduped.size)
        assertEquals("heartless.", deduped[0].text)
        assertEquals("and the cutest.", deduped[1].text)
    }

    @Test
    fun `hallucination loops with multi-second gaps collapse`() {
        val segments = listOf(
            AsrSegment(69_000L, 70_000L, "heartless."),
            AsrSegment(71_000L, 72_000L, "heartless."),
            AsrSegment(73_000L, 74_000L, "heartless,"),
            AsrSegment(75_000L, 76_000L, "and the cutest."),
            AsrSegment(80_000L, 81_000L, "heartless."),
        )
        val deduped = AsrQuality.dedupeRepeats(segments)
        assertEquals(2, deduped.size)
        assertEquals("heartless.", deduped[0].text)
        assertEquals("and the cutest.", deduped[1].text)
    }

    @Test
    fun `genuine repeated dialogue far apart is kept`() {
        val segments = listOf(
            AsrSegment(0L, 2_000L, "thank you"),
            AsrSegment(30_000L, 32_000L, "thank you"),
        )
        assertEquals(2, AsrQuality.dedupeRepeats(segments).size)
    }

    // splitLongSegments 已删除：长句切分全权交给 SpeakerAwareCueBuilder。
    // AsrQuality 现在只做幻觉过滤与去重，不再按字符数/时长/连词切句。

    @Test
    fun `near duplicate with different end time keeps the longer text`() {
        val segments = listOf(
            AsrSegment(54_000L, 56_000L, "You could have made a toast."),
            AsrSegment(55_000L, 57_000L, "You could have made a toast with this."),
        )
        val deduped = AsrQuality.dedupeOverlap(segments)
        assertEquals(1, deduped.size)
        assertEquals("You could have made a toast with this.", deduped.first().text)
        assertEquals(54_000L, deduped.first().startMs)
        assertEquals(57_000L, deduped.first().endMs)
    }

    @Test
    fun `short dialogue is not swallowed by a longer overlapping line`() {
        // 块边界处识别引擎常把「短句 + 下一句」合成一条长 segment，同时在相邻块
        // 单独输出短句。14 字符的短句若被 contains 门槛(12)误判为重复会被整句吞掉
        // （bro.mp4 4871s 的 "Arthur, look at me." 漏句即属此类）。
        val segments = listOf(
            AsrSegment(4_870_000L, 4_872_000L, "Arthur, look at me."),
            AsrSegment(4_871_000L, 4_876_000L, "Arthur, look at me. I just came to see some old friends."),
        )
        val deduped = AsrQuality.dedupeOverlap(segments)
        assertEquals(2, deduped.size)
        assertTrue(deduped.any { it.text == "Arthur, look at me." })
    }

    @Test
    fun `short sentences are not dropped by overlap containment`() {
        // contains 判断的长度门槛提到 20 字符后，短句即使在时间重叠区也各自保留。
        val segments = listOf(
            AsrSegment(28_000L, 30_000L, "heartless."),
            AsrSegment(29_000L, 31_000L, "heartless."),
        )
        assertEquals(1, AsrQuality.dedupeOverlap(segments).size) // 完全相同仍去重
        val distinct = listOf(
            AsrSegment(28_000L, 30_000L, "heartless."),
            AsrSegment(29_000L, 31_000L, "hahaha."),
        )
        assertEquals(2, AsrQuality.dedupeOverlap(distinct).size)
    }

    @Test
    fun `intra sentence repeat collapses to one utterance`() {
        assertEquals("no nodules", AsrQuality.collapseIntraSentenceRepeat("no nodules no nodules no nodules"))
        assertEquals("hold on", AsrQuality.collapseIntraSentenceRepeat("hold on hold on hold on hold"))
        assertEquals("sorry", AsrQuality.collapseIntraSentenceRepeat("sorry sorry sorry"))
    }

    @Test
    fun `genuine repeated phrases are preserved`() {
        val text = "never say never again"
        assertEquals(text, AsrQuality.collapseIntraSentenceRepeat(text))
        assertEquals("no way", AsrQuality.collapseIntraSentenceRepeat("no way"))
    }
}
