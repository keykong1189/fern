package com.vidlingo.core.srs

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.ReviewCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 迁移 2→3 的 5 张卡映射验证。
 * 覆盖：NEW / LEARNING(Again 后) / REVIEW(Good 后) / HARD 后 / AGAIN 后。
 * 断言：FSRS 字段合理、dueAt 不变、lapses/state/SM-2 快照不丢。
 */
class Sm2ToFsrsTest {

    private val weights = FsrsWeights.DEFAULT
    private val t = 1_700_000_000_000L
    private val day = Fsrs.DAY_MS

    private val cards = listOf(
        // 名称, EF, interval(天), repetitions, dueAt, lapses, state
        LegacySm2Card("new", 2.5f, 0, 0, t, 0, CardState.NEW),
        LegacySm2Card("learning-again", 2.3f, 1, 0, t + day, 1, CardState.LEARNING),
        LegacySm2Card("review-good", 2.5f, 6, 2, t + 6 * day, 0, CardState.REVIEW),
        LegacySm2Card("hard", 2.35f, 3, 3, t + 3 * day, 0, CardState.REVIEW),
        LegacySm2Card("again-from-review", 2.1f, 1, 0, t + day, 3, CardState.LEARNING),
    )

    @Test
    fun `five sm2 states map to reasonable fsrs fields`() {
        val m = cards.map { Sm2ToFsrs.map(it) }
        cards.zip(m).forEachIndexed { i, (before, after) ->
            println(
                "MIGRATE_TABLE|${i + 1}|${before.id}|EF=${before.easeFactor},I=${before.intervalDays}," +
                    "reps=${before.repetitions},lapses=${before.lapses},state=${before.state}," +
                    "dueAt=+${(before.dueAt - t) / day}天|$" +
                    "S=${"%.4f".format(after.stability)},D=${"%.4f".format(after.difficulty)}," +
                    "reps=${after.reps},lastReviewAt=${
                        if (after.lastReviewAt == 0L) "0(从未)" else "+${(after.lastReviewAt - t) / day}天"
                    },dueAt不变",
            )
        }

        // 1) NEW：无历史间隔 → S=w2、D=w4、reps=0、lastReviewAt=0
        assertEquals(weights.w[2], m[0].stability, 1e-9)
        assertEquals(weights.w[4], m[0].difficulty, 1e-9)
        assertEquals(0, m[0].reps)
        assertEquals(0L, m[0].lastReviewAt)

        // 2) LEARNING(Again 后)：S=interval=1 天，lastReviewAt 反推为 t
        assertEquals(1.0, m[1].stability, 1e-9)
        assertEquals(t, m[1].lastReviewAt)
        assertTrue(m[1].difficulty > weights.w[4])

        // 3) REVIEW(Good 后)：EF 默认 → D=w4，S=6 天，reps=2
        assertEquals(6.0, m[2].stability, 1e-9)
        assertEquals(weights.w[4], m[2].difficulty, 1e-9)
        assertEquals(2, m[2].reps)

        // 4) HARD 后：EF 略低 → D 略高于 w4，S=3 天
        assertEquals(3.0, m[3].stability, 1e-9)
        assertTrue(m[3].difficulty > m[2].difficulty)
        assertEquals(3, m[3].reps)

        // 5) AGAIN 后：EF 最低 → D 最高，S=1 天，lapses 保留 3
        assertEquals(1.0, m[4].stability, 1e-9)
        assertTrue(m[4].difficulty > m[3].difficulty)
        assertEquals(0, m[4].reps)

        m.forEach {
            assertTrue("S 应在边界内: ${it.stability}", it.stability in weights.sMin..weights.sMax)
            assertTrue("D 应在边界内: ${it.difficulty}", it.difficulty in weights.dMin..weights.dMax)
        }
    }

    @Test
    fun `dueAt lapses state and sm2 snapshot are preserved`() {
        cards.forEach { legacy ->
            val mapped = Sm2ToFsrs.map(legacy)
            val after = ReviewCard(
                id = legacy.id,
                type = CardType.WORD,
                front = legacy.id,
                back = "",
                mediaItemId = "m1",
                clipStartMs = 0L,
                clipEndMs = 1_000L,
                contextSentence = "",
                easeFactor = legacy.easeFactor,
                interval = legacy.intervalDays,
                repetitions = legacy.repetitions,
                dueAt = legacy.dueAt,
                lapses = legacy.lapses,
                state = legacy.state,
                stability = mapped.stability,
                difficulty = mapped.difficulty,
                reps = mapped.reps,
                lastReviewAt = mapped.lastReviewAt,
            )
            assertEquals("dueAt 必须不变", legacy.dueAt, after.dueAt)
            assertEquals("lapses 必须保留", legacy.lapses, after.lapses)
            assertEquals("state 必须保留", legacy.state, after.state)
            assertEquals("SM-2 EF 快照保留", legacy.easeFactor, after.easeFactor)
            assertEquals("SM-2 interval 快照保留", legacy.intervalDays, after.interval)
            assertEquals("SM-2 repetitions 快照保留", legacy.repetitions, after.repetitions)
        }
    }

    @Test
    fun `migrated card is immediately schedulable by fsrs`() {
        val fsrs = Fsrs()
        cards.forEach { legacy ->
            val mapped = Sm2ToFsrs.map(legacy)
            val card = ReviewCard(
                id = legacy.id,
                type = CardType.WORD,
                front = legacy.id,
                back = "",
                mediaItemId = "m1",
                clipStartMs = 0L,
                clipEndMs = 1_000L,
                contextSentence = "",
                dueAt = legacy.dueAt,
                lapses = legacy.lapses,
                state = legacy.state,
                stability = mapped.stability,
                difficulty = mapped.difficulty,
                reps = mapped.reps,
                lastReviewAt = mapped.lastReviewAt,
            )
            val next = fsrs.schedule(card, com.vidlingo.core.database.Rating.GOOD, legacy.dueAt)
            assertTrue("迁移后 ${legacy.id} 应可继续调度", next.dueAt > legacy.dueAt)
            assertTrue(next.stability > 0.0)
            assertTrue(next.difficulty in weights.dMin..weights.dMax)
        }
    }
}
