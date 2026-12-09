package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrForegroundThrottleTest {
    @Test
    fun `first report always emits`() {
        val throttle = AsrForegroundThrottle()
        assertTrue(throttle.accept(0, "解码音频", 1_000L))
    }

    @Test
    fun `same stage within interval is throttled`() {
        val throttle = AsrForegroundThrottle(minIntervalMs = 3_000L)
        assertTrue(throttle.accept(1, "解码音频 1%", 1_000L))
        assertFalse(throttle.accept(2, "解码音频 2%", 1_150L))
        assertFalse(throttle.accept(3, "解码音频 3%", 3_900L))
        assertTrue(throttle.accept(4, "解码音频 4%", 4_100L))
    }

    @Test
    fun `stage change emits immediately regardless of interval`() {
        val throttle = AsrForegroundThrottle(minIntervalMs = 10_000L)
        assertTrue(throttle.accept(5, "解码音频 100%", 1_000L))
        assertTrue(throttle.accept(5, "加载语音模型…", 1_100L))
        assertTrue(throttle.accept(5, "语音识别 1/195（进行中）", 1_200L))
    }

    @Test
    fun `terminal percent always emits`() {
        val throttle = AsrForegroundThrottle(minIntervalMs = 60_000L)
        assertTrue(throttle.accept(50, "翻译字幕", 1_000L))
        assertTrue(throttle.accept(100, "完成", 1_001L))
        assertTrue(throttle.accept(100, "ASR 失败", 1_002L))
    }

    @Test
    fun `phase detection ignores dynamic counters`() {
        assertEquals("decode", AsrForegroundThrottle.phaseOf(1, "解码音频 37%"))
        assertEquals("recognize", AsrForegroundThrottle.phaseOf(20, "语音识别 6/195（本段 3s）"))
        assertEquals("recognize", AsrForegroundThrottle.phaseOf(20, "语音识别 7/195（上一段耗时 3s，进行中）"))
        assertEquals("snap", AsrForegroundThrottle.phaseOf(49, "校准字幕边界…"))
        assertEquals("translate", AsrForegroundThrottle.phaseOf(60, "翻译字幕"))
        assertEquals("model", AsrForegroundThrottle.phaseOf(5, "加载语音模型…"))
        assertEquals("terminal", AsrForegroundThrottle.phaseOf(100, "完成"))
    }
}
