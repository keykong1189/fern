package com.vidlingo.feature.player

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoopUtilsTest {
    @Test
    fun `A-B loop only seeks back after B point`() {
        val loop = LoopRange(1_000, 5_000)
        assertNull(LoopUtils.nextPosition(4_999, loop))
        assertEquals(1_000L, LoopUtils.nextPosition(5_000, loop))
        assertEquals(1_000L, LoopUtils.nextPosition(5_100, loop))
        assertNull(LoopUtils.nextPosition(9_000, null))
    }

    @Test
    fun `single cue loop triggers 30ms before cue end`() {
        assertNull(LoopUtils.cueLoopPosition(2_000, 1_000, 3_000, true))
        assertEquals(1_000L, LoopUtils.cueLoopPosition(2_970, 1_000, 3_000, true))
        assertNull(LoopUtils.cueLoopPosition(2_970, 1_000, 3_000, false))
    }

    @Test
    fun `keyboard 1-5 maps to playback speeds`() {
        assertEquals(0.5f, LoopUtils.speedForKey(KeyEvent.KEYCODE_1))
        assertEquals(0.75f, LoopUtils.speedForKey(KeyEvent.KEYCODE_2))
        assertEquals(1f, LoopUtils.speedForKey(KeyEvent.KEYCODE_3))
        assertEquals(1.25f, LoopUtils.speedForKey(KeyEvent.KEYCODE_4))
        assertEquals(1.5f, LoopUtils.speedForKey(KeyEvent.KEYCODE_5))
        assertNull(LoopUtils.speedForKey(KeyEvent.KEYCODE_SPACE))
    }
}
