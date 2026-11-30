package com.vidlingo.feature.asr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrDownloadAvailabilityTest {
    @Test
    fun `active download with partial file is not downloaded`() {
        assertFalse(AsrDownloadAvailability.isDownloaded(AsrDownloadStatus.ACTIVE, true, false))
    }

    @Test
    fun `failed download with partial file is not downloaded`() {
        assertFalse(AsrDownloadAvailability.isDownloaded(AsrDownloadStatus.FAILED, true, true))
    }

    @Test
    fun `successful download and preloaded file are usable`() {
        assertTrue(AsrDownloadAvailability.isDownloaded(AsrDownloadStatus.SUCCESS, true, false))
        assertTrue(AsrDownloadAvailability.isDownloaded(AsrDownloadStatus.NONE, false, true))
    }
}
