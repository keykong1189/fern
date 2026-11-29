package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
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
    fun `invalid input yields empty chunk list`() {
        assertEquals(0, AsrChunker.chunk(ByteArray(0), 16_000, 30_000).size)
        assertEquals(0, AsrChunker.chunk(ByteArray(100), 0, 30_000).size)
    }

    @Test
    fun `model names map case insensitively`() {
        assertEquals(AsrModel.BASE, AsrModel.fromName("base"))
        assertEquals(AsrModel.SMALL, AsrModel.fromName("SMALL"))
        assertEquals(AsrModel.TINY, AsrModel.fromName("unknown"))
    }
}
