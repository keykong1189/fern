package com.vidlingo.core.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P1.0 边界单测：确认 transcribePcmFile 的窗口规划不再静默吞尾。
 * 旧逻辑 `if (remaining <= overlapMs) break` 会让短输入（<= overlap）一个窗口都不跑。
 */
class AsrWindowPlannerTest {
    private val chunk = 60_000L
    private val overlap = 1_000L

    @Test
    fun shortInput_125ms_yieldsOneFullWindow() {
        // P0 A/C 对照里 125ms 的 turn：旧逻辑直接 break，0 窗口。
        val windows = AsrWindowPlanner.plan(125L, chunk, overlap)
        assertEquals(1, windows.size)
        assertEquals(0L, windows[0].startMs)
        assertEquals(125L, windows[0].durationMs)
    }

    @Test
    fun shortInput_446ms_yieldsOneFullWindow() {
        // 446ms 的 "what" turn：旧逻辑 0 窗口；新逻辑整段带上下文一次送入。
        val windows = AsrWindowPlanner.plan(446L, chunk, overlap)
        assertEquals(1, windows.size)
        assertEquals(446L, windows[0].durationMs)
    }

    @Test
    fun shortInputs_atOverlapBoundary() {
        for (total in listOf(999L, 1_000L, 1_001L, 1_500L)) {
            val windows = AsrWindowPlanner.plan(total, chunk, overlap)
            assertTrue("total=$total must have >=1 window", windows.isNotEmpty())
            assertEquals("total=$total must reach end", total, windows.last().endMs())
        }
    }

    @Test
    fun exactlyOneChunk_hasSingleWindow() {
        val windows = AsrWindowPlanner.plan(chunk, chunk, overlap)
        assertEquals(1, windows.size)
        assertEquals(0L, windows[0].startMs)
        assertEquals(chunk, windows[0].durationMs)
    }

    @Test
    fun chunkMinusOne_hasSingleWindow() {
        val windows = AsrWindowPlanner.plan(chunk - 1, chunk, overlap)
        assertEquals(1, windows.size)
        assertEquals(chunk - 1, windows[0].durationMs)
    }

    @Test
    fun chunkPlusOne_secondWindowIsNotIsolated() {
        // 60_001ms：第二个窗口从 59_000ms 起，带 1_000ms 前文，不是孤立 1ms 片段。
        val windows = AsrWindowPlanner.plan(chunk + 1, chunk, overlap)
        assertEquals(2, windows.size)
        assertEquals(0L, windows[0].startMs)
        assertEquals(chunk, windows[0].durationMs)
        assertEquals(chunk - overlap, windows[1].startMs)
        assertEquals(overlap + 1, windows[1].durationMs)
        assertEquals(chunk + 1, windows.last().endMs())
    }

    @Test
    fun chunkPlus500_tailMergedIntoPreviousWindow() {
        val windows = AsrWindowPlanner.plan(chunk + 500, chunk, overlap)
        assertEquals(2, windows.size)
        assertEquals(chunk + 500, windows.last().endMs())
        assertEquals(overlap + 500, windows.last().durationMs)
    }

    @Test
    fun twoChunksPlus300_tailCovered() {
        val total = 2 * chunk + 300
        val windows = AsrWindowPlanner.plan(total, chunk, overlap)
        assertEquals(3, windows.size)
        assertEquals(total, windows.last().endMs())
        // 第二窗口起点 = chunk - overlap；第三窗口起点 = 2*chunk - 2*overlap
        assertEquals(chunk - overlap, windows[1].startMs)
        assertEquals(2 * chunk - 2 * overlap, windows[2].startMs)
        // 起点比无重叠位置提前 2×overlap，故末窗长度 = 300 + 2×overlap。
        assertEquals(2 * overlap + 300, windows.last().durationMs)
    }

    @Test
    fun longInput_coversEverySampleWithOverlapStitch() {
        val total = 185_000L // v3.5.8 全片 PCM 毫秒级任意值
        val windows = AsrWindowPlanner.plan(total, chunk, overlap)
        assertTrue(windows.size >= 3)
        assertEquals(total, windows.last().endMs())
        var prevEnd = 0L
        windows.forEachIndexed { index, window ->
            assertTrue("window[$index] duration must be > 0", window.durationMs > 0)
            if (index == 0) {
                assertEquals(0L, window.startMs)
            } else {
                assertEquals("window[$index] must overlap by $overlap", overlap, prevEnd - window.startMs)
            }
            prevEnd = window.endMs()
        }
        // 任意采样点都被至少一个窗口覆盖（无静默空洞）。窗口是半开区间，终点 total 不属于任何窗口。
        for (ms in 0L until total step 1_000L) {
            assertTrue("ms=$ms must be covered", windows.any { ms in it.startMs until it.endMs() })
        }
    }

    @Test
    fun zeroOverlap_hasNoGapsAndNoDuplicates() {
        val total = 2 * chunk + 500
        val windows = AsrWindowPlanner.plan(total, chunk, 0L)
        assertEquals(3, windows.size)
        assertEquals(total, windows.last().endMs())
        windows.forEachIndexed { index, window ->
            if (index > 0) assertEquals(windows[index - 1].endMs(), window.startMs)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidOverlap_rejected() {
        AsrWindowPlanner.plan(10_000, chunk, chunk)
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyRange_rejected() {
        AsrWindowPlanner.plan(0L, chunk, overlap)
    }

    private fun AsrWindowPlanner.Window.endMs(): Long = startMs + durationMs
}
