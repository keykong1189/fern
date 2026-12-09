package com.vidlingo.core.diarization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class FbankTest {
    @Test
    fun `tilePad repeats cyclically to 80240`() {
        val fb = Fbank()
        val padded = fb.tilePad80240(floatArrayOf(1f, 2f, 3f))
        assertEquals(80240, padded.size)
        assertEquals(1f, padded[0], 0f)
        assertEquals(2f, padded[1], 0f)
        assertEquals(3f, padded[2], 0f)
        assertEquals(1f, padded[3], 0f)
        assertEquals(0f, fb.tilePad80240(floatArrayOf())[0], 0f)
    }

    @Test
    fun `compute 80240 samples yields exactly 500 frames of 80 bins`() {
        val fb = Fbank()
        val samples = FloatArray(80240) { 0.1f * sin(it / 40.0).toFloat() }
        val out = fb.compute(samples)
        assertEquals(500, out.size)
        assertEquals(500, fb.frameCountFor80240)
        out.forEach { assertEquals(80, it.size) }
    }

    @Test
    fun `silence gives uniform finite log floor values`() {
        val fb = Fbank()
        val out = fb.compute(FloatArray(80240))
        assertTrue(out.all { frame -> frame.all { abs(it - (-23.025851f)) < 1e-3f } })
    }

    @Test
    fun `cmn removes per-bin mean`() {
        val fb = Fbank()
        val frames = Array(10) { FloatArray(80) { it.toFloat() } }
        fb.cmn(frames)
        val col0 = frames.sumOf { it[0].toDouble() }
        assertEquals(0.0, col0, 1e-4)
    }

    @Test
    fun `sine wave has energy concentrated in one mel region above floor`() {
        val fb = Fbank()
        // 1000 Hz sine, amplitude 0.5
        val samples = FloatArray(80240) { (0.5 * sin(2.0 * Math.PI * 1000 * it / 16000)).toFloat() }
        val out = fb.compute(samples)
        val frame = out[200]
        val max = frame.maxOrNull()!!
        assertTrue("max=$max should be above log floor", max > -20f)
        val peakIdx = frame.indices.maxByOrNull { frame[it] }!!
        assertTrue("peak bin=$peakIdx should be in mid band", peakIdx in 8..55)
    }
}
