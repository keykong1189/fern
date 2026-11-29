package com.vidlingo.core.media

import android.graphics.Bitmap
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaExtractorPolicyTest {
    @Test
    fun `frame time is clamped to non negative`() {
        assertEquals(0L, FramePolicy.sanitizeTimeMs(-100L))
        assertEquals(1_250L, FramePolicy.sanitizeTimeMs(1_250L))
    }

    @Test
    fun `only local content file or absolute paths are accepted`() {
        assertTrue(FramePolicy.uriLooksUsable("content://media/external/1"))
        assertTrue(FramePolicy.uriLooksUsable("file:///sdcard/a.mp4"))
        assertTrue(FramePolicy.uriLooksUsable("/sdcard/a.mp4"))
        assertFalse(FramePolicy.uriLooksUsable(""))
        assertFalse(FramePolicy.uriLooksUsable("https://example.com/a.mp4"))
    }

    @Test
    fun `extractor interfaces are fakeable on JVM`() = runBlocking {
        val frames = RecordingFrameExtractor()
        val audio = RecordingAudioExtractor()
        assertEquals(null, frames.extractFrame("content://v", 500L))
        assertEquals(null, audio.extractPcm("content://v", 0L, 1_000L, 16_000))
        assertEquals("content://v" to 500L, frames.lastCall)
        assertEquals(Triple(0L, 1_000L, 16_000), audio.lastCall)
    }

    private class RecordingFrameExtractor : FrameExtractor {
        var lastCall: Pair<String, Long>? = null
        override suspend fun extractFrame(videoUri: String, timeMs: Long): Bitmap? {
            lastCall = videoUri to timeMs
            return null
        }
    }

    private class RecordingAudioExtractor : AudioExtractor {
        var lastCall: Triple<Long, Long, Int>? = null
        override suspend fun extractPcm(
            videoUri: String,
            startMs: Long,
            endMs: Long,
            sampleRateHz: Int,
        ): ByteArray? {
            lastCall = Triple(startMs, endMs, sampleRateHz)
            return null
        }
    }
}
