package com.vidlingo.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackLifecycleTrackerTest {

    private class FakeActions(playing: Boolean = true) : PlaybackLifecycleActions {
        private var currentPlaying = playing
        override val isPlaying: Boolean get() = currentPlaying
        var pauseCount = 0
        var resumeCount = 0
        var saveCount = 0
        var releaseCount = 0

        override fun pause() {
            pauseCount++
            currentPlaying = false
        }

        override fun resume() {
            resumeCount++
            currentPlaying = true
        }

        override fun savePosition() { saveCount++ }

        override fun stopAndRelease() {
            releaseCount++
            currentPlaying = false
        }
    }

    @Test
    fun `host stop pauses playing video and saves position`() {
        val actions = FakeActions(playing = true)
        val tracker = PlaybackLifecycleTracker(actions)

        tracker.onHostStop()

        assertEquals(1, actions.pauseCount)
        assertEquals(1, actions.saveCount)
        assertEquals(0, actions.releaseCount)
        assertFalse(actions.isPlaying)
    }

    @Test
    fun `host start resumes only when playback was active before stop`() {
        val playing = FakeActions(playing = true)
        val playingTracker = PlaybackLifecycleTracker(playing)
        playingTracker.onHostStop()
        playingTracker.onHostStart()
        assertEquals(1, playing.resumeCount)
        assertTrue(playing.isPlaying)

        val paused = FakeActions(playing = false)
        val pausedTracker = PlaybackLifecycleTracker(paused)
        pausedTracker.onHostStop()
        pausedTracker.onHostStart()
        assertEquals(0, paused.resumeCount)
    }

    @Test
    fun `exit after background still releases player exactly once`() {
        val actions = FakeActions(playing = true)
        val tracker = PlaybackLifecycleTracker(actions)

        tracker.onHostStop()
        tracker.onExit()
        tracker.onExit()
        tracker.onHostStart()

        assertEquals(1, actions.releaseCount)
        assertEquals(2, actions.saveCount) // 后台一次 + 退出一次
        assertEquals(0, actions.resumeCount)
    }

    @Test
    fun `deleting current media stops playback but deleting other media does not`() {
        val actions = FakeActions(playing = true)
        val tracker = PlaybackLifecycleTracker(actions)

        tracker.onMediaRemoved("other", "current")
        assertEquals(0, actions.releaseCount)

        tracker.onMediaRemoved("current", "current")
        assertEquals(1, actions.releaseCount)
        assertFalse(actions.isPlaying)
    }

    @Test
    fun `stale screen disposal does not release newly prepared player`() {
        val actions = FakeActions(playing = true)
        val tracker = PlaybackLifecycleTracker(actions)

        tracker.onNewPlayback() // 新视频 prepare
        tracker.onExit(mediaId = "old", currentMediaId = "new")

        assertEquals(0, actions.releaseCount)
        assertTrue(actions.isPlaying)
    }
}
