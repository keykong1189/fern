package com.vidlingo.core.asr

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

class MoonshineTranscriberTest {

    @Test
    fun pcm16Mono_durationAndSamples() {
        val dir = Files.createTempDirectory("moonshine-pcm").toFile()
        val file = File(dir, "a.pcm")
        // 1ms = 16 samples = 32 bytes; first four: 0, 16384, -16384, 32767
        val bytes = ByteArray(32).apply {
            this[0] = 0; this[1] = 0
            this[2] = 0; this[3] = 64
            this[4] = 0; this[5] = -64
            this[6] = -1; this[7] = 127
        }
        file.writeBytes(bytes)
        assertEquals(1L, Pcm16Mono.durationMs(file.length()))
        val samples = Pcm16Mono.readFloat(file, 0L, 1L)
        assertEquals(16, samples.size)
        assertEquals(0f, samples[0], 0.0001f)
        assertEquals(0.5f, samples[1], 0.0001f)
        assertEquals(-0.5f, samples[2], 0.0001f)
        assertEquals(32767f / 32768f, samples[3], 0.0001f)
        file.delete()
        dir.delete()
    }

    @Test
    fun pcm16Mono_respectsOffset() {
        val dir = Files.createTempDirectory("moonshine-pcm").toFile()
        val file = File(dir, "b.pcm")
        val pcm = ByteArray(64_000) // 2000ms
        // 第 1000ms 处写入 16384 => 0.5f
        pcm[32_000] = 0
        pcm[32_001] = 64
        file.writeBytes(pcm)
        assertEquals(2000L, Pcm16Mono.durationMs(file.length()))
        val samples = Pcm16Mono.readFloat(file, 1000L, 1L)
        assertEquals(16, samples.size)
        assertEquals(0.5f, samples[0], 0.0001f)
        file.delete()
        dir.delete()
    }

    @Test
    fun overlapDeduper_dropsRepeatedPrefix() {
        val prev = OverlapDeduper.words("I think I'm in love with you")
        assertEquals(4, OverlapDeduper.dropCount(prev, "in love with you Arthur", 1_000L))
        assertEquals(0, OverlapDeduper.dropCount(prev, "good morning Arthur", 1_000L))
        assertEquals(0, OverlapDeduper.dropCount(emptyList(), "anything", 1_000L))
    }

    @Test
    fun overlapDeduper_zeroOverlapNeverDrops() {
        val prev = OverlapDeduper.words("hello world")
        assertEquals(0, OverlapDeduper.dropCount(prev, "hello world again", 0L))
    }

    @Test
    fun modelFiles_match016AssetNames() {
        assertEquals(
            listOf("encoder_model.ort", "decoder_model_merged.ort", "tokenizer.bin"),
            MoonshineTranscriber.MODEL_FILES,
        )
        assertEquals(60_000L, MoonshineTranscriber.DEFAULT_CHUNK_MS)
        assertEquals(1_000L, MoonshineTranscriber.DEFAULT_OVERLAP_MS)
    }
}
