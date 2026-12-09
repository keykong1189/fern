package com.vidlingo.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PcmCachePolicyTest {
    private fun key(
        uri: String = "content://media/1",
        size: Long = 1_000L,
        modified: Long = 123L,
        start: Long = 0L,
        end: Long = 60_000L,
        rate: Int = 16_000,
    ) = PcmCachePolicy.keyFor(uri, size, modified, start, end, rate)

    @Test
    fun `key is stable and distinguishes source and decode params`() {
        assertEquals(key(), key())
        assertNotEquals(key(), key(uri = "content://media/2"))
        assertNotEquals(key(), key(size = 1_001L))
        assertNotEquals(key(), key(modified = 124L))
        assertNotEquals(key(), key(start = 1_000L))
        assertNotEquals(key(), key(end = 61_000L))
        assertNotEquals(key(), key(rate = 48_000))
    }

    @Test
    fun `usable allows AAC frame boundary tolerance but rejects wrong file`() {
        val dir = File(System.getProperty("java.io.tmpdir"), "pcm-cache-policy-test")
        dir.mkdirs()
        val file = File(dir, "one.raw")
        file.writeBytes(ByteArray(16))
        try {
            assertTrue(PcmCachePolicy.isUsable(file, 16L))
            assertTrue(PcmCachePolicy.isUsable(file, 16L + PcmCachePolicy.BYTE_TOLERANCE))
            assertFalse(PcmCachePolicy.isUsable(file, 17L + PcmCachePolicy.BYTE_TOLERANCE))
            assertFalse(PcmCachePolicy.isUsable(File(dir, "missing.raw"), 16L))
        } finally {
            file.delete()
        }
    }

    @Test
    fun `evict removes oldest entries but never the current key`() {
        val dir = File(System.getProperty("java.io.tmpdir"), "pcm-cache-evict-test")
        dir.mkdirs()
        dir.listFiles()?.forEach { it.delete() }
        val keep = key(uri = "keep")
        val old = key(uri = "old")
        val newer = key(uri = "newer")
        fun put(name: String, size: Int, lastModified: Long): File {
            val f = File(dir, name)
            f.writeBytes(ByteArray(size))
            f.setLastModified(lastModified)
            return f
        }
        val keepFile = put(PcmCachePolicy.pcmFileName(keep), 6, 3_000L)
        val oldFile = put(PcmCachePolicy.pcmFileName(old), 4, 1_000L)
        val newerFile = put(PcmCachePolicy.pcmFileName(newer), 6, 2_000L)

        val freed = PcmCachePolicy.evict(dir, maxBytes = 12L, keepKey = keep)

        assertEquals(4L, freed)
        assertTrue(keepFile.exists())
        assertFalse(oldFile.exists())
        assertTrue(newerFile.exists())
        dir.listFiles()?.forEach { it.delete() }
    }
}
