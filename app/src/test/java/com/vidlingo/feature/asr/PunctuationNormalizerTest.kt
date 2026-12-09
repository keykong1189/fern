package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 纯字面规整单测：大小写、标点形状、缩写逗号、句尾逗号。
 * 不测任何词表删除逻辑——那部分已前移到 SpeakerAwareCueBuilder 按停顿判定。
 */
class PunctuationNormalizerTest {

    @Test
    fun `period after single letter downgrades to comma`() {
        assertEquals(
            "Keep your stuff, I",
            PunctuationNormalizer.clean("keep your stuff. I"),
        )
    }

    @Test
    fun `non sentence initial words are lowercased`() {
        assertEquals(
            "What I didn't say anything wrong",
            PunctuationNormalizer.clean("What I didn't say Anything wrong"),
        )
    }

    @Test
    fun `period after response phrase downgrades to comma`() {
        assertEquals(
            "All right, birthday girl",
            PunctuationNormalizer.clean("All right. Birthday girl"),
        )
    }

    @Test
    fun `sentence start is capitalized`() {
        assertEquals(
            "I bought snacks. Birthday girl",
            PunctuationNormalizer.clean("i bought snacks. birthday girl"),
        )
    }

    @Test
    fun `legitimate sentence punctuation stays`() {
        assertEquals(
            "I knew those two, I was wrong",
            PunctuationNormalizer.clean("I knew those two. I was wrong"),
        )
    }

    @Test
    fun `question and exclamation marks stay`() {
        assertEquals(
            "See if there's anything on the table you like?",
            PunctuationNormalizer.clean("see if there's anything on the table you like?"),
        )
        assertEquals("We're done!", PunctuationNormalizer.clean("we're done!"))
    }

    @Test
    fun `punctuation after comma phrase kept as word shape only`() {
        // 纯字面规整不再删词表标点；逗号保留，仅大小写规整。
        assertEquals(
            "To, the heart",
            PunctuationNormalizer.clean("To, the heart"),
        )
    }

    @Test
    fun `trailing comma is dropped`() {
        assertEquals("With a friend", PunctuationNormalizer.clean("with a friend,"))
    }

    @Test
    fun `multiple sentence boundaries capitalized`() {
        assertEquals(
            "I bought snacks, I knew it. That is art",
            PunctuationNormalizer.clean("I bought snacks. i knew it. that is art"),
        )
    }

    @Test
    fun `question mark kept mid text`() {
        assertEquals(
            "Do you know how difficult this guy was today?",
            PunctuationNormalizer.clean("do you know how difficult this guy was today?"),
        )
    }
}
