package com.vidlingo.core.media

import com.vidlingo.core.database.MediaItem
import com.vidlingo.core.database.MediaSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackUriResolverTest {
    private val localContent = "content://com.android.externalstorage.documents/document/primary%3ADownload%2Fre.mp4"

    @Test
    fun `local media keeps content scheme`() {
        val item = MediaItem(uri = localContent, displayName = "re.mp4")
        assertEquals(localContent, PlaybackUriResolver.resolve(item))
        assertTrue(PlaybackUriResolver.isContent(localContent))
        assertFalse(PlaybackUriResolver.isHttp(localContent))
    }

    @Test
    fun `network media uses videoUrl`() {
        val item = MediaItem(
            uri = "https://www.w3schools.com/html/mov_bbb.mp4",
            videoUrl = "https://www.w3schools.com/html/mov_bbb.mp4",
            displayName = "bbb",
            sourceType = MediaSourceType.NETWORK,
        )
        assertTrue(PlaybackUriResolver.isHttp(PlaybackUriResolver.resolve(item)))
    }

    @Test
    fun `network media without http videoUrl falls back to uri`() {
        val item = MediaItem(uri = "file:///tmp/bbb.mp4", videoUrl = "", displayName = "bbb", sourceType = MediaSourceType.NETWORK)
        assertEquals("file:///tmp/bbb.mp4", PlaybackUriResolver.resolve(item))
    }
}
