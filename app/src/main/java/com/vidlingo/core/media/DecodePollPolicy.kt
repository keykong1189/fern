package com.vidlingo.core.media

/**
 * MediaCodec 解码轮询策略。
 *
 * 旧实现 input/output 都用 10ms 超时：AAC 一帧 1024 samples @48kHz ≈ 21.3ms 音频，
 * 全片 1h37m 约 27.5 万帧。输出缓冲区短暂空闲时每次都等满 10ms，
 * 27.5 万 × 10ms ≈ 46min 纯等待 —— 这是真机解码 106min（0.92x 实时）的主因。
 *
 * 降到 1ms 后理论等待 <5min；连续空轮询时 yield 让出 CPU，避免忙等烧核。
 */
object DecodePollPolicy {
    const val INPUT_TIMEOUT_US = 1_000L
    const val OUTPUT_TIMEOUT_US = 1_000L

    /** 连续多少次 input/output 都空后让出一次调度。 */
    const val IDLE_YIELD_THRESHOLD = 32

    fun shouldYield(consecutiveIdlePolls: Int): Boolean =
        consecutiveIdlePolls >= IDLE_YIELD_THRESHOLD

    /** 估算最坏等待耗时（ms），仅用于单测/文档，不参与解码逻辑。 */
    fun estimatedWaitMs(frameCount: Long, timeoutUs: Long): Long =
        frameCount * timeoutUs / 1_000L
}
