package com.vidlingo.feature.asr

import com.vidlingo.core.network.JsonConverterFactory
import org.json.JSONObject

object AsrTranslationJson {
    fun systemPrompt(): String = "你是翻译助手。把输入的英文句子逐句翻译成中文。" +
        "只输出 JSON：{\"translations\":[\"中文1\",\"中文2\"]}。" +
        "数组数量必须与输入数量一致，顺序一致，不要多余文字。"

    fun parse(raw: String, expected: Int): List<String> {
        if (expected <= 0) return emptyList()
        val array = runCatching {
            JSONObject(JsonConverterFactory.extractJsonObject(raw)).optJSONArray("translations")
        }.getOrNull() ?: return List(expected) { "" }
        return (0 until expected).map { index ->
            runCatching { array.optString(index, "") }.getOrDefault("")
        }
    }
}
