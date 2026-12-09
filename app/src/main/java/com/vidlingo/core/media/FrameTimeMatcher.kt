package com.vidlingo.core.media

/**
 * 顺序解码帧时间 → 目标采样点的单调匹配。
 *
 * 解码器按 PTS 递增吐帧；目标点已排序。每帧最多消费一个目标点：
 * 取目标点之前不超过 1/4 容差、之后不超过完整容差的第一个帧。
 * 这样选到的是目标之后的近邻（30fps 通常 0~33ms），与 MMR OPTION_CLOSEST
 * 的口径基本一致；旧版取 `target - 80ms` 起的帧，MuMu 实测字幕被切成 42 句
 * （MMR 34 句），判定回退。
 * 超出视频末尾的目标点不会被匹配（调用方 [unmatched] 可检查）。
 */
class FrameTimeMatcher(
    targetsMs: List<Long>,
    private val toleranceMs: Long = DEFAULT_TOLERANCE_MS,
) {
    private val targets = targetsMs.sorted().distinct()
    private var index = 0

    /** 输入帧 PTS（微秒），返回该帧匹配到的目标时间（毫秒）；无匹配返回 null。 */
    fun offer(ptsUs: Long): Long? {
        while (index < targets.size) {
            val targetUs = targets[index] * 1_000L
            if (ptsUs < targetUs - toleranceMs * 1_000L / 4L) return null
            if (ptsUs > targetUs + toleranceMs * 1_000L) {
                // 该目标点附近没有解码帧（极低帧率/解码跳帧），放弃它，继续看下一个。
                index++
                continue
            }
            return targets[index++]
        }
        return null
    }

    fun unmatched(): List<Long> = targets.drop(index)

    companion object {
        // 25fps 帧间隔约 40ms；20ms 提前 + 40ms 滞后，尽量贴近 MMR 的最近帧。
        const val DEFAULT_TOLERANCE_MS = 40L
    }
}
