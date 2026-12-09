package com.vidlingo.core.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskProgressPolicyTest {
    @Test
    fun `idle and all terminal phases never render progress`() {
        listOf(
            TaskPhase.IDLE, TaskPhase.SUCCEEDED, TaskPhase.FAILED,
            TaskPhase.TIMED_OUT, TaskPhase.CANCELLED,
        ).forEach { phase ->
            val p = TaskProgress(phase, 42, "x")
            assertFalse("phase=$phase must not render", p.isVisible)
        }
    }

    @Test
    fun `only running renders progress`() {
        assertTrue(TaskProgress(TaskPhase.RUNNING, 30, "识别中").isVisible)
    }

    @Test
    fun `timeout hits exactly at 30s with no progress`() {
        assertFalse(TaskProgressPolicy.isTimedOut(29_999L, 0L))
        assertTrue(TaskProgressPolicy.isTimedOut(30_000L, 0L))
        assertTrue(TaskProgressPolicy.isTimedOut(45_000L, 10_000L))
    }

    @Test
    fun `fresh progress stays running, stale progress times out`() {
        assertEquals(TaskPhase.RUNNING, TaskProgressPolicy.runningPhase(10_000L, 9_000L))
        assertEquals(TaskPhase.TIMED_OUT, TaskProgressPolicy.runningPhase(40_000L, 9_000L))
    }

    @Test
    fun `100 percent finalizing gets longer timeout`() {
        // 100% 后仍在精修/写库，30s 不能误判卡死。
        assertFalse(TaskProgressPolicy.isTimedOut(60_000L, 0L, 100))
        assertTrue(TaskProgressPolicy.isTimedOut(180_000L, 0L, 100))
        assertEquals(
            TaskPhase.RUNNING,
            TaskProgressPolicy.runningPhase(60_000L, 0L, 100),
        )
        // 非 100% 仍按 30s 判定。
        assertTrue(TaskProgressPolicy.isTimedOut(60_000L, 0L, 99))
    }

    @Test
    fun `terminal phases are classified as terminal`() {
        assertTrue(TaskPhase.SUCCEEDED.isTerminal)
        assertTrue(TaskPhase.FAILED.isTerminal)
        assertTrue(TaskPhase.TIMED_OUT.isTerminal)
        assertTrue(TaskPhase.CANCELLED.isTerminal)
        assertFalse(TaskPhase.IDLE.isTerminal)
        assertFalse(TaskPhase.RUNNING.isTerminal)
    }
}
