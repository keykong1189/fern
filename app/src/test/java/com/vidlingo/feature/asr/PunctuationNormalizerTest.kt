package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class PunctuationNormalizerTest {

    @Test
    fun `period before single letter downgrades to comma`() {
        // 真机瑕疵 "keep your stuff. I" → "keep your stuff, I"
        assertEquals(
            "Hit everything where you usually keep your stuff I",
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
            "I knew those two I was wrong",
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
    fun `punctuation after fragile word is dropped`() {
        // 盲测机械感：To, the heart / Are I. And me / brush my, teeth
        assertEquals(
            "To the heart",
            PunctuationNormalizer.clean("To, the heart"),
        )
        assertEquals(
            "Are I and me",
            PunctuationNormalizer.clean("Are I. And me"),
        )
        assertEquals(
            "Brush my teeth",
            PunctuationNormalizer.clean("brush my, teeth"),
        )
    }

    @Test
    fun `comma before preposition or article is dropped`() {
        // 盲测机械感：Welcome to, ask a teacher / Going, to wash
        assertEquals(
            "Welcome to ask a teacher",
            PunctuationNormalizer.clean("Welcome to, ask a teacher"),
        )
        assertEquals(
            "Going to wash",
            PunctuationNormalizer.clean("Going, to wash"),
        )
    }

    @Test
    fun `legitimate sentence end punctuation stays`() {
        // 实词后的句号/问号是合法句尾，不能删
        assertEquals(
            "I bought snacks that is art.",
            PunctuationNormalizer.clean("I bought snacks. That is art."),
        )
        assertEquals(
            "Do you know how difficult this guy was today?",
            PunctuationNormalizer.clean("do you know how difficult this guy was today?"),
        )
    }

    @Test
    fun `punctuation before function word is dropped`() {
        // 标点切在介词/冠词/助动词前 → 删标点
        // use? I → use I; to your? Question → to your Question; Trying? To → Trying To
        assertEquals(
            "Use I or me for example",
            PunctuationNormalizer.clean("use? I or me for example"),
        )
        assertEquals(
            "To your question",
            PunctuationNormalizer.clean("to your? Question"),
        )
        assertEquals(
            "Trying to avoid",
            PunctuationNormalizer.clean("Trying? To avoid"),
        )
    }

    @Test
    fun `punctuation after auxiliary verb is dropped`() {
        // I don't, know → I don't know; let's, look → let's look
        assertEquals(
            "I don't know",
            PunctuationNormalizer.clean("I don't, know"),
        )
        assertEquals(
            "Let's look at a few more sentences",
            PunctuationNormalizer.clean("let's, look at a few more sentences"),
        )
    }

    @Test
    fun `trailing comma and trailing preposition are dropped`() {
        // 句尾逗号/介词 → 删
        assertEquals(
            "With a friend",
            PunctuationNormalizer.clean("with a friend,"),
        )
        assertEquals(
            "Switch it off when you come",
            PunctuationNormalizer.clean("switch it off when you come for"),
        )
    }

    @Test
    fun `period before single letter I still downgrades to comma`() {
        // 规则一致：任意 ". I" 都降级为逗号（用户规则）
        assertEquals(
            "I bought snacks I knew it that is art",
            PunctuationNormalizer.clean("I bought snacks. i knew it. that is art"),
        )
    }
}
