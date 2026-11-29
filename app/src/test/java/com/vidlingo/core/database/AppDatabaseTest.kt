package com.vidlingo.core.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class AppDatabaseTest {
    @Test
    fun `database keeps version 1 identity after bootstrap removal`() {
        assertEquals("vidlingo.db", AppDatabase.DATABASE_NAME)
        assertTrue(Modifier.isAbstract(AppDatabase::class.java.modifiers))
    }

    @Test
    fun `MediaItem carries SAF uri and learning defaults`() {
        val item = MediaItem(uri = "content://com.android.providers.media/1", displayName = "a.mp4")
        assertTrue(item.id.isNotBlank())
        assertEquals(0L, item.durationMs)
        assertEquals(0, item.width)
        assertEquals(0L, item.lastPositionMs)
        assertNull(item.subtitleTrackId)
    }
}
