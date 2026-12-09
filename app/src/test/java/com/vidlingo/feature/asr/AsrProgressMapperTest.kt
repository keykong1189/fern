package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrProgressMapperTest {
    @Test
    fun `recognize percent advances across 10 to 50 range`() {
        assertEquals(10, AsrProgressMapper.recognizePercent(0L, 5_820_000L))       // 97min 起点
        assertEquals(20, AsrProgressMapper.recognizePercent(1_455_000L, 5_820_000L)) // 1/4
        assertEquals(30, AsrProgressMapper.recognizePercent(2_910_000L, 5_820_000L)) // 1/2
        assertEquals(40, AsrProgressMapper.recognizePercent(4_365_000L, 5_820_000L)) // 3/4
        assertEquals(50, AsrProgressMapper.recognizePercent(5_820_000L, 5_820_000L)) // 完成
    }

    @Test
    fun `recognize percent clamps out of range inputs`() {
        assertEquals(10, AsrProgressMapper.recognizePercent(0L, 0L))          // 零总时长
        assertEquals(10, AsrProgressMapper.recognizePercent(-100L, 1000L))    // 负 done
        assertEquals(50, AsrProgressMapper.recognizePercent(2000L, 1000L))    // 超总时长
    }

    @Test
    fun `diarization percent advances across 5 to 10 range`() {
        assertEquals(5, AsrProgressMapper.diarizationPercent(0L, 30_000L))
        assertEquals(6, AsrProgressMapper.diarizationPercent(10_000L, 30_000L))
        assertEquals(8, AsrProgressMapper.diarizationPercent(20_000L, 30_000L))
        assertEquals(10, AsrProgressMapper.diarizationPercent(30_000L, 30_000L))
        assertEquals(5, AsrProgressMapper.diarizationPercent(1L, 0L))
    }

    @Test
    fun `running keeps progress visible`() {
        val p = AsrProgressMapper.map(AsrWorkSnapshot(AsrPhase.RUNNING, 42, "语音识别"))
        assertTrue(p.running)
        assertFalse(p.done)
        assertEquals(42, p.percent)
        assertEquals("语音识别", p.stage)
    }

    @Test
    fun `success exposes cue count and done state`() {
        val p = AsrProgressMapper.map(AsrWorkSnapshot(AsrPhase.SUCCEEDED, 100, "完成", cueCount = 12))
        assertTrue(p.done)
        assertFalse(p.failed)
        assertEquals(12, p.cueCount)
        assertTrue(p.stage.contains("12"))
    }

    @Test
    fun `success with zero cues tells user to retry`() {
        val p = AsrProgressMapper.map(AsrWorkSnapshot(AsrPhase.SUCCEEDED, 100, "完成", cueCount = 0))
        assertTrue(p.done)
        assertEquals(0, p.cueCount)
        assertTrue(p.stage.contains("重新生成"))
    }

    @Test
    fun `cancelled is retryable instead of terminal`() {
        val p = AsrProgressMapper.map(AsrWorkSnapshot(AsrPhase.CANCELLED, 100, "已取消"))
        assertTrue(p.cancelled)
        assertFalse(p.done)
        assertTrue(p.stage.contains("重新生成"))
    }

    @Test
    fun `failure is terminal and visible`() {
        val p = AsrProgressMapper.map(AsrWorkSnapshot(AsrPhase.FAILED, 0, "生成失败"))
        assertTrue(p.done)
        assertTrue(p.failed)
        assertTrue(p.stage.contains("重新生成"))
    }

    @Test
    fun `failure keeps worker specific reason`() {
        val p = AsrProgressMapper.map(AsrWorkSnapshot(AsrPhase.FAILED, 100, "未识别到有效语音"))
        assertTrue(p.failed)
        assertTrue(p.stage.contains("未识别到有效语音"))
        assertTrue(p.stage.contains("重新生成"))
    }

    @Test
    fun `failure with generic stage falls back`() {
        val p = AsrProgressMapper.map(AsrWorkSnapshot(AsrPhase.FAILED, 100, "准备中"))
        assertTrue(p.stage.contains("生成失败"))
    }
}
