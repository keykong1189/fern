package com.vidlingo.feature.asr

import android.content.pm.ServiceInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class AsrForegroundNotificationTest {
    @Test
    fun `notification content combines stage and clamped percent`() {
        assertEquals("语音识别 · 42%", AsrForegroundText.content("语音识别", 42))
        assertEquals("翻译字幕 · 0%", AsrForegroundText.content("翻译字幕", -3))
        assertEquals("完成 · 100%", AsrForegroundText.content("完成", 120))
        assertEquals("解码音频 10%", AsrForegroundText.content("解码音频 10%", 0))
    }

    @Test
    fun `android 10 plus uses dataSync foreground service type`() {
        assertEquals(0, AsrForegroundServiceTypePolicy.forApi(26))
        assertEquals(0, AsrForegroundServiceTypePolicy.forApi(28))
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            AsrForegroundServiceTypePolicy.forApi(29),
        )
        assertEquals(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            AsrForegroundServiceTypePolicy.forApi(34),
        )
    }
}
