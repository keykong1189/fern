package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrKeytermsCorrectorTest {
    @Test
    fun `replace close misrecognitions with user spelling`() {
        assertEquals(
            "dr Morris a dress shirt should be illegal",
            AsrKeytermsCorrector.apply("dr morrison a dress shirt should be illegal", listOf("Morris")),
        )
        assertEquals(
            "you're going after Paddy again so what",
            AsrKeytermsCorrector.apply("you're going after patty again so what", listOf("Paddy")),
        )
    }

    @Test
    fun `normalize case for exact matches`() {
        assertEquals(
            "Arthur look at me",
            AsrKeytermsCorrector.apply("arthur look at me", listOf("Arthur")),
        )
    }

    @Test
    fun `unrelated words stay untouched`() {
        val text = "get low and nobody's going to hurt you"
        assertEquals(text, AsrKeytermsCorrector.apply(text, listOf("Morris", "Paddy")))
    }

    @Test
    fun `empty terms or short terms are no-op`() {
        assertEquals("hello", AsrKeytermsCorrector.apply("hello", emptyList()))
        assertEquals("hello", AsrKeytermsCorrector.apply("hello", listOf("AI")))
    }

    @Test
    fun `short word single-letter voicing swap is allowed`() {
        // hid/hit 这类 3 字母清浊混淆：用户填 hid 即可校正。
        assertEquals(
            "hid everything in the freezer",
            AsrKeytermsCorrector.apply("hit everything in the freezer", listOf("hid")),
        )
        assertEquals("hid", AsrKeytermsCorrector.apply("hit", listOf("hid")))
    }

    @Test
    fun `short word swap does not hurt common words`() {
        val text = "sit bit his hits hide this that with"
        // 填 hid 时，sit/bit/his/hits/hide/this/that/with 都不应被改写。
        assertEquals(text, AsrKeytermsCorrector.apply(text, listOf("hid")))
    }

    @Test
    fun `do not rewrite unrelated words that happen to be close`() {
        val terms = listOf("Dean", "Paddy", "Daisy")
        assertEquals(
            "you paid off smith and dead easy before dessert",
            AsrKeytermsCorrector.apply("you paid off smith and dead easy before dessert", terms),
        )
        // 带所有格的词保留原样，不能把 's 吞掉。
        assertEquals(
            "daisy's brother",
            AsrKeytermsCorrector.apply("daisy's brother", terms),
        )
    }
}
