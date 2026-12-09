package com.vidlingo.core.task

/**
 * 后台任务（OCR / ASR 识别）的进度模型。
 *
 * v3.1 P0：把「进度条残留」从根上解决——所有进度都必须有显式终态，
 * UI 只在 [isVisible] 为真时渲染进度浮层，且浮层是页面局部组件而非全局挂层。
 */
enum class TaskPhase {
    IDLE,       // 无任务 / 已重置：进度条必须消失
    RUNNING,    // 进行中：显示进度
    SUCCEEDED,  // 成功：短暂展示后由 UI 重置为 IDLE
    FAILED,     // 失败
    TIMED_OUT,  // 超时（30s 无进展）
    CANCELLED,  // 用户取消
    ;

    val isTerminal: Boolean
        get() = this in setOf(SUCCEEDED, FAILED, TIMED_OUT, CANCELLED)
}

data class TaskProgress(
    val phase: TaskPhase = TaskPhase.IDLE,
    val percent: Int = 0,
    val label: String = "",
) {
    /** 只有进行中才渲染进度浮层；终态与 IDLE 一律不渲染。 */
    val isVisible: Boolean get() = phase == TaskPhase.RUNNING
}

/** 纯逻辑：超时判定与状态归一，便于 JVM 单测覆盖 P0 场景。 */
object TaskProgressPolicy {
    /** 30 秒无任何进展即判定卡死。 */
    const val TIMEOUT_MS = 30_000L

    /**
     * 进度到 100% 后还要做边界精修/合并/写库，慢机型可能远超 30s。
     * 这段「收尾期」给更长的宽限期，避免把正常任务误判卡死并 cancel 掉。
     */
    const val FINALIZING_TIMEOUT_MS = 180_000L

    fun isTimedOut(nowMs: Long, lastProgressAtMs: Long, percent: Int = 0): Boolean {
        val timeout = if (percent >= 100) FINALIZING_TIMEOUT_MS else TIMEOUT_MS
        return nowMs - lastProgressAtMs >= timeout
    }

    /**
     * 把「上次进展时间是否新鲜」折算成阶段。新鲜仍在跑 -> RUNNING；陈旧 -> TIMED_OUT。
     * 调用方保证输入仅处于 RUNNING，其余终态由 mapper 直接透传。
     */
    fun runningPhase(nowMs: Long, lastProgressAtMs: Long, percent: Int = 0): TaskPhase =
        if (isTimedOut(nowMs, lastProgressAtMs, percent)) TaskPhase.TIMED_OUT else TaskPhase.RUNNING

    /** 终态与 IDLE 都归一为不可见，UI 据此强制移除进度条。 */
    fun normalize(progress: TaskProgress): TaskProgress =
        if (progress.phase == TaskPhase.RUNNING && progress.isVisible) progress
        else TaskProgress(phase = progress.phase, percent = progress.percent, label = progress.label)
}
