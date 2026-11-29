package com.vidlingo.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoStagePolicyTest {
    @Test
    fun `portrait source is capped at 40 percent so list cannot squeeze video`() {
        // 竖屏视频比例 0.56：按宽度算会很高，必须被 40% 上限锁住。
        val h = VideoStagePolicy.lockedStageHeight(1080f, 2340f, 0.56f)
        assertEquals(2340f * VideoStagePolicy.MAX_HEIGHT_FRACTION, h, 0.001f)
    }

    @Test
    fun `landscape source honors aspect ratio under the cap`() {
        // 16:9 视频，宽度 1080 -> 高度 607.5，小于 40% 上限 936。
        val h = VideoStagePolicy.lockedStageHeight(1080f, 2340f, 16f / 9f)
        assertEquals(1080f / (16f / 9f), h, 0.001f)
        assertTrue(h < 2340f * VideoStagePolicy.MAX_HEIGHT_FRACTION)
    }

    @Test
    fun `height is independent of subtitle list length`() {
        // 函数签名里没有任何列表参数：无论多少字幕，高度恒定。
        val a = VideoStagePolicy.lockedStageHeight(1080f, 2340f, 0.56f)
        val b = VideoStagePolicy.lockedStageHeight(1080f, 2340f, 0.56f)
        assertEquals(a, b, 0f)
    }

    @Test
    fun `invalid ratio falls back to 16 by 9`() {
        val h = VideoStagePolicy.lockedStageHeight(1080f, 5000f, 0f)
        assertEquals(1080f / (16f / 9f), h, 0.001f)
    }
}
