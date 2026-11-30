package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrSpeedPolicyTest {
    @Test
    fun `uses every available core within bounds`() {
        assertEquals(2, AsrSpeedPolicy.threads(1))
        assertEquals(4, AsrSpeedPolicy.threads(4))
        assertEquals(8, AsrSpeedPolicy.threads(12))
    }
}
