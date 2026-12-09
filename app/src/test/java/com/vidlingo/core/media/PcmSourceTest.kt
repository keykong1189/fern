package com.vidlingo.core.media

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PcmSourceTest {
    @Test
    fun `byte array source reads exact byte range`() = runBlocking {
        val bytes = ByteArray(20) { it.toByte() }
        val source = ByteArrayPcmSource(bytes, sampleRateHz = 1_000, durationMs = 10L)

        assertArrayEquals(byteArrayOf(4, 5, 6, 7, 8, 9), source.readChunk(2L, 3L))
        assertArrayEquals(byteArrayOf(18, 19), source.readChunk(9L, 5L))
        assertEquals(10L, source.durationMs)
    }

    @Test
    fun `file source reads chunk and deletes temp file on close`() = runBlocking {
        val file = File.createTempFile("vidlingo_pcm_test", ".raw")
        val bytes = ByteArray(40) { it.toByte() }
        file.writeBytes(bytes)
        val source = FilePcmSource(file, sampleRateHz = 1_000)

        assertEquals(20L, source.durationMs)
        assertArrayEquals(byteArrayOf(10, 11, 12, 13, 14, 15), source.readChunk(5L, 3L))

        source.close()
        assertFalse(file.exists())
    }

    @Test
    fun `cached file source survives close`() = runBlocking {
        val file = File.createTempFile("vidlingo_pcm_cache_test", ".raw")
        file.writeBytes(ByteArray(40) { it.toByte() })
        val source = FilePcmSource(
            file, sampleRateHz = 1_000, deleteOnClose = false, fromCache = true,
        )

        assertTrue(source.fromCache)
        assertArrayEquals(byteArrayOf(0, 1, 2, 3), source.readChunk(0L, 2L))
        source.close()
        assertTrue(file.exists())
        runCatching { file.delete() }
        Unit
    }
}
