package com.vidlingo.feature.asr

/**
 * ASR 模型下载的阶段判定（纯逻辑，UI 文案与超时重试都依赖它）。
 * v3.1 P0：区分「连接中 / 下载中 x% / 失败」，并提供卡死超时判定。
 */
enum class AsrDownloadPhase {
    IDLE,        // 未开始
    CONNECTING,  // 已请求，等待服务器响应（进度 0% 且尚未拿到总大小）
    DOWNLOADING, // 有总大小，正在下载
    SUCCESS,     // 下载完成
    FAILED,      // 明确失败（网络错误 / 服务器错误）
    TIMED_OUT,   // 长时间无进展卡死
    PAUSED,      // 系统暂停（等待网络/充电）
    ;

    val isTerminal: Boolean get() = this in setOf(SUCCESS, FAILED, TIMED_OUT)
}

data class AsrDownloadSnapshot(
    val phase: AsrDownloadPhase,
    val progress: Int,
    val errorReason: String? = null,
)

/** 供 UI 展示的稳定文案，杜绝内部枚举名泄漏。 */
fun AsrDownloadPhase.displayLabel(reason: String? = null): String = when (this) {
    AsrDownloadPhase.IDLE -> "未下载"
    AsrDownloadPhase.CONNECTING -> "连接中…"
    AsrDownloadPhase.DOWNLOADING -> "下载中"
    AsrDownloadPhase.SUCCESS -> "已下载"
    AsrDownloadPhase.PAUSED -> "已暂停"
    AsrDownloadPhase.FAILED -> "下载失败${reason?.let { "：$it" } ?: ""}"
    AsrDownloadPhase.TIMED_OUT -> "下载超时${reason?.let { "：$it" } ?: ""}"
}

object AsrDownloadPolicy {
    /** 连接中超过 20 秒仍拿不到任何字节 -> 判定卡死；下载中超过 60 秒无进展同样超时。 */
    const val CONNECT_TIMEOUT_MS = 20_000L
    const val STALL_TIMEOUT_MS = 60_000L

    /**
     * @param downloaded 文件是否已落盘且非空
     * @param managerStatus DownloadManager 状态；null 表示无下载记录
     * @param soFar 已下载字节
     * @param total 总字节；<=0 表示尚未拿到（连接中）
     * @param errorReason 失败原因（可读中文）
     * @param lastChangeAtMs 上次「状态或进度发生变化」的时间戳
     * @param nowMs 当前时间
     */
    fun resolve(
        downloaded: Boolean,
        managerStatus: Int?,
        soFar: Long,
        total: Long,
        errorReason: String?,
        lastChangeAtMs: Long,
        nowMs: Long,
        pendingStatus: Int,
        runningStatus: Int,
        pausedStatus: Int,
        successStatus: Int,
        failedStatus: Int,
    ): AsrDownloadSnapshot {
        if (downloaded) return AsrDownloadSnapshot(AsrDownloadPhase.SUCCESS, 100)
        if (managerStatus == null) return AsrDownloadSnapshot(AsrDownloadPhase.IDLE, 0)
        if (managerStatus == failedStatus) {
            return AsrDownloadSnapshot(AsrDownloadPhase.FAILED, 0, errorReason ?: "网络错误")
        }
        if (managerStatus == successStatus) return AsrDownloadSnapshot(AsrDownloadPhase.SUCCESS, 100)

        val stale = nowMs - lastChangeAtMs
        if (managerStatus == pendingStatus) {
            return if (stale >= CONNECT_TIMEOUT_MS) {
                AsrDownloadSnapshot(AsrDownloadPhase.TIMED_OUT, 0, "服务器无响应，请重试")
            } else {
                AsrDownloadSnapshot(AsrDownloadPhase.CONNECTING, 0)
            }
        }
        if (managerStatus == pausedStatus) {
            return AsrDownloadSnapshot(AsrDownloadPhase.PAUSED, 0, errorReason)
        }
        if (managerStatus == runningStatus) {
            if (stale >= STALL_TIMEOUT_MS) {
                return AsrDownloadSnapshot(AsrDownloadPhase.TIMED_OUT, 0, "长时间无进展，请重试")
            }
            val percent = if (total > 0) ((soFar * 100 / total).toInt()) else 0
            return AsrDownloadSnapshot(AsrDownloadPhase.DOWNLOADING, percent.coerceIn(0, 99))
        }
        return AsrDownloadSnapshot(AsrDownloadPhase.IDLE, 0)
    }
}
