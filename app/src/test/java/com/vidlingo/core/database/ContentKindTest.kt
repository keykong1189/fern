package com.vidlingo.core.database

import org.junit.Assert.assertEquals
import org.junit.Test

/** v2.0 播放形态判定：只按宽高，宽高未知一律长视频。 */
class ContentKindTest {
    @Test
    fun `portrait dimensions map to short drama`() {
        assertEquals(ContentKind.SHORT_DRAMA, ContentKind.fromDimensions(1080, 1920))
        assertEquals(ContentKind.SHORT_DRAMA, ContentKind.fromDimensions(720, 1280))
    }

    @Test
    fun `landscape square and unknown dimensions map to long form`() {
        assertEquals(ContentKind.LONG_FORM, ContentKind.fromDimensions(1920, 1080))
        assertEquals(ContentKind.LONG_FORM, ContentKind.fromDimensions(1080, 1080))
        assertEquals(ContentKind.LONG_FORM, ContentKind.fromDimensions(0, 0))
        assertEquals(ContentKind.LONG_FORM, ContentKind.fromDimensions(1080, 0))
    }

    @Test
    fun `default media item is long form`() {
        assertEquals(ContentKind.LONG_FORM, MediaItem(uri = "content://x", displayName = "x").contentKind)
    }
}
