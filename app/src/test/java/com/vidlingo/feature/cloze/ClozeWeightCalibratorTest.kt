package com.vidlingo.feature.cloze

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClozeWeightCalibratorTest {

    private fun observations(gapDrivesReveal: Boolean, count: Int = 80): List<ClozeObservation> =
        (0 until count).map { i ->
            val revealed = i % 2 == 0
            val noise = ((i * 37) % 101) / 100f
            val gapNoise = (i % 11) * 0.01f
            val gap = if (revealed == gapDrivesReveal) 0.75f + gapNoise else 0.15f + gapNoise
            ClozeObservation(
                word = "w$i",
                difficulty = noise,
                userGap = gap,
                posWeight = 0.5f,
                predictability = 0f,
                revealed = revealed,
            )
        }

    @Test
    fun `calibration raises userGap weight when gap predicts reveals`() {
        val result = ClozeWeightCalibrator.calibrate(observations(gapDrivesReveal = true))

        assertTrue("weight=${result.weight}", result.weight > 0.60f)
        assertFalse(result.keptDefault)
        assertTrue(result.auc > result.defaultAuc)
    }

    @Test
    fun `calibration lowers weight when gap is anti correlated`() {
        val result = ClozeWeightCalibrator.calibrate(observations(gapDrivesReveal = false))

        assertTrue("weight=${result.weight}", result.weight < 0.20f)
        assertFalse(result.keptDefault)
    }

    @Test
    fun `calibration keeps default with too few samples`() {
        val result = ClozeWeightCalibrator.calibrate(observations(gapDrivesReveal = true, count = 12))

        assertEquals(ClozeWeights.USER_GAP, result.weight, 1e-6f)
        assertTrue(result.keptDefault)
    }

    @Test
    fun `calibration keeps default when one class is missing`() {
        val allRevealed = observations(gapDrivesReveal = true).map { it.copy(revealed = true) }

        val result = ClozeWeightCalibrator.calibrate(allRevealed)

        assertTrue(result.keptDefault)
        assertEquals(0.5f, result.auc, 1e-6f)
    }

    @Test
    fun `keeps default when all positive weights tie on real style data`() {
        // Matches the collected real-data shape: constant difficulty/POS,
        // gap 0.8 for revealed blanks and 0.4 for remembered blanks.
        val observations = (0 until 60).map { i ->
            val revealed = i < 30
            ClozeObservation(
                word = "w$i",
                difficulty = 0.8f,
                userGap = if (revealed) 0.8f else 0.4f,
                posWeight = 0.5f,
                predictability = 0f,
                revealed = revealed,
            )
        }

        val result = ClozeWeightCalibrator.calibrate(observations)

        assertEquals(ClozeWeights.USER_GAP, result.weight, 1e-6f)
        assertTrue(result.keptDefault)
        assertTrue(result.auc > 0.8f)
    }

    @Test
    fun `telemetry marks the latest matching observation as revealed`() {
        ClozeTelemetry.clear()
        ClozeTelemetry.record("bridge", 0.2f, 0.9f, 1f, 0f)
        ClozeTelemetry.record("bridge", 0.2f, 0.8f, 1f, 0f)
        ClozeTelemetry.record("other", 0.2f, 0.7f, 1f, 0f)

        ClozeTelemetry.markRevealed("BRIDGE")

        val snapshot = ClozeTelemetry.snapshot()
        assertEquals(3, snapshot.size)
        assertFalse(snapshot[0].revealed)
        assertTrue(snapshot[1].revealed)
        assertFalse(snapshot[2].revealed)
    }

    @Test
    fun `observation csv round trips`() {
        val original = ClozeObservation("pathway", 0.8f, 0.9f, 1f, 0.1f, true)

        val parsed = ClozeObservation.fromCsv(original.toCsvLine())

        assertNotNull(parsed)
        assertEquals(original, parsed)
    }
}
