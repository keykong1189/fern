package com.vidlingo.feature.analysis

import org.junit.Assert.assertEquals
import org.junit.Test

/** v3.8.5：人工纠错写库前的 raw 重建规则。 */
class CueEditTest {

    @Test
    fun `edited raw keeps translation and drops blank part`() {
        assertEquals("hello world\n你好", AnalysisRepository.composeEditedRaw("  hello world ", "你好"))
        assertEquals("hello world", AnalysisRepository.composeEditedRaw("hello world", ""))
    }
}
