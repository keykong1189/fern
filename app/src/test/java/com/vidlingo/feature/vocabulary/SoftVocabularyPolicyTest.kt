package com.vidlingo.feature.vocabulary

import org.junit.Assert.assertEquals
import org.junit.Test

class SoftVocabularyPolicyTest {
    @Test
    fun `summary shows word and blind counts`() {
        assertEquals("128 词 · 盲区 12", SoftVocabularyPolicy.summaryLine(128, 12))
    }

    @Test
    fun `occurrence line formats media and total counts`() {
        assertEquals("出现 3 集 · 共 7 次", SoftVocabularyPolicy.occurrenceLine(3, 7))
    }

    @Test
    fun `review line falls back when no card`() {
        assertEquals("未加入复习", SoftVocabularyPolicy.reviewLine(false, 0, ""))
        assertEquals("复习 2 次 · 下次：12-20", SoftVocabularyPolicy.reviewLine(true, 2, "12-20"))
    }

    @Test
    fun `meaning line falls back when both fields blank`() {
        assertEquals("/laːn/ · 学习", SoftVocabularyPolicy.meaningLine("/laːn/", "学习"))
        assertEquals("点击查看详情获取释义", SoftVocabularyPolicy.meaningLine("", ""))
    }
}
