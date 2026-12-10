package com.vidlingo.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftPlayerPolicyTest {
    @Test
    fun `ab selection walks A then B then clear`() {
        assertEquals(SoftPlayerPolicy.AbStep.SET_A, SoftPlayerPolicy.nextAbStep(false, false))
        assertEquals(SoftPlayerPolicy.AbStep.SET_B, SoftPlayerPolicy.nextAbStep(true, false))
        assertEquals(SoftPlayerPolicy.AbStep.CLEAR, SoftPlayerPolicy.nextAbStep(true, true))
    }

    @Test
    fun `ab endpoint always after anchor`() {
        assertEquals(900L, SoftPlayerPolicy.resolveB(100L, 900L, 300L))
        assertEquals(301L, SoftPlayerPolicy.resolveB(300L, null, 250L))
        assertEquals(501L, SoftPlayerPolicy.resolveB(500L, 500L, 400L))
    }

    @Test
    fun `duplicate script menu entries are detected`() {
        assertTrue(SoftPlayerPolicy.hasDuplicateScriptEntry(listOf("字幕脚本", "自动分段", "编辑字幕")))
        assertFalse(SoftPlayerPolicy.hasDuplicateScriptEntry(listOf("字幕脚本 / 编辑")))
    }

    @Test
    fun `offline still requests local analysis`() {
        assertTrue(SoftPlayerPolicy.shouldRequestAnalysis(false))
        assertTrue(SoftPlayerPolicy.shouldRequestAnalysis(true))
    }
}
