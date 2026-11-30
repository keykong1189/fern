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
    fun map(snapshot: AsrWorkSnapshot): AsrProgress = when (snapshot.phase) {
        AsrPhase.PENDING -> AsrProgress(0, "排队中", false)
        AsrPhase.RUNNING -> AsrProgress(snapshot.percent.coerceIn(0, 99), snapshot.stage, true)
        AsrPhase.SUCCEEDED -> if (snapshot.cueCount > 0) {
            AsrProgress(100, "已生成 ${snapshot.cueCount} 句字幕", false, done = true, cueCount = snapshot.cueCount)
        } else {
            AsrProgress(100, "未识别到语音，请用「识别画面字幕」", false, done = true, cueCount = 0)
        }
        AsrPhase.FAILED -> AsrProgress(100, "生成失败，请重试", false, done = true, failed = true)
        AsrPhase.CANCELLED -> AsrProgress(
            100,
            "已取消，可重新生成",
            false,
            done = false,
            cancelled = true,
        )
    }
}
