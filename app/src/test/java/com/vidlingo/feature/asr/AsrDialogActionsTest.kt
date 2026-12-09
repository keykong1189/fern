package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrDialogActionsTest {
    @Test
    fun `failure offers retry and hard subtitle fallback`() {
        val progress = AsrProgress(100, "生成失败，可重新生成", false, done = true, failed = true)
        assertEquals(AsrDialogAction.RETRY, AsrDialogActions.primary(progress))
        assertEquals(AsrDialogAction.HARD_OCR, AsrDialogActions.secondary(progress))
    }

    @Test
    fun `zero cue success offers retry and hard subtitle fallback`() {
        val progress = AsrProgress(100, "未识别到语音，可重新生成", false, done = true)
        assertEquals(AsrDialogAction.RETRY, AsrDialogActions.primary(progress))
        assertEquals(AsrDialogAction.HARD_OCR, AsrDialogActions.secondary(progress))
    }

    @Test
    fun `success with cues keeps view subtitles primary and adds retry secondary`() {
        val progress = AsrProgress(100, "已生成 8 句字幕", false, done = true, cueCount = 8)
        assertEquals(AsrDialogAction.VIEW_SUBTITLES, AsrDialogActions.primary(progress))
        // 用户删掉旧字幕后必须能重跑，否则「查看字幕」是死循环。
        assertEquals(AsrDialogAction.RETRY, AsrDialogActions.secondary(progress))
    }

    @Test
    fun `running disables primary and cancelled retries`() {
        assertEquals(
            AsrDialogAction.NONE,
            AsrDialogActions.primary(AsrProgress(50, "语音识别", true)),
        )
        val cancelled = AsrProgress(100, "已取消", false, cancelled = true)
        assertEquals(AsrDialogAction.RETRY, AsrDialogActions.primary(cancelled))
        assertEquals(AsrDialogAction.HARD_OCR, AsrDialogActions.secondary(cancelled))
    }

    @Test
    fun `failure text shows the concrete reason instead of a generic message`() {
        val text = AsrDialogText.failure("未识别到有效语音，可重新生成")
        assertEquals(
            true,
            text.contains("未识别到有效语音"),
        )
        assertEquals(true, text.contains("重新生成"))
    }

    @Test
    fun `blank failure reason falls back to generic text`() {
        val text = AsrDialogText.failure("")
        assertEquals(true, text.contains("生成失败，可重新生成"))
    }

    @Test
    fun `missing translation key warns that only English is generated`() {
        val text = AsrDialogText.translationHint(false)!!
        assertEquals(true, text.contains("英文字幕"))
        assertEquals(true, text.contains("翻译"))
    }

    @Test
    fun `no translation hint when key is configured`() {
        assertEquals(null, AsrDialogText.translationHint(true))
    }
}
