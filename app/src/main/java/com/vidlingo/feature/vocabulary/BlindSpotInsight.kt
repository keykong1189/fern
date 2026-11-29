package com.vidlingo.feature.vocabulary

/** 把 confusionType 翻译成学习者能看懂的洞察文案；纯函数，便于单测。 */
object BlindSpotInsight {
    fun label(type: String): String = when (type) {
        "TH_S" -> "th 音"
        "V_W" -> "v/w"
        "HOMOPHONE" -> "同音词"
        "TION_SHUN" -> "-tion"
        "SION_ZHUN" -> "-sion"
        "CONNECTED_SPEECH" -> "连读弱读"
        else -> type
    }

    fun headline(top: BlindSpotAggregate?): String {
        if (top == null) return "还没有听力盲区记录"
        val percent = (top.percent * 100).toInt()
        return "你最常听错的是 ${label(top.type)}（占比 $percent%）"
    }

    fun example(wrong: String, correct: String): String = "$wrong → $correct"
}
