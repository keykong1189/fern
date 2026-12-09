package com.vidlingo.feature.asr

enum class AsrWorkPhase { PENDING, RUNNING, SUCCEEDED, FAILED, CANCELLED }

/** WorkManager 同一 unique work 的历史记录；generation 越大越新。 */
data class AsrWorkCandidate(
    val phase: AsrWorkPhase,
    val generation: Int = 0,
    val cueCount: Int = 0,
    /** 失败原因从 outputData 透传，progress 在快速失败时可能来不及保存。 */
    val failureReason: String? = null,
)

/**
 * 同名 Work 用 REPLACE 重排后，旧记录（CANCELLED / SUCCEEDED / FAILED）仍留在列表里。
 * 先比 unique work generation，再比阶段优先级：
 * - 旧 CANCELLED 不能盖掉新排队/运行任务（「一点识别就自动取消」）；
 * - 旧的 SUCCEEDED(0 句) 也不能盖掉新 FAILED（「识别到 3/4 后显示未识别到语音」）。
 */
object AsrWorkSelectionPolicy {
    fun rank(phase: AsrWorkPhase): Int = when (phase) {
        AsrWorkPhase.RUNNING -> 5
        AsrWorkPhase.PENDING -> 4
        AsrWorkPhase.SUCCEEDED, AsrWorkPhase.FAILED -> 3
        AsrWorkPhase.CANCELLED -> 1
    }

    fun preferred(candidates: List<AsrWorkCandidate>): AsrWorkCandidate? =
        candidates.maxWithOrNull(
            compareBy<AsrWorkCandidate> { it.generation }
                .thenBy { rank(it.phase) }
                .thenBy { it.cueCount },
        )

    fun preferred(phases: List<AsrWorkPhase>): AsrWorkPhase? =
        preferred(phases.map { AsrWorkCandidate(it) })?.phase
}
