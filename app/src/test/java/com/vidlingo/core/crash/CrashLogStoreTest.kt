package com.vidlingo.core.crash

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ASR 诊断日志必须和崩溃日志一起导出；无关文件不得混入。 */
class CrashLogStoreTest {
    @Test
    fun `crash and diagnostic logs are both exported`() {
        assertTrue(CrashLogStore.isLogFile("crash-20261130-183609.txt"))
        assertTrue(CrashLogStore.isLogFile("diag-asr.txt"))
        assertTrue(CrashLogStore.isLogFile("perf-asr.txt"))
    }

    @Test
    fun `unrelated files are not exported`() {
        assertFalse(CrashLogStore.isLogFile("vidlingo.db"))
        assertFalse(CrashLogStore.isLogFile("diag-20261130-183609.log"))
        assertFalse(CrashLogStore.isLogFile("backup.txt"))
        assertFalse(CrashLogStore.isLogFile("diag-.tmp"))
    }
}
