package com.vidlingo.feature.analysis

import com.vidlingo.core.network.JsonConverterFactory
import org.json.JSONObject
import java.security.MessageDigest

object AnalysisJson {
    fun hash(sentence: String): String {
        val digest = MessageDigest.getInstance("MD5")
            .digest(sentence.trim().lowercase().toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private const val SYSTEM_PROMPT = """你是英语教学专家。分析用户给的台词，只输出 JSON，不要多余文字。
只分析句子中真实出现的内容，不要编造。words 只挑初中级学习者可能不认识的 1-4 个。
JSON 必须严格符合以下 schema：
{"translation":"自然中文翻译","level":"B1","words":[{"word":"","pos":"","meaning":"","example":"","ipa":""}],"phrases":[{"phrase":"","meaning":"","note":""}],"grammar":[{"point":"","explain":""}],"pron":{"liaison":"连读提示","stress":"重音提示"},"note":"文化背景，可为空"}
ipa 填该词在句中读音的 IPA；不确定时填空字符串，不要编造。"""

    fun systemPrompt(): String = SYSTEM_PROMPT

    fun parseAnalysis(raw: String): AnalysisResult {
        val root = JSONObject(JsonConverterFactory.extractJsonObject(raw))
        val words = root.optJSONArray("words")
        val phrases = root.optJSONArray("phrases")
        val grammar = root.optJSONArray("grammar")
        val pron = root.optJSONObject("pron")
        return AnalysisResult(
            translation = root.optString("translation", ""),
            level = root.optString("level", "").ifBlank { "未知" },
            words = (0 until (words?.length() ?: 0)).mapNotNull { index ->
                runCatching {
                    val item = words!!.getJSONObject(index)
                    WordInfo(
                        word = item.optString("word", ""),
                        pos = item.optString("pos", ""),
                        meaning = item.optString("meaning", ""),
                        example = item.optString("example", ""),
                        ipa = item.optString("ipa", ""),
                    )
                }.getOrNull()
            },
            phrases = (0 until (phrases?.length() ?: 0)).mapNotNull { index ->
                runCatching {
                    val item = phrases!!.getJSONObject(index)
                    PhraseInfo(
                        phrase = item.optString("phrase", ""),
                        meaning = item.optString("meaning", ""),
                        note = item.optString("note", ""),
                    )
                }.getOrNull()
            },
            grammar = (0 until (grammar?.length() ?: 0)).mapNotNull { index ->
                runCatching {
                    val item = grammar!!.getJSONObject(index)
                    GrammarInfo(item.optString("point", ""), item.optString("explain", ""))
                }.getOrNull()
            },
            pron = Pronunciation(
                liaison = pron?.optString("liaison", "") ?: "",
                stress = pron?.optString("stress", "") ?: "",
            ),
            note = root.optString("note", ""),
        )
    }

    fun parseWordLookup(raw: String, fallbackWord: String): WordLookup {
        val root = JSONObject(JsonConverterFactory.extractJsonObject(raw))
        return WordLookup(
            word = root.optString("word", fallbackWord).ifBlank { fallbackWord },
            meaning = root.optString("meaning", ""),
            pos = root.optString("pos", ""),
            example = root.optString("example", ""),
            otherOccurrences = emptyList(),
        )
    }
}
