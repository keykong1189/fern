package com.vidlingo.feature.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalysisJsonTest {
    @Test
    fun `sentence hash is md5 of trimmed lowercase text`() {
        assertEquals(AnalysisJson.hash("Hello World"), AnalysisJson.hash("  hello world  "))
        assertEquals(32, AnalysisJson.hash("Hello World").length)
        assertTrue(AnalysisJson.hash("a") != AnalysisJson.hash("b"))
    }

    @Test
    fun `analysis JSON parses fenced and missing fields safely`() {
        val valid = """{"translation":"你好","level":"A1","words":[{"word":"world","pos":"n","meaning":"世界","example":"Hello world","ipa":"/wɜːld/"}],"phrases":[],"grammar":[],"pron":{"liaison":"l","stress":"s"},"note":""}"""
        val parsed = AnalysisJson.parseAnalysis("```json\n$valid\n```")
        assertEquals("你好", parsed.translation)
        assertEquals("A1", parsed.level)
        assertEquals(1, parsed.words.size)
        assertEquals("world", parsed.words[0].word)
        assertEquals("/wɜːld/", parsed.words[0].ipa)

        val partial = AnalysisJson.parseAnalysis("Here it is: {\"translation\":\"翻译\"} done")
        assertEquals("翻译", partial.translation)
        assertEquals("未知", partial.level)
        assertTrue(partial.words.isEmpty())
        assertEquals("", partial.pron.liaison)
    }

    @Test
    fun `word lookup fills fallback word`() {
        val lookup = AnalysisJson.parseWordLookup("""{"meaning":"世界","pos":"n","example":"world"}""", "world")
        assertEquals("world", lookup.word)
        assertEquals("世界", lookup.meaning)
        assertTrue(lookup.otherOccurrences.isEmpty())
    }
}
