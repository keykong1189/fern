package com.vidlingo.feature.asr

/** WorkManager 状态 → 对话框可直接展示的进度/结果，纯逻辑便于单测。 */
enum class AsrPhase { PENDING, RUNNING, SUCCEEDED, FAILED, CANCELLED }

data class AsrWorkSnapshot(
    val phase: AsrPhase,
    val percent: Int,
    val stage: String,
    val cueCount: Int = 0,
)

object AsrProgressMapper {
    /**
     * Diarization 串行阶段独占 5→10 区间；长音频分块/聚类上报 1/3、2/3、完成，
     * 保证十几分钟的分析过程进度条持续推进，而不是卡在 5%。
     */
    fun diarizationPercent(doneMs: Long, totalMs: Long): Int {
        if (totalMs <= 0L) return 5
        val fraction = (doneMs.toFloat() / totalMs).coerceIn(0f, 1f)
        return (5 + fraction * 5).toInt().coerceIn(5, 10)
    }

    /**
     * Moonshine 分块识别进度 → 全局百分比。识别阶段独占 10→50 区间：
     * 10% 是"开始识别"，50% 是"识别完成"，逐块推进 doneMs/totalMs。
     */
    fun recognizePercent(doneMs: Long, totalMs: Long): Int {
        if (totalMs <= 0L) return 10
        val fraction = (doneMs.toFloat() / totalMs).coerceIn(0f, 1f)
        return (10 + fraction * 40).toInt().coerceIn(10, 50)
    }

    fun map(snapshot: AsrWorkSnapshot): AsrProgress = when (snapshot.phase) {
        AsrPhase.PENDING -> AsrProgress(0, "排队中", false)
        AsrPhase.RUNNING -> AsrProgress(snapshot.percent.coerceIn(0, 99), snapshot.stage, true)
        AsrPhase.SUCCEEDED -> if (snapshot.cueCount > 0) {
            AsrProgress(100, "已生成 ${snapshot.cueCount} 句字幕", false, done = true, cueCount = snapshot.cueCount)
        } else {
            AsrProgress(100, "未识别到语音，可重新生成", false, done = true, cueCount = 0)
        }
        AsrPhase.FAILED -> {
            // Worker 在失败前 setProgress 的具体原因（如「语音识别失败」/「未识别到有效语音」）
            // 必须透传到 UI，否则用户永远只知道「生成失败」，无法判断是模型、网络还是音频问题。
            val reason = snapshot.stage.takeIf { it.isNotBlank() && it != "准备中" && it != "生成失败" }
            AsrProgress(
                100,
                if (reason != null) "$reason，可重新生成" else "生成失败，可重新生成",
                false,
                done = true,
                failed = true,
            )
        }
        AsrPhase.CANCELLED -> AsrProgress(
            100,
            "已取消，可重新生成",
            false,
            done = false,
            cancelled = true,
        )
    }
}
