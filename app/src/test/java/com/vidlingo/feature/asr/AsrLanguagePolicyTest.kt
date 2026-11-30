package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrLanguagePolicyTest {
    @Test
    fun `whisper uses auto language detection`() {
        assertEquals("auto", AsrLanguagePolicy.WHISPER_LANGUAGE)
    }
}
