package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

/** 落库前相邻【完全重复】cue 去重；不做前后缀包含/子串吞噬。 */
class CueDeduplicatorTest {

    private fun cue(start: Long, end: Long, text: String) = AsrSegment(start, end, text, 0)

    @Test
    fun `adjacent identical cue is merged`() {
        val cues = listOf(
            cue(1000, 3000, "wash my face quickly"),
            cue(3100, 5100, "wash my face quickly"),
        )
        val out = CueDeduplicator.dedupe(cues)
        assertEquals(1, out.size)
        assertEquals(1000L, out[0].startMs)
        assertEquals(5100L, out[0].endMs)
    }

    @Test
    fun `identical text ignoring case and punctuation is merged`() {
        val cues = listOf(
            cue(1000, 3000, "Just wash my face quickly"),
            cue(3100, 5100, "just wash my face quickly."),
        )
        assertEquals(1, CueDeduplicator.dedupe(cues).size)
    }

    @Test
    fun `non-adjacent duplicate is kept`() {
        val cues = listOf(
            cue(1000, 3000, "wash my face"),
            cue(3100, 5100, "brush my teeth"),
            cue(5200, 7200, "wash my face"),
        )
        assertEquals(3, CueDeduplicator.dedupe(cues).size)
    }

    @Test
    fun `distinct cues unchanged`() {
        val cues = listOf(
            cue(1000, 3000, "i bought snacks"),
            cue(3100, 5100, "i knew it"),
        )
        assertEquals(cues, CueDeduplicator.dedupe(cues))
    }

    @Test
    fun `suffix of previous cue is NOT dropped`() {
        // 前后缀包含逻辑已废除：合法长句不能被当成"幻觉断头话"吞掉。
        val cues = listOf(
            cue(1000, 3000, "i didn't start all day long"),
            cue(3100, 5100, "i didn't start"),
        )
        assertEquals("suffix must be kept: ${CueDeduplicator.dedupe(cues)}", 2, CueDeduplicator.dedupe(cues).size)
    }

    @Test
    fun `self repeat tail is NOT folded`() {
        // 自重复折叠已废除：不做任何形态的文本吞噬。
        val cues = listOf(cue(1000, 5000, "no no no hold on"))
        assertEquals(cues, CueDeduplicator.dedupe(cues))
    }

    @Test
    fun `entities adjacent duplicate merged keeping first start`() {
        val e = com.vidlingo.core.database.CueEntity(
            id = "x", mediaItemId = "m", startMs = 1000, endMs = 3000,
            zh = "", en = "wash my face", raw = "", speakerId = 0,
        )
        val dup = e.copy(id = "y", startMs = 3100, endMs = 5100)
        val out = CueDeduplicator.dedupeEntities(listOf(e, dup))
        assertEquals(1, out.size)
        assertEquals(1000L, out[0].startMs)
        assertEquals(5100L, out[0].endMs)
    }

    @Test
    fun `empty and single unchanged`() {
        assertEquals(emptyList<AsrSegment>(), CueDeduplicator.dedupe(emptyList()))
        val one = listOf(cue(0, 100, "only"))
        assertEquals(one, CueDeduplicator.dedupe(one))
    }
}
