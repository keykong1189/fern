package com.vidlingo.app.debug

import org.junit.Assert.assertEquals
import org.junit.Test

class TruthFramePolicyTest {
    @Test
    fun `english lines detected`() {
        assertEquals(true, TruthFramePolicy.isEnglishLine("You know how it is at the hospital."))
        assertEquals(true, TruthFramePolicy.isEnglishLine("Paddy!"))
    }

    @Test
    fun `chinese only line rejected`() {
        assertEquals(false, TruthFramePolicy.isEnglishLine("你知道医院有多忙"))
        assertEquals(false, TruthFramePolicy.isEnglishLine("。！？"))
    }

    @Test
    fun `mixed line kept as english`() {
        assertEquals(true, TruthFramePolicy.isEnglishLine("医院 hospital 台词"))
    }

    @Test
    fun `tsv safe removes tabs and newlines`() {
        assertEquals("A B C", TruthFramePolicy.tsvSafe("A\tB\nC"))
    }
}
