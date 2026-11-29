package com.vidlingo.core.srs

import com.vidlingo.core.database.CardState
import com.vidlingo.core.database.Rating
import com.vidlingo.core.database.ReviewCard
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * FSRS-4.5 调度核心（纯 Kotlin，无 Android 依赖，可 JVM 单测）。
 *
 * 遗忘曲线（fsrs4anki 官方 FSRS-4.5，2026-11-27 起启用）：
 *   R(t,S) = (1 + 19t/(81S))^(-1/2)
 *   I(S,r) = (81/19)·S·(r^(-2) - 1)
 * 来源：https://github.com/open-spaced-repetition/ts-fsrs/blob/main/packages/fsrs/src/models/fsrs-4dot5/
 *       constants.ts 中的 FSRS4Dot5_FACTOR = 19/81、FSRS4Dot5_DECAY = 0.5。
 * 旧的 FSRS-4.0 曲线 R(t,S)=(1+t/(9S))^(-1) / I=9S(1/r-1) 已废弃。
 * 两条曲线在 t=S 时 R 都精确为 0.9（故 S 语义与迁移映射不变），
 * 但 t≠S 的 R 与非默认保留率的间隔不同；权重同为 4.5 的 17 个值，不随曲线改变。
 *
 * 状态更新公式来自 ts-fsrs v3.5.3 / fsrs4anki FSRS-4.5 参考实现：
 *   S₀(G) = w[G-1]
 *   D₀(G) = clamp(w4 - (G-3)·w5, 1, 10)
 *   R(t,S) = (1 + 19t/(81S))^(-1/2)
 *   S'_recall = S · (1 + e^w8 · (11-D) · S^(-w9) · (e^((1-R)·w10) - 1) · HW · EW)
 *       HW = w15 当 G=Hard，否则 1；EW = w16 当 G=Easy，否则 1
 *   S'_forget = min(w11 · D^(-w12) · ((S+1)^w13 - 1) · e^((1-R)·w14), S)
 *   D' = clamp(w7·w4 + (1-w7)·(D - w6·(G-3)), 1, 10)
 */
class Fsrs(private val weights: FsrsWeights = FsrsWeights.DEFAULT) {

    companion object {
        const val DAY_MS = 86_400_000L
        const val DEFAULT_DESIRED_RETENTION = 0.9f

        /** FSRS-4.5 遗忘曲线常量，来源 ts-fsrs FSRS4Dot5_FACTOR / FSRS4Dot5_DECAY。 */
        const val CURVE_FACTOR = 19.0 / 81.0
        const val CURVE_DECAY = 0.5
    }

    /** 四档评分映射：Again=1 / Hard=2 / Good=3 / Easy=4（FSRS 的 G）。 */
    fun grade(rating: Rating): Int = when (rating) {
        Rating.AGAIN -> 1
        Rating.HARD -> 2
        Rating.GOOD -> 3
        Rating.EASY -> 4
    }

    fun initStability(g: Int): Double =
        weights.w[g - 1].coerceIn(weights.sMin, weights.sMax)

    fun initDifficulty(g: Int): Double =
        (weights.w[4] - (g - 3) * weights.w[5]).coerceIn(weights.dMin, weights.dMax)

    /** FSRS-4.5：R(t,S) = (1 + 19t/(81S))^(-0.5)，t 为距上次复习天数。 */
    fun retrievability(elapsedDays: Double, stability: Double): Double {
        val s = stability.coerceAtLeast(weights.sMin)
        val t = elapsedDays.coerceAtLeast(0.0)
        return (1.0 + CURVE_FACTOR * t / s).pow(-CURVE_DECAY)
    }

