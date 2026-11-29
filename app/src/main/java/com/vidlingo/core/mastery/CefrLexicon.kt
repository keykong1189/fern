package com.vidlingo.core.mastery

import android.content.Context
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

    private val irregular = mapOf(
        "went" to "go", "gone" to "go", "was" to "be", "were" to "be", "been" to "be",
        "had" to "have", "did" to "do", "said" to "say", "took" to "take", "made" to "make",
        "came" to "come", "got" to "get", "left" to "leave", "felt" to "feel", "kept" to "keep",
        "bought" to "buy", "brought" to "bring", "men" to "man", "women" to "woman",
        "children" to "child", "feet" to "foot", "teeth" to "tooth", "better" to "good",
        "best" to "good", "worse" to "bad", "their" to "they", "them" to "they",
        "observed" to "observe", "distant" to "distance", "preserved" to "preserve",
        "debated" to "debate", "reluctantly" to "reluctant", "abandoned" to "abandon",
        "mysterious" to "mystery", "memorized" to "memorize", "flourished" to "flourish",
        "neglected" to "neglect", "examined" to "examine", "cultivated" to "cultivate",
        "unfamiliar" to "familiar", "crops" to "crop", "farmers" to "farmer",
        "wildflowers" to "wildflower", "pathway" to "path",
    )

    /** 归一化后的查表；未收录返回 null。 */
    fun levelOf(word: String): CefrLevel? {
        val w = word.lowercase().trim().trim('\'', '"')
        levels[w]?.let { return it }
        irregular[w]?.let { levels[it]?.let { l -> return l } } ?: run {
            // irregular 命中但词根未收录时继续走规则
        }
        val candidates = mutableListOf<String>()
        if (w.endsWith("ies") && w.length > 4) candidates += w.dropLast(3) + "y"
        if (w.endsWith("es") && w.length > 3) candidates += w.dropLast(2)
        if (w.endsWith("s") && !w.endsWith("ss") && w.length > 2) candidates += w.dropLast(1)
        if (w.endsWith("ed") && w.length > 3) {
            candidates += w.dropLast(2)
            candidates += w.dropLast(1) // observed -> observe
        }
        if (w.endsWith("ing") && w.length > 4) {
            candidates += w.dropLast(3)
            candidates += w.dropLast(3) + "e"
        }
        if (w.endsWith("ly") && w.length > 3) candidates += w.dropLast(2)
        return candidates.firstNotNullOfOrNull { levels[it] }
    }

    /** 超出用户当前水平 → 需要高亮。 */
    fun aboveLevel(word: String, userLevel: CefrLevel): Boolean =
        (levelOf(word)?.rank ?: 0) > userLevel.rank

    fun size(): Int = levels.size
}
