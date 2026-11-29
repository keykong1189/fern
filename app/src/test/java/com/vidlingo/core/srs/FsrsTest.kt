package com.vidlingo.core.srs

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.CardType
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.ReviewCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsTest {

    private val fsrs = Fsrs()
    private val now = 1_700_000_000_000L

    private fun newCard(id: String) = ReviewCard(
        id = id,
        type = CardType.WORD,
        front = id,
        back = "meaning",
        mediaItemId = "m1",
        clipStartMs = 0L,
        clipEndMs = 1_000L,
        contextSentence = "sample sentence",
        dueAt = now,
        state = CardState.NEW,
    )

    private fun reviewedCard(id: String) = newCard(id).copy(
        state = CardState.REVIEW,
        stability = 6.0,
        difficulty = 5.0,
        reps = 3,
        lastReviewAt = now - 6 * Fsrs.DAY_MS,
    )

    @Test
    fun `four ratings on NEW card initialize S and D and order due dates`() {
        val again = fsrs.schedule(newCard("again"), Rating.AGAIN, now)
        val hard = fsrs.schedule(newCard("hard"), Rating.HARD, now)
        val good = fsrs.schedule(newCard("good"), Rating.GOOD, now)
        val easy = fsrs.schedule(newCard("easy"), Rating.EASY, now)

        assertEquals(fsrs.initStability(1), again.stability, 1e-9)
        assertEquals(fsrs.initStability(2), hard.stability, 1e-9)
        assertEquals(fsrs.initStability(3), good.stability, 1e-9)
        assertEquals(fsrs.initStability(4), easy.stability, 1e-9)
        assertEquals(fsrs.initDifficulty(3), good.difficulty, 1e-9)

        // Again/Hard 的初始稳定度都不足 1.5 天，按天取整后会同为 1 天，属正常。
        assertTrue(again.dueAt <= hard.dueAt)
        assertTrue(hard.dueAt < good.dueAt)
        assertTrue(good.dueAt < easy.dueAt)

        assertEquals(CardState.LEARNING, again.state)
        assertEquals(CardState.REVIEW, easy.state)
        assertEquals(1, again.lapses)
        assertEquals(1, easy.reps)
    }

    @Test
    fun `four ratings on REVIEW card use elapsed time and update S D`() {
        val again = fsrs.schedule(reviewedCard("again"), Rating.AGAIN, now)
        val hard = fsrs.schedule(reviewedCard("hard"), Rating.HARD, now)
        val good = fsrs.schedule(reviewedCard("good"), Rating.GOOD, now)
        val easy = fsrs.schedule(reviewedCard("easy"), Rating.EASY, now)

        // R(t=6,S=6) = 0.9；Again 后稳定度不得超过原值（4.5 的 min 约束）。
        assertTrue(again.stability <= 6.0)
        assertTrue(again.stability >= FsrsWeights.DEFAULT.sMin)
        assertTrue(good.stability > 6.0)
        assertTrue(easy.stability > good.stability)
        assertTrue(hard.stability >= 6.0)
        assertTrue(hard.stability <= good.stability)

        assertTrue(easy.difficulty < good.difficulty)
        assertTrue(good.difficulty < hard.difficulty)
        assertTrue(hard.difficulty < again.difficulty)

        assertEquals(4, good.reps)
        assertEquals(1, again.lapses) // reviewedCard 初始 lapses=0
        assertEquals(CardState.LEARNING, again.state)
        assertEquals(CardState.REVIEW, good.state)
        assertTrue(again.dueAt >= now + Fsrs.DAY_MS)
    }

    @Test
    fun `official fsrs 4 dot 5 curve keeps R at S equal to 0 point 9`() {
        // 4.5 曲线 R(t,S)=(1+19t/81S)^(-0.5)：t=S 时 (1+19/81)^(-0.5)=0.9 精确成立；
        // 用区间断言规避浮点末位差异。
        assertTrue(fsrs.retrievability(6.0, 6.0) in 0.89..0.91)
        assertTrue(fsrs.retrievability(10.0, 10.0) in 0.89..0.91)
        // t≠S 时 4.5 的遗忘比 4.0 慢：t=2S 时 0.825028 > 4.0 的 0.818182
        assertTrue(fsrs.retrievability(12.0, 6.0) > 0.824)
        assertTrue(fsrs.retrievability(12.0, 6.0) < 0.826)
    }

    @Test
    fun `desired retention changes interval`() {
        val s = 10.0
        val low = fsrs.intervalDays(s, 0.8f)
        val mid = fsrs.intervalDays(s, 0.9f)
        val high = fsrs.intervalDays(s, 0.95f)
        assertTrue(low > mid)
        assertTrue(mid > high)
        assertEquals(s, mid, 1e-3) // 保留：t=S 时反解间隔精确为 S
        // 4.5 官方曲线在非默认保留率下的间隔（4.0 分别是 22.50 / 4.74，已废弃）
        assertTrue("I(10,0.8)=$low 应约 23.98", low in 23.9..24.0)
        assertTrue("I(10,0.95)=$high 应约 4.61", high in 4.6..4.7)
    }

    @Test
    fun `new card dueAt follows requested retention`() {
        val low = fsrs.schedule(newCard("low"), Rating.GOOD, now, 0.8f)
        val high = fsrs.schedule(newCard("high"), Rating.GOOD, now, 0.95f)
        assertTrue(low.dueAt > high.dueAt)
    }

    @Test
    fun `seven day simulation spreads due dates and grows intervals`() {
        val ratings = listOf(Rating.AGAIN, Rating.HARD, Rating.GOOD, Rating.EASY)
        val graded = (0 until 12).map { i ->
            fsrs.schedule(newCard("c$i"), ratings[i % 4], now, 0.9f)
        }
        assertTrue(graded.all { it.dueAt > now })
        val distinctDays = graded.map { (it.dueAt - now) / Fsrs.DAY_MS }.toSet().size
        assertTrue("到期日应有分布，实际 $distinctDays", distinctDays >= 3)

        val easyDue = graded[3].dueAt
        val againDue = graded[0].dueAt
        assertTrue(easyDue > againDue)

        // 第二次复习：同一张卡连续 Good，间隔应继续增长。
        val first = fsrs.schedule(newCard("grow"), Rating.GOOD, now, 0.9f)
        val second = fsrs.schedule(first.copy(lastReviewAt = now), Rating.GOOD, first.dueAt, 0.9f)
        assertTrue(second.dueAt > first.dueAt)
        assertTrue(second.stability > first.stability)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid retention throws`() {
        fsrs.intervalDays(1.0, 1.5f)
    }
}
