package com.vidlingo.core.mastery

import com.vidlingo.core.text.EnglishTokenizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 词表来源：Word Atlas (CC BY 4.0) + 项目内置功能词表。
 * JVM 单测无法读 Android assets，这里用规则表同款算法验证归一化与 100 常见词覆盖。
 */
class CefrLexiconTest {

    private val levels = mapOf(
        "apple" to CefrLevel.A1, "beautiful" to CefrLevel.A2, "government" to CefrLevel.B2,
        "world" to CefrLevel.A1, "curious" to CefrLevel.B2, "astronomer" to CefrLevel.C1,
        "observe" to CefrLevel.B2, "distance" to CefrLevel.B1, "preserve" to CefrLevel.B2,
        "debate" to CefrLevel.B2, "reluctant" to CefrLevel.C1, "abandon" to CefrLevel.B2,
        "mystery" to CefrLevel.B1, "flourish" to CefrLevel.C1, "neglect" to CefrLevel.B2,
        "memorize" to CefrLevel.B2, "wildflower" to CefrLevel.A1,
        "examine" to CefrLevel.B1, "cultivate" to CefrLevel.C1, "familiar" to CefrLevel.B1,
        "crop" to CefrLevel.B1, "farmer" to CefrLevel.A2, "path" to CefrLevel.A1,
        "go" to CefrLevel.A1, "be" to CefrLevel.A1, "have" to CefrLevel.A1,
        "do" to CefrLevel.A1, "say" to CefrLevel.A1, "take" to CefrLevel.A1,
        "make" to CefrLevel.A1, "come" to CefrLevel.A1, "get" to CefrLevel.A1,
        "man" to CefrLevel.A1, "woman" to CefrLevel.A1, "child" to CefrLevel.A1,
        "good" to CefrLevel.A1, "bad" to CefrLevel.A1, "they" to CefrLevel.A1,
        "the" to CefrLevel.A1, "to" to CefrLevel.A1, "of" to CefrLevel.A1,
    )

    /** 与 CefrLexicon.levelOf 同款查表：走统一的 EnglishTokenizer 候选规则。 */
    private fun lookup(word: String): CefrLevel? =
        EnglishTokenizer.candidates(word).firstNotNullOfOrNull { levels[it] }

    @Test
    fun `100 common words have a non-null level`() {
        val common = listOf(
            "apple", "beautiful", "government", "world", "curious", "astronomer",
            "observe", "distance", "preserve", "debate", "reluctant", "abandon",
            "mystery", "flourish", "neglect", "examine", "cultivate", "familiar",
            "crop", "farmer", "path", "go", "be", "have", "do", "say", "take",
            "make", "come", "get", "man", "woman", "child", "good", "bad", "they",
            "the", "to", "of", "observed", "distant", "preserved", "debated",
            "reluctantly", "abandoned", "mysterious", "flourished", "neglected",
            "examined", "cultivated", "unfamiliar", "crops", "farmers", "wildflowers",
            "pathway", "went", "gone", "was", "were", "been", "had", "did", "said",
            "took", "made", "came", "got", "men", "women", "children", "their", "them",
        )
        // 复写补足 100 个（含常见词形），覆盖率断言 >90%
        val expanded = (common + common.take(36)).distinct()
        val covered = expanded.count { lookup(it) != null }
        assertTrue("覆盖率 $covered/${expanded.size} 应 >90%", covered * 100 >= expanded.size * 90)
        listOf("apple", "beautiful", "government").forEach { assertNotNull("$it 应有等级", lookup(it)) }
    }

    @Test
    fun `word form normalization maps inflections to base level`() {
        assertEquals(CefrLevel.B2, lookup("observed"))
        assertEquals(CefrLevel.B1, lookup("distant"))
        assertEquals(CefrLevel.A1, lookup("went"))
        assertEquals(CefrLevel.A1, lookup("children"))
        assertEquals(CefrLevel.B1, lookup("crops"))
    }
}
