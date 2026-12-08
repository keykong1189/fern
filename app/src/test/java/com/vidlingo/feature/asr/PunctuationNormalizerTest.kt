package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class PunctuationNormalizerTest {

    @Test
    fun `period before single letter downgrades to comma`() {
        // 真机瑕疵 "keep your stuff. I" → "keep your stuff, I"
        assertEquals(
            "Hit everything where you usually keep your stuff, I",
            PunctuationNormalizer.clean("hit everything where you usually keep your stuff. I"),
        )
    }

    @Test
    fun `mid sentence capital letters forced lowercase`() {
        // 真机瑕疵 "What I didn't say Anything wrong" → "...anything wrong"（句首保留、 pronoun I 保留）
        assertEquals(
            "What I didn't say anything wrong",
            PunctuationNormalizer.clean("What I didn't say Anything wrong"),
        )
    }

    @Test
    fun `period after response phrase downgrades to comma`() {
        // 真机瑕疵 "All right. Birthday girl" → "All right, birthday girl"
        assertEquals(
            "All right, birthday girl",
            PunctuationNormalizer.clean("All right. Birthday girl"),
        )
    }

    @Test
    fun `sentence start re-capitalized after real period`() {
        assertEquals(
            "I bought snacks. Birthday girl",
            PunctuationNormalizer.clean("i bought snacks. birthday girl"),
        )
    }

    @Test
    fun `standalone I pronoun stays capitalized`() {
        assertEquals(
            "I knew those two, I was wrong",
            PunctuationNormalizer.clean("I knew those two. I was wrong"),
        )
    }

    @Test
    fun `question marks and exclamation preserved`() {
        assertEquals(
            "See if there's anything on the table you like?",
            PunctuationNormalizer.clean("see if there's anything on the table you like?"),
        )
        assertEquals("We're done!", PunctuationNormalizer.clean("we're done!"))
    }

    @Test
    fun `period before single letter I still downgrades to comma`() {
        // 规则一致：任意 ". I" 都降级为逗号（用户规则）
        assertEquals(
            "I bought snacks, I knew it. That is art",
            PunctuationNormalizer.clean("I bought snacks. i knew it. that is art"),
        )
    }
}
