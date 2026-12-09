package com.vidlingo.feature.asr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrPlaybackPolicyTest {
    @Test
    fun `pause playback when ASR starts to avoid CPU contention`() {
        assertTrue(AsrPlaybackPolicy.shouldPauseOnAsrStart())
    }

    @Test
    fun `do not resume playback automatically after ASR`() {
        // 识别可能持续 20min；自动恢复会把用户带回未知播放位置。
        assertFalse(AsrPlaybackPolicy.shouldResumeAfterAsr())
    }
}
