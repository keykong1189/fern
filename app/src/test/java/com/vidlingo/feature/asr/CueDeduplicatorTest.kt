package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

/** 落库前相邻完全重复 cue 去重（ASR 幻觉：wash my face ... wash my face）。 */
class CueDeduplicatorTest {

    private fun cue(start: Long, end: Long, text: String) = AsrSegment(start, end, text, 0)

    @Test
    fun `adjacent identical cue is merged`() {
        val cues = listOf(
            cue(1000, 3000, "wash my face quickly"),
            cue(3100, 5100, "wash my face quickly"),
        )
        val out = CueDeduplicator.dedupe(cues)
        assertEquals("actual=$out", 1, out.size)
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
        // 只合并相邻重复；隔了别的台词就不动（可能是有意重复）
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
    fun `current cue that is suffix of previous cue is dropped`() {
        // 幻觉断头话：I didn't start | I didn → 剔除后者
        val cues = listOf(
            cue(1000, 3000, "I didn't start"),
            cue(3100, 4000, "I didn"),
        )
        val out = CueDeduplicator.dedupe(cues)
        assertEquals(1, out.size)
        assertEquals("I didn't start", out[0].text)
    }

    @Test
    fun `subset cue is dropped but legitimate continuation kept`() {
        // "I didn't" 是 "I didn't get round" 的子集 → 剔除
        val cues = listOf(
            cue(5000, 7000, "i didn't get round"),
            cue(7100, 8000, "I didn't"),
        )
        assertEquals(1, CueDeduplicator.dedupe(cues).size)
        // 真续句不是后缀 → 保留
        val cont = listOf(
            cue(1000, 3000, "i went to the store"),
            cue(3100, 5000, "and picked up snacks"),
        )
        assertEquals(2, CueDeduplicator.dedupe(cont).size)
    }

    @Test
    fun `entities suffix dedup merges end time`() {
        val e = com.vidlingo.core.database.CueEntity(
            id = "x", mediaItemId = "m", startMs = 1000, endMs = 3000,
            zh = "", en = "I didn't start", raw = "", speakerId = 0,
        )
        val dup = e.copy(id = "y", startMs = 3100, endMs = 4000, en = "I didn")
        val out = CueDeduplicator.dedupeEntities(listOf(e, dup))
        assertEquals(1, out.size)
        assertEquals(4000L, out[0].endMs)
    }

    @Test
    fun `self repeated tail inside one cue is folded`() {
        // 单条 cue 内自重复：I didn't start I didn → I didn't start
        val cues = listOf(cue(1000, 3000, "I didn't start I didn"))
        val out = CueDeduplicator.dedupe(cues)
        assertEquals(1, out.size)
        assertEquals("I didn't start", out[0].text)
    }

    @Test
    fun `self repeat folding keeps legitimate non-repeating cue`() {
        val cues = listOf(cue(1000, 3000, "I didn't stop all day long"))
        assertEquals("I didn't stop all day long", CueDeduplicator.dedupe(cues)[0].text)
    }

    @Test
    fun `entities self repeat folded`() {
        val e = com.vidlingo.core.database.CueEntity(
            id = "x", mediaItemId = "m", startMs = 1000, endMs = 3000,
            zh = "", en = "I didn't start I didn", raw = "", speakerId = 0,
        )
        assertEquals("I didn't start", CueDeduplicator.dedupeEntities(listOf(e))[0].en)
    }

    @Test
    fun `empty and single unchanged`() {
        assertEquals(emptyList<AsrSegment>(), CueDeduplicator.dedupe(emptyList()))
        val one = listOf(cue(0, 100, "what"))
        assertEquals(one, CueDeduplicator.dedupe(one))
    }
}
