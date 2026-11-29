package com.vidlingo.feature.vocabulary

import com.vidlingo.core.database.ListeningBlindSpot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlindSpotAggregatorTest {
    private fun spot(type: String, wrong: String, correct: String, count: Int) = ListeningBlindSpot(
        id = "$type:$wrong",
        confusionType = type,
        wrong = wrong,
        correct = correct,
        count = count,
        lastAt = 0L,
        mediaItemId = "m1",
        contextSentence = "I $correct so.",
        clipStartMs = 1_000L,
        clipEndMs = 2_000L,
    )

    @Test
    fun `groups by confusion type and computes percentage of all errors`() {
        val spots = listOf(
            spot("TH_S", "sink", "think", 3),
            spot("TH_S", "sree", "three", 4),
            spot("V_W", "wery", "very", 3),
        )

        val aggregated = BlindSpotAggregator.aggregate(spots)

        assertEquals(2, aggregated.size)
        assertEquals("TH_S", aggregated[0].type)
        assertEquals(7, aggregated[0].count)
        assertEquals(0.7f, aggregated[0].percent, 0.0001f)
        assertEquals("sree → three", aggregated[0].topExample)
        assertEquals("V_W", aggregated[1].type)
        assertEquals(0.3f, aggregated[1].percent, 0.0001f)
    }

    @Test
    fun `empty spots produce no aggregate`() {
        assertTrue(BlindSpotAggregator.aggregate(emptyList()).isEmpty())
    }
}
