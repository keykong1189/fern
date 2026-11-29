package com.vidlingo.core.subtitle

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleAutoMatcherTest {

    @Test
    fun `matchFileName accepts supported sibling extensions`() {
        assertTrue(SubtitleAutoMatcher.matchFileName("movie.mp4", "movie.srt"))
        assertTrue(SubtitleAutoMatcher.matchFileName("movie.mp4", "movie.vtt"))
        assertTrue(SubtitleAutoMatcher.matchFileName("movie.mp4", "movie.ass"))
    }

    @Test
    fun `matchFileName accepts language qualified names`() {
        assertTrue(SubtitleAutoMatcher.matchFileName("movie.mp4", "movie.zh.srt"))
        assertTrue(SubtitleAutoMatcher.matchFileName("movie.mp4", "movie.en.srt"))
    }

    @Test
    fun `matchFileName is case insensitive`() {
        assertTrue(SubtitleAutoMatcher.matchFileName("MOVIE.MP4", "movie.srt"))
        assertTrue(SubtitleAutoMatcher.matchFileName("movie.mp4", "MOVIE.EN.SRT"))
    }

    @Test
    fun `matchFileName keeps dots in the video base name`() {
        assertTrue(SubtitleAutoMatcher.matchFileName("movie.2024.mkv", "movie.2024.zh.srt"))
        assertTrue(SubtitleAutoMatcher.matchFileName("movie", "movie.srt"))
    }

    @Test
    fun `matchFileName rejects unrelated or malformed names`() {
        assertFalse(SubtitleAutoMatcher.matchFileName("movie.mp4", "movie2.srt"))
        assertFalse(SubtitleAutoMatcher.matchFileName("movie.mp4", "sub.srt"))
        assertFalse(SubtitleAutoMatcher.matchFileName("movie.mp4", "movie.txt"))
        assertFalse(SubtitleAutoMatcher.matchFileName("movie.mp4", "movie.srt.bak"))
        assertFalse(SubtitleAutoMatcher.matchFileName("movie.mp4", "prefix.movie.srt"))
    }
}
