package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AsrAudioPolicyTest {
    @Test
    fun `silence is skipped`() {
        assertTrue(AsrAudioPolicy.shouldSkip(ByteArray(3_200)))
    }

    @Test
    fun `quiet speech is not skipped`() {
        val pcm = ByteArray(3_200)
        for (i in pcm.indices step 2) {
            val value = (sin(i * 0.05) * 4_000).toInt().toShort()
            pcm[i] = value.toByte()
            pcm[i + 1] = (value.toInt() shr 8).toByte()
        }
        assertFalse(AsrAudioPolicy.shouldSkip(pcm))
    }

    @Test
    fun `chunk with speech in one window is not skipped anymore`() {
        // 30s 块：整体几乎静音，只有 8-13s 一段低声对话。
        // 旧整块判定会跳过（实测导致 0:28-0:54 大段空白），子窗判定必须保留。
        val pcm = ByteArray(30_000 * 32) // 30s @16kHz mono
        for (i in 8_000 * 32 until 13_000 * 32 step 2) {
            val value = (sin(i * 0.05) * 4_000).toInt().toShort()
            pcm[i] = value.toByte()
            pcm[i + 1] = (value.toInt() shr 8).toByte()
        }
        assertFalse(AsrAudioPolicy.shouldSkip(pcm))
    }

    @Test
    fun `fully silent chunk is still skipped`() {
        assertTrue(AsrAudioPolicy.shouldSkip(ByteArray(30_000 * 32)))
    }

    private fun withSpeech(fromMs: Long, toMs: Long, totalMs: Long = 30_000L): ByteArray {
        val pcm = ByteArray((totalMs * 32L).toInt())
        for (i in (fromMs * 32L).toInt() until (toMs * 32L).toInt() step 2) {
            val value = (sin(i * 0.05) * 4_000).toInt().toShort()
            pcm[i] = value.toByte()
            pcm[i + 1] = (value.toInt() shr 8).toByte()
        }
        return pcm
    }

    @Test
    fun `speechRange trims long leading and trailing silence with padding`() {
        val range = AsrAudioPolicy.speechRange(withSpeech(fromMs = 10_000, toMs = 20_000))!!
        // 首个发声窗 10s、末窗 20s，两侧各扩 1s。
        assertEquals(9_000L * 32, range.startByte.toLong())
        assertEquals(21_000L * 32, range.endByte.toLong())
        assertEquals(12_000L * 32, range.endByte.toLong() - range.startByte)
    }

    @Test
    fun `speechRange clamps padding at chunk edges`() {
        val head = AsrAudioPolicy.speechRange(withSpeech(fromMs = 0, toMs = 5_000))!!
        assertEquals(0, head.startByte)
        assertEquals(6_000L * 32, head.endByte.toLong())
        val tail = AsrAudioPolicy.speechRange(withSpeech(fromMs = 25_000, toMs = 30_000))!!
        assertEquals(24_000L * 32, tail.startByte.toLong())
        assertEquals(30_000 * 32, tail.endByte)
    }

    @Test
    fun `speechRange returns full range when speech spans whole chunk`() {
        val range = AsrAudioPolicy.speechRange(withSpeech(fromMs = 0, toMs = 30_000))!!
        assertEquals(0, range.startByte)
        assertEquals(30_000 * 32, range.endByte)
    }

    @Test
    fun `speechRange is null for fully silent chunk`() {
        assertNull(AsrAudioPolicy.speechRange(ByteArray(30_000 * 32)))
    }

    @Test
    fun `silenceSpans finds leading and trailing pauses on global timeline`() {
        val spans = AsrAudioPolicy.silenceSpans(
            withSpeech(fromMs = 2_000, toMs = 4_000, totalMs = 6_000),
        )
        assertEquals(2, spans.size)
        assertEquals(0L, spans[0].startMs)
        assertEquals(2_000L, spans[0].endMs)
        assertEquals(4_000L, spans[1].startMs)
        assertEquals(6_000L, spans[1].endMs)
    }

    @Test
    fun `silenceSpans is empty when speech fills whole audio`() {
        assertTrue(AsrAudioPolicy.silenceSpans(withSpeech(0, 6_000, 6_000)).isEmpty())
    }

    @Test
    fun `fully silent audio is one pause spanning whole timeline`() {
        val spans = AsrAudioPolicy.silenceSpans(ByteArray(6_000 * 32))
        assertEquals(1, spans.size)
        assertEquals(0L, spans[0].startMs)
        assertEquals(6_000L, spans[0].endMs)
    }

    @Test
    fun `streaming silence scanner matches one-shot scan across chunk boundaries`() {
        val pcm = withSpeech(fromMs = 1_500, toMs = 3_500, totalMs = 5_000)
        val expected = AsrAudioPolicy.silenceSpans(pcm)
        val scanner = AsrAudioPolicy.SilenceScanner()
        var offset = 0
        while (offset < pcm.size) {
            val end = minOf(offset + 1_500, pcm.size)
            scanner.accept(pcm.copyOfRange(offset, end))
            offset = end
        }

        assertEquals(expected, scanner.finish())
    }
}
