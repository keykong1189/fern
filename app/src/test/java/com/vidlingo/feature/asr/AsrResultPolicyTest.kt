package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AsrResultPolicyTest {
    @Test
    fun `all chunks failed is a failure`() {
        assertEquals("语音识别失败", AsrResultPolicy.failureReason(4, 4, 0))
    }

    @Test
    fun `partial chunks with no usable text is a failure`() {
        assertEquals("未识别到有效语音", AsrResultPolicy.failureReason(4, 1, 0))
    }

    @Test
    fun `partial failure with usable text still succeeds`() {
        assertNull(AsrResultPolicy.failureReason(4, 1, 6))
    }
}
