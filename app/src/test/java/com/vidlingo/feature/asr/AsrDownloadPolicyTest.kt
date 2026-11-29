package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AsrDownloadPolicyTest {
    private val pending = 1
    private val running = 2
    private val paused = 3
    private val success = 4
    private val failed = 5

    private fun resolve(
        downloaded: Boolean = false,
        status: Int?,
        soFar: Long = 0,
        total: Long = 0,
        reason: String? = null,
        lastChange: Long = 1_000L,
        now: Long = 2_000L,
    ) = AsrDownloadPolicy.resolve(
        downloaded, status, soFar, total, reason, lastChange, now,
        pending, running, paused, success, failed,
    )

    @Test
    fun `pending with no bytes shows connecting`() {
        assertEquals(AsrDownloadPhase.CONNECTING, resolve(status = pending).phase)
        assertEquals("连接中…", resolve(status = pending).phase.displayLabel())
    }

    @Test
    fun `pending stuck for 20s times out with retry hint`() {
        val r = resolve(status = pending, lastChange = 0L, now = AsrDownloadPolicy.CONNECT_TIMEOUT_MS)
        assertEquals(AsrDownloadPhase.TIMED_OUT, r.phase)
        assertNotNull(r.errorReason)
        assertTrue(r.phase.displayLabel(r.errorReason).contains("重试"))
    }

    @Test
    fun `running with total shows percent, never caps at 100`() {
        val r = resolve(status = running, soFar = 45, total = 100)
        assertEquals(AsrDownloadPhase.DOWNLOADING, r.phase)
        assertEquals(45, r.progress)
        assertEquals("下载中", r.phase.displayLabel())
    }

    @Test
    fun `running with no total shows connecting not stuck at 0 percent`() {
        assertEquals(AsrDownloadPhase.DOWNLOADING, resolve(status = running, soFar = 10, total = 0).phase)
        assertEquals(0, resolve(status = running, soFar = 10, total = 0).progress)
    }

    @Test
    fun `running stuck for 60s times out`() {
        val r = resolve(status = running, total = 100, soFar = 10, lastChange = 0L, now = AsrDownloadPolicy.STALL_TIMEOUT_MS)
        assertEquals(AsrDownloadPhase.TIMED_OUT, r.phase)
    }

    @Test
    fun `failed exposes readable reason`() {
        val r = resolve(status = failed, reason = "HTTP 404")
        assertEquals(AsrDownloadPhase.FAILED, r.phase)
        assertTrue(r.phase.displayLabel(r.errorReason).contains("HTTP 404"))
    }

    @Test
    fun `downloaded file wins over stale manager row`() {
        val r = resolve(downloaded = true, status = failed)
        assertEquals(AsrDownloadPhase.SUCCESS, r.phase)
        assertEquals(100, r.progress)
    }

    @Test
    fun `no manager row means idle`() {
        assertEquals(AsrDownloadPhase.IDLE, resolve(status = null).phase)
    }
}
