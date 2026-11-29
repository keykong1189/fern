package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.model.BboxCodec
import com.vidlingo.core.model.NormalizedBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HardCueMergerTest {
    @Test
    fun `adjacent same text merges and bbox takes union`() {
        val samples = listOf(
            OcrSample(0L, "hello", NormalizedBox(0.1f, 0.1f, 0.2f, 0.1f)),
            OcrSample(500L, "HELLO ", NormalizedBox(0.2f, 0.1f, 0.1f, 0.1f)),
        )
        val merged = HardCueMerger.merge(samples)

        assertEquals(1, merged.size)
        assertEquals("hello", merged[0].text)
        assertEquals(0L, merged[0].startMs)
        assertEquals(1_000L, merged[0].endMs)
        assertEquals(0.1f, merged[0].box.x, 0.0001f)
        assertEquals(0.2f, merged[0].box.w, 0.0001f)
    }

    @Test
    fun `same text after a large gap stays separate`() {
        val samples = listOf(
            OcrSample(0L, "hello", NormalizedBox(0.1f, 0.1f, 0.2f, 0.1f)),
            OcrSample(2_000L, "hello", NormalizedBox(0.4f, 0.1f, 0.2f, 0.1f)),
        )
        assertEquals(2, HardCueMerger.merge(samples).size)
    }

    @Test
    fun `text normalization collapses case and whitespace`() {
        assertEquals("hello world", HardCueMerger.normalizeText("  Hello   WORLD  "))
        assertEquals("", HardCueMerger.normalizeText("   "))
    }

    @Test
    fun `bbox codec round trips and rejects invalid input`() {
        val box = BboxCodec.clamp(NormalizedBox(-0.2f, 0.3f, 0.9f, 0.2f))
        val decoded = BboxCodec.decode(BboxCodec.encode(box))
        assertEquals(0f, decoded!!.x, 0.0001f)
        assertEquals(0.7f, decoded.w, 0.0001f)
        assertNull(BboxCodec.decode("bad"))
    }
}
