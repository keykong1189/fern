package com.vidlingo.feature.player

import com.vidlingo.core.model.ListeningMode
import com.vidlingo.feature.subtitle.MaskMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlayerLabelsTest {
    @Test
    fun `no enum constant names leak into mask labels`() {
        MaskMode.entries.forEach { mode ->
            val label = PlayerLabels.mask(mode)
            assertEquals(label, label.trim())
            assertFalse("enum name leaked: $label", label == mode.name)
            assertFalse("no uppercase enum token", label.contains(Regex("[A-Z]{2,}")))
        }
    }

    @Test
    fun `hide en and none mapped to expected chinese`() {
        assertEquals("隐藏英文", PlayerLabels.mask(MaskMode.HIDE_EN))
        assertEquals("无遮挡", PlayerLabels.mask(MaskMode.NONE))
    }

    @Test
    fun `listening modes mapped to chinese`() {
        assertEquals("精听", PlayerLabels.listening(ListeningMode.INTENSIVE))
        assertEquals("盲听", PlayerLabels.listening(ListeningMode.BLIND))
        assertEquals("验证", PlayerLabels.listening(ListeningMode.VERIFY))
    }
}
