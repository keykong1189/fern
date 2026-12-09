package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrKeytermsPolicyTest {
    @Test
    fun `parse comma separated names and drop duplicates`() {
        assertEquals(
            listOf("Morris", "Arthur", "Paddy"),
            AsrKeytermsPolicy.parse("Morris, Arthur, Paddy, Morris"),
        )
    }

    @Test
    fun `parse accepts newlines and extra spaces`() {
        assertEquals(
            listOf("Dean", "Patrick", "Daisy"),
            AsrKeytermsPolicy.parse(" Dean \n Patrick,  Daisy "),
        )
    }

    @Test
    fun `blank input yields empty list`() {
        assertEquals(emptyList<String>(), AsrKeytermsPolicy.parse("  , , \n "))
    }

    @Test
    fun `cap term count and length to keep prompt small`() {
        val input = (1..30).map { "name$it" }.joinToString(",")
        assertEquals(AsrKeytermsPolicy.MAX_TERMS, AsrKeytermsPolicy.parse(input).size)
        assertEquals(
            listOf("a".repeat(AsrKeytermsPolicy.MAX_TERM_CHARS)),
            AsrKeytermsPolicy.parse("a".repeat(200)),
        )
    }
}
