package com.vidlingo.feature.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioStagePolicyTest {
    @Test
    fun `audio extension is audio only`() {
        assertTrue(AudioStagePolicy.isAudioOnly("生日4&9.mp3", 0, 0))
        assertTrue(AudioStagePolicy.isAudioOnly("clip.m4a", 0, 0))
        assertTrue(AudioStagePolicy.isAudioOnly("note.flac", 0, 0))
    }

    @Test
    fun `video with dimensions is not audio only`() {
        assertFalse(AudioStagePolicy.isAudioOnly("movie.mp4", 1920, 1080))
        assertFalse(AudioStagePolicy.isAudioOnly("episode.mkv", 1280, 720))
    }

    @Test
    fun `unknown extension with no dimensions is not guessed as audio`() {
        assertFalse(AudioStagePolicy.isAudioOnly("video", 0, 0))
    }
}
