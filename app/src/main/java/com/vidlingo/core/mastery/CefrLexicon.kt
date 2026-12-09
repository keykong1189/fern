package com.vidlingo.core.mastery

import android.content.Context
import com.vidlingo.core.text.EnglishTokenizer
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

enum class CefrLevel(val rank: Int) {
    A1(1), A2(2), B1(3), B2(4), C1(5), C2(6);

    companion object {
        fun from(value: String): CefrLevel? = entries.firstOrNull { it.name == value.uppercase() }
    }
}

/**
 * CEFR 词表来源（Asset JSON 文件头注释）：
 * - Word Atlas contributors, https://github.com/designfuchen/word-atlas
 *   data/word-atlas.json，CC BY 4.0（词 → CEFR 等级）。
 * - 功能词（the/be/to 等词表未收录）由本项目内置 CEFR_BASIC / HIGH_FREQUENCY 补齐。
 * asset 内 `_source` / `_license` 字段亦记录上述来源。
 *
 * 词形归一化：复数去 s / ies→y、过去式去 ed、进行去 ing、常见不规则词映射。
 */
@Singleton
class CefrLexicon @Inject constructor(@ApplicationContext context: Context) {

    private val levels: Map<String, CefrLevel> = run {
        val json = JSONObject(context.assets.open("cefr_levels.json").bufferedReader().use { it.readText() })
        val root = json.getJSONObject("levels")
        buildMap {
            for (key in root.keys()) CefrLevel.from(root.getString(key))?.let { put(key.lowercase(), it) }
        }
    }

    /**
     * 归一化后的查表；未收录返回 null。
     * 词形规则统一由 EnglishTokenizer.candidates 提供（缩写展开 / 双写辅音 / 不规则 / 派生词），
     * 避免和内置词典各自维护一套规则导致覆盖不一致。
     */
    fun levelOf(word: String): CefrLevel? =
        EnglishTokenizer.candidates(word).firstNotNullOfOrNull { levels[it] }

    /** 超出用户当前水平 → 需要高亮。 */
    fun aboveLevel(word: String, userLevel: CefrLevel): Boolean =
        (levelOf(word)?.rank ?: 0) > userLevel.rank

    fun size(): Int = levels.size
}
