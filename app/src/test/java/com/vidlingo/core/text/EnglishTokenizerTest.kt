package com.vidlingo.core.text

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 词形归一化单测：缩写展开、双写辅音、不规则词、多候选查表。 */
class EnglishTokenizerTest {

    @Test
    fun `缩写展开到词典词根`() {
        assertEquals("can", EnglishTokenizer.normalize("can't"))
        assertEquals("do", EnglishTokenizer.normalize("didn't"))
        assertEquals("we", EnglishTokenizer.normalize("we're"))
        assertEquals("you", EnglishTokenizer.normalize("you're"))
        assertEquals("that", EnglishTokenizer.normalize("that's"))
        assertEquals("there", EnglishTokenizer.normalize("there's"))
        assertEquals("here", EnglishTokenizer.normalize("here's"))
    }

    @Test
    fun `双写辅音变形还原到词根`() {
        assertEquals("get", EnglishTokenizer.normalize("getting"))
        assertEquals("stop", EnglishTokenizer.normalize("stopped"))
        assertEquals("plan", EnglishTokenizer.normalize("planning"))
        assertTrue("getting 候选应含 get", EnglishTokenizer.candidates("getting").contains("get"))
        assertTrue("stopped 候选应含 stop", EnglishTokenizer.candidates("stopped").contains("stop"))
    }

    @Test
    fun `不规则词与派生词还原`() {
        assertEquals("hide", EnglishTokenizer.normalize("hid"))
        assertEquals("spend", EnglishTokenizer.normalize("spent"))
        assertEquals("cute", EnglishTokenizer.normalize("cutest"))
        assertEquals("pretty", EnglishTokenizer.normalize("prettiest"))
        assertEquals("observe", EnglishTokenizer.normalize("observed"))
    }

    @Test
    fun `候选列表保留原词并覆盖多个可能词根`() {
        val walked = EnglishTokenizer.candidates("walked")
        assertEquals("walked", walked.first())
        assertTrue(walked.contains("walk"))
        val liked = EnglishTokenizer.candidates("liked")
        assertTrue("liked 候选应含 like", liked.contains("like"))
        val smiling = EnglishTokenizer.candidates("smiling")
        assertTrue("smiling 候选应含 smile", smiling.contains("smile"))
    }

    @Test
    fun `未知词候选不含凭空词根`() {
        val c = EnglishTokenizer.candidates("zzzqqqxyz")
        assertEquals(listOf("zzzqqqxyz"), c)
    }
}
