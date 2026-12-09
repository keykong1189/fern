package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrChunkerTest {
    @Test
    fun `pcm splits into fixed 30 second chunks with offsets`() {
        val sampleRate = 16_000
        val chunkMs = 1_000L
        val pcm = ByteArray(sampleRate * 2 * 2_500 / 1_000) // 2.5 秒

        val chunks = AsrChunker.chunk(pcm, sampleRate, chunkMs)

        assertEquals(3, chunks.size)
        assertEquals(0L, chunks[0].offsetMs)
        assertEquals(32_000, chunks[0].bytes.size)
        assertEquals(1_000L, chunks[1].offsetMs)
        assertEquals(2_000L, chunks[2].offsetMs)
        assertEquals(16_000, chunks[2].bytes.size)
    }

    @Test
    fun `overlap chunks keep real offset and cover the gap`() {
        val sampleRate = 16_000
        val pcm = ByteArray(sampleRate * 2 * 7_000 / 1_000) // 7 秒
        val chunks = AsrChunker.chunk(pcm, sampleRate, 3_000L, overlapMs = 1_000L)

        // 步长 2s：块起点 0/2/4，每块 3s，共覆盖到 7s。
        assertEquals(listOf(0L, 2_000L, 4_000L), chunks.map { it.offsetMs })
        assertEquals(0L, chunks[0].overlapMs)
        assertEquals(1_000L, chunks[1].overlapMs)
        assertEquals(1_000L, chunks[2].overlapMs)
        // 块 1 覆盖 [2,5]，块 0 覆盖 [0,3]，重叠 [2,3] 1 秒。
        assertTrue(chunks.all { it.bytes.size >= sampleRate * 2 * 2 })
    }

    @Test
    fun `plan describes chunks without copying pcm`() {
        val plans = AsrChunker.plan(7_000L, 3_000L, 1_000L)

        assertEquals(listOf(0L, 2_000L, 4_000L), plans.map { it.offsetMs })
        assertEquals(listOf(3_000L, 3_000L, 3_000L), plans.map { it.durationMs })
        assertEquals(listOf(0L, 1_000L, 1_000L), plans.map { it.overlapMs })
    }

    @Test
    fun `invalid input yields empty chunk list`() {
        assertEquals(0, AsrChunker.chunk(ByteArray(0), 16_000, 30_000).size)
        assertEquals(0, AsrChunker.chunk(ByteArray(100), 0, 30_000).size)
    }
}
