package com.vidlingo.core.subtitle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CueAlignmentPolicyTest {

    @Test
    fun `offset is current position minus anchor start`() {
        assertEquals(2_000L, CueAlignmentPolicy.offsetFor(12_000L, 10_000L))
        assertEquals(-1_500L, CueAlignmentPolicy.offsetFor(8_500L, 10_000L))
        assertEquals(0L, CueAlignmentPolicy.offsetFor(10_000L, 10_000L))
    }

    @Test
    fun `effective time shifts selection and never goes negative`() {
        // 字幕延后 2s：媒体 12s 时按 10s 选句，正好命中锚点句。
        assertEquals(10_000L, CueAlignmentPolicy.effectiveMs(12_000L, 2_000L))
        // 字幕提前 2s：媒体 8s 时按 10s 选句。
        assertEquals(10_000L, CueAlignmentPolicy.effectiveMs(8_000L, -2_000L))
        assertEquals(0L, CueAlignmentPolicy.effectiveMs(0L, 5_000L))
    }

    @Test
    fun `effective time still finds the anchored cue after align`() {
        val cues = listOf(
            Cue(10_000L, 12_000L, "上一句", "previous", "previous"),
            Cue(12_000L, 14_000L, "锚点句", "anchor", "anchor"),
            Cue(14_000L, 16_000L, "下一句", "next", "next"),
        )
        val currentMs = 13_000L
        val anchor = cues[1]
        val offset = CueAlignmentPolicy.offsetFor(currentMs, anchor.startMs)
        assertEquals(anchor, SubtitleParser.findCue(cues, CueAlignmentPolicy.effectiveMs(currentMs, offset)))
    }

    @Test
    fun `cue time converts back to media time for seek and loop`() {
        assertEquals(12_000L, CueAlignmentPolicy.mediaMs(10_000L, 2_000L))
        assertEquals(8_000L, CueAlignmentPolicy.mediaMs(10_000L, -2_000L))
        assertEquals(0L, CueAlignmentPolicy.mediaMs(0L, -5_000L))
    }

    @Test
    fun `second tap clears offset`() {
        val first = CueAlignmentPolicy.toggle(0L, 13_000L, 12_000L)
        assertEquals(1_000L, first)
        assertEquals(0L, CueAlignmentPolicy.toggle(first, 20_000L, 12_000L))
    }

    @Test
    fun `tap without anchor does nothing`() {
        assertEquals(0L, CueAlignmentPolicy.toggle(0L, 13_000L, null))
        // 已对齐状态下即使没有锚点句，也要能清除，避免无法回退。
        assertEquals(0L, CueAlignmentPolicy.toggle(2_000L, 13_000L, null))
    }

    @Test
    fun `offset is clamped to five minutes`() {
        assertEquals(CueAlignmentPolicy.MAX_OFFSET_MS, CueAlignmentPolicy.offsetFor(400_000L, 0L))
        assertEquals(-CueAlignmentPolicy.MAX_OFFSET_MS, CueAlignmentPolicy.offsetFor(0L, 400_000L))
    }

    @Test
    fun `active state follows offset`() {
        assertFalse(CueAlignmentPolicy.isActive(0L))
        assertTrue(CueAlignmentPolicy.isActive(1L))
        assertTrue(CueAlignmentPolicy.isActive(-1L))
    }

    @Test
    fun `single anchor is identical to legacy global offset`() {
        val anchors = listOf(CueAnchor(0L, 2_000L))
        assertEquals(10_000L, CueAlignmentPolicy.effectiveMs(12_000L, anchors))
        assertEquals(12_000L, CueAlignmentPolicy.mediaMs(10_000L, anchors))
        assertEquals(CueAlignmentPolicy.effectiveMs(12_000L, 2_000L), CueAlignmentPolicy.effectiveMs(12_000L, anchors))
    }

    @Test
    fun `two anchors align exactly at anchors and interpolate between`() {
        // 12s 的字幕实际在 13s 播（晚 1s）；20s 的字幕实际在 18s 播（早 2s）。
        val anchors = listOf(CueAnchor(12_000L, 13_000L), CueAnchor(20_000L, 18_000L))
        assertEquals(12_000L, CueAlignmentPolicy.effectiveMs(13_000L, anchors))
        assertEquals(20_000L, CueAlignmentPolicy.effectiveMs(18_000L, anchors))
        // 中点 15.5s → 字幕 16s（偏移量从 +1s 线性过渡到 -2s）。
        assertEquals(16_000L, CueAlignmentPolicy.effectiveMs(15_500L, anchors))
        // 两端之外沿用最近的媒体锚点的固定偏移（13s 锚点偏移 +1s）。
        assertEquals(9_000L, CueAlignmentPolicy.effectiveMs(10_000L, anchors))
        assertEquals(23_000L, CueAlignmentPolicy.effectiveMs(21_000L, anchors))
    }

    @Test
    fun `cue to media mapping stays inverse of selection mapping`() {
        val anchors = listOf(CueAnchor(12_000L, 13_000L), CueAnchor(20_000L, 18_000L))
        for (cueTime in listOf(10_000L, 12_000L, 16_000L, 20_000L, 25_000L)) {
            val media = CueAlignmentPolicy.mediaMs(cueTime, anchors)
            assertEquals(cueTime, CueAlignmentPolicy.effectiveMs(media, anchors))
        }
    }

    @Test
    fun `tap adds removes and clears anchors by cue identity`() {
        val (one, r1) = CueAlignmentPolicy.tap(emptyList(), 12_000L, 13_000L)
        assertEquals(CueAlignmentPolicy.TapResult.ADDED, r1)
        assertEquals(listOf(CueAnchor(12_000L, 13_000L)), one)

        val (two, r2) = CueAlignmentPolicy.tap(one, 20_000L, 18_000L)
        assertEquals(CueAlignmentPolicy.TapResult.ADDED, r2)
        assertEquals(2, two.size)
        assertEquals(12_000L, two.first().cueStartMs)

        val (deduped, r3) = CueAlignmentPolicy.tap(two, 12_000L, 14_000L)
        assertEquals(CueAlignmentPolicy.TapResult.REMOVED, r3)
        assertEquals(1, deduped.size)
        assertEquals(20_000L, deduped.first().cueStartMs)

        val (empty, r4) = CueAlignmentPolicy.tap(deduped, 20_000L, 19_000L)
        assertEquals(CueAlignmentPolicy.TapResult.CLEARED_ALL, r4)
        assertTrue(empty.isEmpty())
        assertFalse(CueAlignmentPolicy.isActive(empty))
    }

    @Test
    fun `tap without current cue clears all existing anchors`() {
        val anchors = listOf(CueAnchor(12_000L, 13_000L))
        val (empty, result) = CueAlignmentPolicy.tap(anchors, null, 15_000L)
        assertEquals(CueAlignmentPolicy.TapResult.CLEARED_ALL, result)
        assertTrue(empty.isEmpty())
        assertEquals(
            CueAlignmentPolicy.TapResult.NOOP,
            CueAlignmentPolicy.tap(emptyList(), null, 15_000L).second,
        )
    }

    @Test
    fun `anchor offset is clamped and never produces negative media time`() {
        val (anchors, _) = CueAlignmentPolicy.tap(emptyList(), 1_000L, 400_000L)
        assertEquals(CueAlignmentPolicy.MAX_OFFSET_MS, anchors.first().offsetMs)
        val (early, _) = CueAlignmentPolicy.tap(emptyList(), 400_000L, 0L)
        assertEquals(100_000L, early.first().mediaMs)
        assertEquals(-CueAlignmentPolicy.MAX_OFFSET_MS, early.first().offsetMs)
    }
}
