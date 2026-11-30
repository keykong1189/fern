package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrWorkSelectionPolicyTest {
    @Test
    fun `new pending work wins over stale cancelled record`() {
        assertEquals(
            AsrWorkPhase.PENDING,
            AsrWorkSelectionPolicy.preferred(
                listOf(AsrWorkPhase.CANCELLED, AsrWorkPhase.PENDING),
            ),
        )
    }

    @Test
    fun `running work always wins`() {
        assertEquals(
            AsrWorkPhase.RUNNING,
            AsrWorkSelectionPolicy.preferred(
                listOf(AsrWorkPhase.CANCELLED, AsrWorkPhase.SUCCEEDED, AsrWorkPhase.RUNNING),
            ),
        )
    }

    @Test
    fun `cancelled is last resort`() {
        assertEquals(AsrWorkPhase.CANCELLED, AsrWorkSelectionPolicy.preferred(listOf(AsrWorkPhase.CANCELLED)))
    }
}
