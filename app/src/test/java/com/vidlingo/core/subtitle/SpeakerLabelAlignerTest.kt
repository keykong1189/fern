package com.vidlingo.core.subtitle

import com.vidlingo.core.database.CueEntity
import com.vidlingo.core.diarization.SpeakerTimeline
import com.vidlingo.core.diarization.TimelineStitcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeakerLabelAlignerTest {

    private fun cue(id: String, startMs: Long, endMs: Long): CueEntity = CueEntity(
        id = id,
        mediaItemId = "media",
        startMs = startMs,
        endMs = endMs,
        zh = "你好",
        en = "hello",
        raw = "hello\n你好",
    )

    private fun timeline(vararg turns: TimelineStitcher.Turn): SpeakerTimeline {
        val list = turns.toList()
        return SpeakerTimeline(
            turns = list,
            speakerCount = if (list.isEmpty()) 0 else list.maxOf { it.speakerId } + 1,
            frameCount = 0,
            activeFrameRatio = 0.0,
            elapsedMs = 0L,
            stats = TimelineStitcher.lengthStats(list),
            switchCount = 0,
            unitCount = 0,
        )
    }

    /** 几何用例显式用 0 偏移；生产默认 -100ms 单独在末尾锁定。 */
    private fun alignWithZeroOffset(
        cues: List<CueEntity>,
        timeline: SpeakerTimeline?,
        config: SpeakerLabelAligner.Config = SpeakerLabelAligner.Config(timingOffsetMs = 0L),
    ) = SpeakerLabelAligner.align(cues, timeline, config)

    @Test
    fun `production default offset compensates the worker plus100ms shift`() {
        assertEquals(-100L, SpeakerLabelAligner.DEFAULT_TIMING_OFFSET_MS)
    }

    @Test
    fun `cue fully inside a turn gets that speaker`() {
        val result = alignWithZeroOffset(
            listOf(cue("c1", 1_000, 3_000)),
            timeline(TimelineStitcher.Turn(0, 4_000, 0)),
        ).single()
        assertEquals(0, result.speakerId)
        assertEquals(1f, result.confidence, 1e-6f)
        assertFalse(result.isMixed)
    }

    @Test
    fun `overlaps of the same speaker across adjacent turns are accumulated`() {
        val result = alignWithZeroOffset(
            listOf(cue("c1", 1_000, 3_000)),
            timeline(
                TimelineStitcher.Turn(900, 1_800, 1),
                TimelineStitcher.Turn(1_800, 2_200, 1),
                TimelineStitcher.Turn(2_200, 3_100, 1),
            ),
        ).single()
        assertEquals(1, result.speakerId)
        assertEquals(1f, result.confidence, 1e-6f)
    }

    @Test
    fun `cue in silence gap is left unlabeled`() {
        val result = alignWithZeroOffset(
            listOf(cue("c1", 2_100, 2_300)),
            timeline(
                TimelineStitcher.Turn(0, 2_000, 0),
                TimelineStitcher.Turn(2_400, 4_000, 1),
            ),
        ).single()
        assertNull(result.speakerId)
        assertEquals(0f, result.confidence, 1e-6f)
    }

    @Test
    fun `low coverage cue is left unlabeled instead of guessing`() {
        val result = alignWithZeroOffset(
            listOf(cue("c1", 1_000, 5_000)),
            timeline(TimelineStitcher.Turn(1_000, 2_500, 0)),
        ).single()
        assertNull(result.speakerId)
        // confidence 是 purity，仍然可见；coverage 0.375 < 0.40 才是拒绝原因。
        assertEquals(1f, result.confidence, 1e-6f)
    }

    @Test
    fun `mixed cue is flagged but sentence text is never split`() {
        val original = cue("c1", 0, 2_000)
        val result = alignWithZeroOffset(
            listOf(original),
            timeline(
                TimelineStitcher.Turn(0, 1_200, 0),
                TimelineStitcher.Turn(1_200, 2_000, 1),
            ),
        ).single()
        assertEquals(0, result.speakerId)
        assertTrue(result.isMixed)
        assertEquals(0.6f, result.confidence, 1e-6f)
        // 对齐产物回写 entity 后，字幕文本与时间轴逐字不变。
        val written = result.toCueEntity()
        assertEquals(original.en, written.en)
        assertEquals(original.zh, written.zh)
        assertEquals(original.startMs, written.startMs)
        assertEquals(original.endMs, written.endMs)
        assertEquals(0.6f, written.speakerConfidence!!, 1e-6f)
    }

    @Test
    fun `third speaker above mixed threshold is still flagged`() {
        val result = alignWithZeroOffset(
            listOf(cue("c1", 0, 3_000)),
            timeline(
                TimelineStitcher.Turn(0, 1_400, 0),
                TimelineStitcher.Turn(1_400, 2_300, 1),
                TimelineStitcher.Turn(2_300, 3_000, 2),
            ),
        ).single()
        assertEquals(0, result.speakerId)
        assertTrue(result.isMixed)
    }

    @Test
    fun `timing offset shifts cue onto diarization axis`() {
        val original = cue("c1", 1_000, 2_000)
        val turns = timeline(
            TimelineStitcher.Turn(1_000, 1_500, 0),
            TimelineStitcher.Turn(1_500, 2_000, 1),
        )
        // 无偏移时两半等长，按 speakerId 稳定选到 S1。
        val base = alignWithZeroOffset(listOf(original), turns).single()
        assertEquals(0, base.speakerId)

        // cue 向后平移 400ms 后，与后半段 S2 的重叠变成 500ms vs 100ms。
        val compensated = alignWithZeroOffset(
            listOf(original),
            turns,
            SpeakerLabelAligner.Config(timingOffsetMs = 400L),
        ).single()
        assertEquals(1, compensated.speakerId)
    }

    @Test
    fun `null or empty timeline leaves cues unlabeled without changing them`() {
        val original = cue("c1", 1_000, 2_000)
        for (timeline in listOf(null, timeline())) {
            val result = alignWithZeroOffset(listOf(original), timeline).single()
            assertNull(result.speakerId)
            assertFalse(result.isMixed)
            assertEquals(original, result.toCueEntity())
        }
    }

    @Test
    fun `display prefix maps zero based ids to S1 S2`() {
        assertEquals("[S1]", SpeakerLabelFormat.prefix(0))
        assertEquals("[S3]", SpeakerLabelFormat.prefix(2))
        assertNull(SpeakerLabelFormat.prefix(null))
    }
}
