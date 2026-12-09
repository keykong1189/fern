package com.vidlingo.app.debug

import org.junit.Assert.assertEquals
import org.junit.Test

class AsrLabPolicyTest {
    @Test
    fun `stage mapping covers full progress range`() {
        val stages = AsrLabPolicy.STAGES
        assertEquals(7, stages.size)
        assertEquals(0, AsrLabPolicy.stageIndex(0))
        assertEquals(2, AsrLabPolicy.stageIndex(42))
        assertEquals(stages.lastIndex, AsrLabPolicy.stageIndex(100))
    }

    @Test
    fun `eta extrapolates from done fraction`() {
        assertEquals(30_000L, AsrLabPolicy.etaMs(elapsedMs = 10_000L, done = 25, total = 100))
        assertEquals(0L, AsrLabPolicy.etaMs(elapsedMs = 10_000L, done = 100, total = 100))
        assertEquals(0L, AsrLabPolicy.etaMs(elapsedMs = 10_000L, done = 0, total = 100))
    }

    @Test
    fun `rtf is audio duration over wall time`() {
        assertEquals(14.4f, AsrLabPolicy.rtf(audioMs = 586_000L, wallMs = 40_694L), 0.1f)
        assertEquals(0f, AsrLabPolicy.rtf(audioMs = 586_000L, wallMs = 0L))
    }

    @Test
    fun `models expose only confirmed engines`() {
        val ids = AsrLabPolicy.MODELS.map { it.id }
        assertEquals(
            listOf("moonshine-base", "parakeet-v2-int8", "parakeet-v3-int8", "qwen3-asr-0.6b"),
            ids,
        )
        assertEquals(true, AsrLabPolicy.MODELS.first { it.id == "moonshine-base" }.bundled)
        assertEquals(false, AsrLabPolicy.MODELS.first { it.id == "parakeet-v2-int8" }.bundled)
        assertEquals(false, AsrLabPolicy.MODELS.first { it.id == "parakeet-v3-int8" }.bundled)
    }

    @Test
    fun `parakeet v2 and v3 form one A B pair`() {
        assertEquals(1, AsrLabPolicy.A_B_PAIRS.size)
        assertEquals(
            Pair("parakeet-v2-int8", "parakeet-v3-int8"),
            AsrLabPolicy.A_B_PAIRS.first(),
        )
    }

    @Test
    fun `test items cover the inventory categories`() {
        val ids = AsrLabPolicy.TEST_ITEMS.map { it.id }
        assertEquals(
            listOf("accuracy40", "full1413", "benchmark", "drift", "stability"),
            ids,
        )
    }
}
