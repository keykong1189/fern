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

    @Test
    fun `newer generation wins over stale success with zero cues`() {
        val picked = AsrWorkSelectionPolicy.preferred(
            listOf(
                AsrWorkCandidate(AsrWorkPhase.SUCCEEDED, generation = 1, cueCount = 0),
                AsrWorkCandidate(AsrWorkPhase.FAILED, generation = 2),
            ),
        )
        assertEquals(AsrWorkPhase.FAILED, picked?.phase)
    }

    @Test
    fun `stale running work does not mask newer terminal work`() {
        val picked = AsrWorkSelectionPolicy.preferred(
            listOf(
                AsrWorkCandidate(AsrWorkPhase.RUNNING, generation = 1),
                AsrWorkCandidate(AsrWorkPhase.SUCCEEDED, generation = 2, cueCount = 7),
            ),
        )
        assertEquals(AsrWorkPhase.SUCCEEDED, picked?.phase)
        assertEquals(7, picked?.cueCount)
    }
}
