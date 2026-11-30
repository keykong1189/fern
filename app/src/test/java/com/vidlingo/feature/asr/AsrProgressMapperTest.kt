package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrProgressMapperTest {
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
    fun `success with zero cues points user to hard subtitle ocr`() {
        val p = AsrProgressMapper.map(AsrWorkSnapshot(AsrPhase.SUCCEEDED, 100, "完成", cueCount = 0))
        assertTrue(p.done)
        assertEquals(0, p.cueCount)
        assertTrue(p.stage.contains("识别画面字幕"))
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
    }
}
