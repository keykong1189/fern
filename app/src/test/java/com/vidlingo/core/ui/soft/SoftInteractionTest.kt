package com.vidlingo.core.ui.soft

import com.vidlingo.core.ui.soft.SoftInteractionPolicy.debounceMs
import com.vidlingo.core.ui.soft.SoftInteractionPolicy.message
import com.vidlingo.core.ui.soft.SoftInteractionPolicy.minHitDp
import com.vidlingo.core.ui.soft.SoftInteractionPolicy.pressScale
import org.junit.Assert.assertEquals
import org.junit.Test

class SoftInteractionTest {
    @Test
    fun `press scale and haptic debounce are globally fixed`() {
        assertEquals(0.96f, pressScale(), 0.0001f)
        assertEquals(90L, debounceMs())
        assertEquals(48, minHitDp())
    }

    @Test
    fun `state messages use global wording`() {
        assertEquals("正在生长…", message(SoftState.LOADING))
        assertEquals("暂无视频", message(SoftState.EMPTY, "暂无视频"))
        assertEquals("出了点问题，请重试", message(SoftState.ERROR))
    }
}
