package com.vidlingo.feature.asr

/**
 * 长任务进度上报节流。
 *
 * 背景：音频解码/翻译的进度回调可达每 150ms 一次。若每次回调都 setProgress +
 * setForeground，WorkManager 会高频写库、系统通知反复重绘，界面还可能因 WorkInfo
 * Flow 频繁更新而反复重排缩略图——实测拖慢整条管线。
 *
 * 策略：
 * - 阶段（decode / model / recognize / snap / translate / terminal）切换时立即上报；
 * - 终态（percent>=100）立即上报，保证完成/失败文案不被节流吞掉；
 * - 其余最多每 [minIntervalMs] 上报一次，既保持"活着"的可见性，又避免刷屏。
 */
class AsrForegroundThrottle(
    private val minIntervalMs: Long = DEFAULT_MIN_INTERVAL_MS,
) {
    private var lastEmitMs: Long? = null
    private var lastPhase: String? = null

    /**
     * 返回 true 表示本次应当上报；内部状态仅在返回 true 时更新。
     * [nowMs] 必须来自单调时钟（SystemClock.elapsedRealtime）。
     */
    fun accept(percent: Int, stage: String, nowMs: Long): Boolean {
        val phase = phaseOf(percent, stage)
        val last = lastEmitMs
        val emit = last == null ||
            phase != lastPhase ||
            percent >= 100 ||
            nowMs - last >= minIntervalMs
        if (emit) {
            lastEmitMs = nowMs
            lastPhase = phase
        }
        return emit
    }

    companion object {
        const val DEFAULT_MIN_INTERVAL_MS = 3_000L

        /** 阶段判定只取文案关键语义，忽略"第 N 段""N%"等高频变化细节。 */
        fun phaseOf(percent: Int, stage: String): String = when {
            stage.startsWith("解码音频") -> "decode"
            stage.contains("说话人") -> "diarization"
            stage.contains("识别") -> "recognize"
            stage.contains("校准") -> "snap"
            stage.contains("翻译") -> "translate"
            stage.contains("模型") -> "model"
            percent >= 100 -> "terminal"
            else -> "other"
        }
    }
}
