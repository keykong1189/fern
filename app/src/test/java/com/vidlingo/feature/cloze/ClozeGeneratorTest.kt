package com.vidlingo.feature.cloze

import com.vidlingo.core.mastery.DefaultUserMasteryProvider
import com.vidlingo.core.mastery.UserMasteryProvider
import com.vidlingo.feature.analysis.WordInfo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClozeGeneratorTest {
    private val words = listOf(
        WordInfo("curious", "adj", "好奇的", ""),
        WordInfo("student", "noun", "学生", ""),
        WordInfo("quickly", "adv", "快速地", ""),
        WordInfo("discovered", "verb", "发现", ""),
        WordInfo("pathway", "noun", "小路", ""),
        WordInfo("garden", "noun", "花园", ""),
    )

    @Test
    fun `function words are blacklisted in content mode`() = runBlocking {
        val result = ClozeGenerator.generate(
            "The cat is on the mat", emptyList(), DefaultUserMasteryProvider(), ClozeMode.CONTENT,
        )
        assertFalse(result.slots.map { it.text.lowercase() }.any { it in setOf("the", "is", "on") })
    }

    @Test
    fun `phrase is one slot and not split`() = runBlocking {
        val result = ClozeGenerator.generate(
            "I will give up learning English.", emptyList(), DefaultUserMasteryProvider(), ClozeMode.CONTENT,
        )
        val phrase = result.slots.firstOrNull { it.isPhrase }
        assertEquals("give up", phrase?.text)
        assertEquals(2, phrase?.tokenCount)
        assertFalse(result.slots.any { it.text.equals("give", true) || it.text.equals("up", true) })
    }

    @Test
    fun `different mastery users get different slots`() = runBlocking {
        val sentence = "The curious student quickly discovered a hidden pathway beyond the ancient garden."
        val userA = object : UserMasteryProvider {
            override suspend fun gap(word: String) = if (word.equals("pathway", true)) 0.95f else 0.1f
        }
        val userB = object : UserMasteryProvider {
            override suspend fun gap(word: String) = if (word.equals("curious", true)) 0.95f else 0.1f
        }
        val a = ClozeGenerator.generate(sentence, words, userA)
        val b = ClozeGenerator.generate(sentence, words, userB)
        assertNotEquals(a.slots.map { it.text }, b.slots.map { it.text })
        assertTrue(a.slots.any { it.text.equals("pathway", true) })
        assertTrue(b.slots.any { it.text.equals("curious", true) })
    }

    @Test
    fun `render shows three progressive hint states`() = runBlocking {
        val result = ClozeResult(listOf(Slot("curious", "adj", false, 1)), listOf(1))
        val sentence = "The curious student studies."
        assertTrue(ClozeGenerator.render(sentence, result, 0).contains("_______"))
        assertTrue(ClozeGenerator.render(sentence, result, 1).startsWith("The c"))
        assertTrue(ClozeGenerator.render(sentence, result, 2).contains("curious"))
    }

    @Test
    fun `no-phrase sentences select single difficult words`() = runBlocking {
        val cases = listOf(
            "The curious astronomer observed a distant comet." to "astronomer",
            "She carefully preserved the ancient manuscript." to "preserved",
            "The stubborn engineer redesigned the fragile bridge." to "stubborn",
            "They debated the complicated theory for hours." to "complicated",
            "He reluctantly abandoned the ambitious project." to "abandoned",
            "A mysterious traveler entered the quiet village." to "mysterious",
            "The diligent student memorized every vocabulary entry." to "diligent",
            "Wildflowers flourished beside the neglected pathway." to "flourished",
            "The cautious detective examined the suspicious evidence." to "cautious",
            "Farmers cultivated unfamiliar crops during the drought." to "cultivated",
        )
        val functionWords = setOf(
            "the", "a", "an", "of", "in", "on", "at", "to", "for", "with", "and", "or", "but",
            "is", "are", "was", "were", "be", "been", "do", "does", "did", "have", "has", "had",
            "i", "you", "he", "she", "it", "we", "they", "this", "that", "not", "no", "during", "every", "beside",
        )
        var singleWordHits = 0
        cases.forEachIndexed { index, (sentence, expected) ->
            val result = ClozeGenerator.generate(sentence, emptyList(), DefaultUserMasteryProvider())
            val primary = result.slots.firstOrNull()
            val isSingleDifficult = primary != null && !primary.isPhrase &&
                primary.text.lowercase() !in functionWords && primary.text.length > 3
            if (isSingleDifficult) singleWordHits++
            println("${index + 1} | $sentence | 遮:${result.slots.joinToString(",") { it.text }} | 预期:$expected | 单字难词:$isSingleDifficult")
        }
        assertTrue("至少 7 句应选中单字难词，实际 $singleWordHits", singleWordHits >= 7)
    }

    @Test
    fun `human check prints 20 real sentences with selected slots`() = runBlocking {
        val sentences = listOf(
            "I will give up smoking next year.",
            "She looks forward to the summer holiday.",
            "In spite of the rain, we went out.",
            "Please take care of your little brother.",
            "He does not get along with his manager.",
            "Can you look after my dog tonight?",
            "I need to look up this new word.",
            "The detective decided to look into the case.",
            "Look out! There is a car coming.",
            "Remember to turn off the lights.",
            "We had to put off the meeting.",
            "I cannot put up with the noise anymore.",
            "They ran into an old friend downtown.",
            "We are running out of time.",
            "She came up with a clever idea.",
            "The old bridge broke down last week.",
            "Let us carry on with the discussion.",
            "Please check out before noon.",
            "The teacher pointed out my mistake.",
            "You should keep in mind the deadline.",
        )
        sentences.forEachIndexed { index, sentence ->
            val result = ClozeGenerator.generate(sentence, emptyList(), DefaultUserMasteryProvider())
            println("${index + 1} | $sentence | 遮:${result.slots.joinToString(",") { it.text }}")
        }
        assertEquals(20, sentences.size)
    }
}