    /**
     * 给定目标保留率 r 反解下次复习间隔（天）。
     * R = (1 + F·t/S)^(-D) 令 t=I 反解：I = S/F · (r^(-1/D) - 1)
     * 代入 F=19/81、D=0.5 得 I = (81/19)·S·(r^(-2) - 1)。
     * r=0.9 时 (81/19)·(1/0.81-1) = 1，故 I(S,0.9) 精确等于 S。
     */
    fun intervalDays(stability: Double, desiredRetention: Float): Double {
        require(desiredRetention in 0.01f..1.0f) { "目标保留率必须在 (0,1] 内" }
        val s = stability.coerceAtLeast(weights.sMin)
        val r = desiredRetention.toDouble()
        return s / CURVE_FACTOR * (r.pow(-1.0 / CURVE_DECAY) - 1.0)
    }

    /** 成功回忆（G=Hard/Good/Easy）后的稳定度。 */
    fun nextRecallStability(d: Double, s: Double, r: Double, g: Int): Double {
        val hardPenalty = if (g == grade(Rating.HARD)) weights.w[15] else 1.0
        val easyBound = if (g == grade(Rating.EASY)) weights.w[16] else 1.0
        val growth = exp(weights.w[8]) *
            (11.0 - d) *
            s.pow(-weights.w[9]) *
            (exp((1.0 - r) * weights.w[10]) - 1.0) *
            hardPenalty * easyBound
        val next = s * (1.0 + growth)
        // FSRS-4.5 起稳定度下限为 sMin；上限用权重模型边界。
        return next.coerceIn(weights.sMin, weights.sMax)
    }

    /** 遗忘（G=Again）后的稳定度；4.5 的 min(next, S) 防止「越错越稳」。 */
    fun nextForgetStability(d: Double, s: Double, r: Double): Double {
        val next = weights.w[11] *
            d.pow(-weights.w[12]) *
            ((s + 1.0).pow(weights.w[13]) - 1.0) *
            exp((1.0 - r) * weights.w[14])
        return minOf(next, s).coerceIn(weights.sMin, weights.sMax)
    }

    /** 难度更新：先按评分调整，再向难度基线 w4 均值回归。 */
    fun nextDifficulty(d: Double, g: Int): Double {
        val adjusted = d - weights.w[6] * (g - 3)
        val reverted = weights.w[7] * weights.w[4] + (1.0 - weights.w[7]) * adjusted
        return reverted.coerceIn(weights.dMin, weights.dMax)
    }

    /**
     * 对一张卡评分并生成新的调度状态。
     * - 新卡/迁移时 S、D 仍为 0：用 S₀(G)/D₀(G) 初始化。
     * - 已复习卡：用 elapsed = now - lastReviewAt 算 R，再走 FSRS 更新。
     * - SM-2 旧字段（easeFactor/interval/repetitions）保留为迁移历史快照，不再参与调度。
     */
    fun schedule(
        card: ReviewCard,
        rating: Rating,
        nowMs: Long,
        desiredRetention: Float = DEFAULT_DESIRED_RETENTION,
    ): ReviewCard {
        val g = grade(rating)
        val isNew = card.state == CardState.NEW || card.stability <= 0.0 || card.difficulty <= 0.0
        val s: Double
        val d: Double
        if (isNew) {
            s = initStability(g)
            d = initDifficulty(g)
        } else {
            val elapsedDays = ((nowMs - card.lastReviewAt).coerceAtLeast(0L)).toDouble() / DAY_MS
            val r = retrievability(elapsedDays, card.stability)
            s = if (g == grade(Rating.AGAIN)) {
                nextForgetStability(card.difficulty, card.stability, r)
            } else {
                nextRecallStability(card.difficulty, card.stability, r, g)
            }
            d = nextDifficulty(card.difficulty, g)
        }
        val interval = intervalDays(s, desiredRetention).roundToInt().coerceAtLeast(1)
        return card.copy(
            stability = s,
            difficulty = d,
            reps = card.reps + 1,
            lapses = card.lapses + if (g == grade(Rating.AGAIN)) 1 else 0,
            state = if (g == grade(Rating.AGAIN)) CardState.LEARNING else CardState.REVIEW,
            lastReviewAt = nowMs,
            dueAt = nowMs + interval * DAY_MS,
        )
    }
}
