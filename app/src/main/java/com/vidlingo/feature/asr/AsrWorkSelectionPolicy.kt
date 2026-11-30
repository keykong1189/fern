package com.vidlingo.feature.asr

enum class AsrWorkPhase { PENDING, RUNNING, SUCCEEDED, FAILED, CANCELLED }

/**
 * 同名 Work 用 REPLACE 重排后，旧的 CANCELLED 记录仍留在列表里。
 * 不能按 WorkInfo.State.ordinal 取最大——CANCELLED 会盖掉新的排队/运行任务，
 * 表现为「一点识别就自动取消」。
 */
object AsrWorkSelectionPolicy {
    fun rank(phase: AsrWorkPhase): Int = when (phase) {
        AsrWorkPhase.RUNNING -> 5
        AsrWorkPhase.PENDING -> 4
        AsrWorkPhase.SUCCEEDED, AsrWorkPhase.FAILED -> 3
        AsrWorkPhase.CANCELLED -> 1
    }

    fun preferred(phases: List<AsrWorkPhase>): AsrWorkPhase? = phases.maxByOrNull(::rank)
}
