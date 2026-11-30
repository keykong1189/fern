package com.vidlingo.feature.asr

import com.vidlingo.core.task.TaskPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AsrTaskProgressMapperTest {
    @Test
    fun `null progress stays hidden`() {
        assertNull(AsrTaskProgressMapper.map(null))
    }

    @Test
    fun `running progress is visible and cancelable badge data`() {
        val mapped = AsrTaskProgressMapper.map(AsrProgress(38, "语音识别", true))!!

        assertEquals(TaskPhase.RUNNING, mapped.phase)
        assertEquals(38, mapped.percent)
        assertEquals("语音识别", mapped.label)
        assertEquals(true, mapped.isVisible)
    }

    @Test
    fun `cancelled work hides the badge`() {
        val mapped = AsrTaskProgressMapper.map(AsrProgress(100, "已取消", false, cancelled = true))!!

        assertEquals(TaskPhase.IDLE, mapped.phase)
        assertEquals(false, mapped.isVisible)
    }

    @Test
    fun `failed completion maps to failed phase`() {
        val mapped = AsrTaskProgressMapper.map(AsrProgress(100, "生成失败", false, done = true, failed = true))!!

        assertEquals(TaskPhase.FAILED, mapped.phase)
        assertEquals(false, mapped.isVisible)
    }
}
