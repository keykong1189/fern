package com.vidlingo.app.debug

/** debug-only 测试面板的纯策略：模型清单、测试项、进度换算。无 Android 依赖，便于单测。 */
object AsrLabPolicy {
    data class ModelUi(
        val id: String,
        val label: String,
        val sizeMb: Int,
        val bundled: Boolean,
        val note: String,
    )

    data class TestItemUi(
        val id: String,
        val label: String,
        val note: String,
    )

    val STAGES = listOf("解码", "分块", "模型加载", "识别", "边界对齐", "写库", "对照")

    val MODELS = listOf(
        ModelUi("moonshine-base", "Moonshine Base", 141, true, "随包内置 · 当前基线"),
        ModelUi("parakeet-v2-int8", "Parakeet v2 int8", 630, false, "英文专用 · 需下载"),
        ModelUi("parakeet-v3-int8", "Parakeet v3 int8", 680, false, "25 语言 · 需下载"),
        ModelUi("qwen3-asr-0.6b", "Qwen3-ASR 0.6B", 782, false, "含 ForcedAligner · 需下载"),
    )

    val TEST_ITEMS = listOf(
        TestItemUi("accuracy40", "40 点对照", "人工转录真值 · 同口径"),
        TestItemUi("full1413", "全片逐句", "1413 句画面字幕真值"),
        TestItemUi("benchmark", "裸模型 benchmark", "纯 PCM · 速度/RTF"),
        TestItemUi("drift", "时间轴漂移", "按分钟偏移 · 对照 bench"),
        TestItemUi("stability", "稳定性长跑", "0 失败块 / 0 崩溃"),
    )

    /** 版本对照：v2 与 v3 都跑同一套测试，结束后选优者接入，另一个不进 release。 */
    val A_B_PAIRS = listOf("parakeet-v2-int8" to "parakeet-v3-int8")

    fun stageIndex(percent: Int): Int =
        ((percent.coerceIn(0, 100) * STAGES.size) / 101).coerceIn(0, STAGES.lastIndex)

    fun etaMs(elapsedMs: Long, done: Int, total: Int): Long {
        if (done <= 0 || total <= 0 || elapsedMs <= 0L) return 0L
        if (done >= total) return 0L
        val perUnit = elapsedMs.toDouble() / done
        return (perUnit * (total - done)).toLong()
    }

    fun rtf(audioMs: Long, wallMs: Long): Float =
        if (wallMs <= 0L) 0f else audioMs.toFloat() / wallMs.toFloat()
}
