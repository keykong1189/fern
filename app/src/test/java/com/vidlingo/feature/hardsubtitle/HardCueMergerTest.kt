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
    fun `sampled frames keep adjacent cues together and use frame duration`() {
        val samples = listOf(
            OcrSample(0L, "hello", NormalizedBox(0.1f, 0.1f, 0.2f, 0.1f)),
            OcrSample(2_000L, "hello", NormalizedBox(0.1f, 0.1f, 0.2f, 0.1f)),
        )
        val merged = HardCueMerger.merge(samples, maxGapMs = 2_300L, frameDurationMs = 2_000L)

        assertEquals(1, merged.size)
        assertEquals(4_000L, merged[0].endMs)
    }

    @Test
    fun `ocr noise on same line merges into one cue`() {
        val samples = listOf(
            OcrSample(0L, "bought your favorite snacks 我买了你爱吃的零食", NormalizedBox(0.1f, 0.4f, 0.8f, 0.1f)),
            OcrSample(500L, "Ubought your favorite snacks 我买了你爱吃的零食", NormalizedBox(0.1f, 0.4f, 0.8f, 0.1f)),
            OcrSample(1_000L, "boughtf your favorite snacks 我买了你爱吃的零食", NormalizedBox(0.1f, 0.4f, 0.8f, 0.1f)),
        )
        val merged = HardCueMerger.merge(samples)
        assertEquals(1, merged.size)
        assertEquals(0L, merged[0].startMs)
        assertEquals(1_500L, merged[0].endMs)
    }

    @Test
    fun `different lines are not merged by fuzzy match`() {
        val samples = listOf(
            OcrSample(0L, "happy birthday 生日快乐", NormalizedBox(0.1f, 0.4f, 0.8f, 0.1f)),
            OcrSample(500L, "bought your favorite snacks 我买了你爱吃的零食", NormalizedBox(0.1f, 0.4f, 0.8f, 0.1f)),
        )
        assertEquals(2, HardCueMerger.merge(samples).size)
    }

    @Test
    fun `similarity is case insensitive and symmetric`() {
        org.junit.Assert.assertTrue(
            HardCueMerger.similarity(
                HardCueMerger.normalizeText("hello world"),
                HardCueMerger.normalizeText("HELLO WORLD"),
            ) > 0.99f,
        )
        assertEquals(
            HardCueMerger.similarity("bought snacks", "ubought snacks"),
            HardCueMerger.similarity("ubought snacks", "bought snacks"),
            0.0001f,
        )
    }

    @Test
    fun `noisy long duplicate lines merge into one cue`() {
        val samples = listOf(
            OcrSample(
                0L,
                "to the cutest prettiest and OCCasionally most troublesome girl! MIMNEI mewhole World MTin the whole World 世界上",
                NormalizedBox(0.1f, 0.4f, 0.8f, 0.1f),
            ),
            OcrSample(
                500L,
                "to the Gutest prettiest and hoCcasionally most troublesome girl 司hole world in the whole world 世界上",
                NormalizedBox(0.1f, 0.4f, 0.8f, 0.1f),
            ),
        )
        val merged = HardCueMerger.merge(samples)
        assertEquals(1, merged.size)
    }

    @Test
    fun `representative text avoids longest noisy duplicate`() {
        val best = HardCueMerger.pickBestText(
            listOf(
                "birthday girl gets her way today 寿星今天如愿以偿",
                "birthday girl gets her way today! 寿星今天如愿以偿",
                "birthday girl gets her way today 寿星今天如愿以偿 today today today",
            ),
        )
        assertEquals("birthday girl gets her way today 寿星今天如愿以偿", best)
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
