package com.vidlingo.feature.asr

/**
 * Whisper CPU 线程策略：旧实现固定 4 线程，8 核设备上浪费一半算力。
 * 取实际核心数但封顶 8，避免大核手机因线程切换反变慢。
 */
object AsrSpeedPolicy {
    const val MIN_THREADS = 2
    const val MAX_THREADS = 8

    fun threads(cores: Int = Runtime.getRuntime().availableProcessors()): Int =
        cores.coerceIn(MIN_THREADS, MAX_THREADS)
}
