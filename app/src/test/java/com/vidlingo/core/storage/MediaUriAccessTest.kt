package com.vidlingo.core.storage

import java.io.Closeable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaUriAccessTest {

    private class FakeCloseable : Closeable {
        var closed = false
        override fun close() { closed = true }
    }

    @Test
    fun `readable uri is not invalid and closes descriptor`() {
        val descriptor = FakeCloseable()
        val errors = mutableListOf<Pair<String, Throwable>>()
        val invalid = MediaUriAccess.isInvalid(
            uri = "content://media/external/video/media/1",
            open = { descriptor },
            onError = { uri, error -> errors += uri to error },
        )
        assertEquals(false, invalid)
        assertTrue(descriptor.closed)
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `null descriptor means invalid without error log`() {
        val errors = mutableListOf<Pair<String, Throwable>>()
        val invalid = MediaUriAccess.isInvalid(
            uri = "content://media/external/video/media/2",
            open = { null },
            onError = { uri, error -> errors += uri to error },
        )
        assertEquals(true, invalid)
        assertTrue(errors.isEmpty())
    }

    @Test
    fun `security exception means invalid and is reported`() {
        val uri = "content://media/external/video/media/3"
        val boom = SecurityException("Permission denial")
        val errors = mutableListOf<Pair<String, Throwable>>()
        val invalid = MediaUriAccess.isInvalid(
            uri = uri,
            open = { throw boom },
            onError = { reportedUri, error -> errors += reportedUri to error },
        )
        assertEquals(true, invalid)
        assertEquals(1, errors.size)
        assertEquals(uri, errors[0].first)
        assertEquals(boom, errors[0].second)
    }
}
