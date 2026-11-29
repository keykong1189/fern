package com.vidlingo.feature.vocabulary

import org.junit.Assert.assertEquals
import org.junit.Test

class BlindSpotInsightTest {
    @Test
    fun `confusion type labels use learner friendly wording`() {
        assertEquals("th 音", BlindSpotInsight.label("TH_S"))
        assertEquals("v/w", BlindSpotInsight.label("V_W"))
        assertEquals("同音词", BlindSpotInsight.label("HOMOPHONE"))
        assertEquals("-tion", BlindSpotInsight.label("TION_SHUN"))
        assertEquals("-sion", BlindSpotInsight.label("SION_ZHUN"))
        assertEquals("连读弱读", BlindSpotInsight.label("CONNECTED_SPEECH"))
        assertEquals("THRILL", BlindSpotInsight.label("THRILL"))
    }

    @Test
    fun `headline reports top confusion as percentage`() {
        val top = BlindSpotAggregate("TH_S", 4, 0.4f, "sink → think")
        assertEquals("你最常听错的是 th 音（占比 40%）", BlindSpotInsight.headline(top))
    }

    @Test
    fun `headline handles empty stats`() {
        assertEquals("还没有听力盲区记录", BlindSpotInsight.headline(null))
    }

    @Test
    fun `example renders wrong to correct`() {
        assertEquals("sink → think", BlindSpotInsight.example("sink", "think"))
    }
}
