package com.vidlingo.core.srs

import com.vidlingo.core.database.CardState

/** 迁移输入：只取版本 2 review_cards 中与 SM-2 有关的列。 */
data class LegacySm2Card(
    val id: String,
    val easeFactor: Float,
    val intervalDays: Int,
    val repetitions: Int,
    val dueAt: Long,
    val lapses: Int,
    val state: CardState,
)

/** 迁移输出：版本 3 新增的四个 FSRS 列（dueAt/lapses/state 原样保留）。 */
data class FsrsMigrationFields(
    val stability: Double,
    val difficulty: Double,
    val reps: Int,
    val lastReviewAt: Long,
)

/**
 * SM-2 → FSRS-4.5 初始状态映射（迁移 2→3 使用）。
 *
 * ── 推导 1：stability S ──────────────────────────────────────────
 * FSRS 把 S 定义为「可提取性降到目标保留率时的天数」。
 * 按官方 FSRS-4.5 曲线 R(t,S) = (1 + 19t/(81S))^(-1/2)：
 *     R(S,S) = (1 + 19/81)^(-1/2) = (100/81)^(-1/2) = 9/10 = 0.9
 * 即 S 正好对应 90% 保留率时的间隔。旧 4.0 曲线 R=(1+t/9S)^(-1) 已废弃，
 * 但两条曲线在 t=S 处均为 0.9，故本映射的 S/D 与 dueAt 不受曲线切换影响。
 * SM-2 的 interval I 是调度器选出的「下次应复习的天数」，语义上就是同一个
 * 遗忘边界，因此直接取：
 *     S = clamp(I, sMin, sMax)
 * 新卡 I=0、没有历史间隔，取 Good 的初始稳定度作为中性起点：
 *     S = S₀(Good) = w[2]
 * （首次评分时 Fsrs.schedule() 会用 S₀(G) 重新初始化，此处只是占位合理值。）
 *
 * ── 推导 2：difficulty D ─────────────────────────────────────────
 * SM-2 的 ease factor EF ∈ [1.3, 2.5]，默认 2.5；越大越容易。
 * FSRS 的 difficulty D ∈ [1,10]，难度基线 D₀(Good)=w[4]（均值回归锚点）。
 * 取两个锚点做线性插值：
 *     EF = 2.5 (SM-2 默认)  → D = w[4]   (FSRS 默认难度)
 *     EF = 1.3 (SM-2 下限)  → D = 10     (最难)
 * 归一化 e = (2.5 - EF) / (2.5 - 1.3) ∈ [0,1]，于是
 *     D = w[4] + e · (10 - w[4])
 * EF > 2.5（多次 Easy 累积）时外推得到 D < w[4]，再 clamp 到 [1,10]。
 *
 * ── 推导 3：lastReviewAt ────────────────────────────────────────
 * SM-2 调度规则为 dueAt = reviewAt + interval · DAY_MS，
 * 反解得 reviewAt = max(0, dueAt - interval · DAY_MS)。
 * 新卡没有复习记录，记 0。
 *
 * ── 推导 4：其余字段 ────────────────────────────────────────────
 * reps      = SM-2 repetitions（成功复习次数，语义一致）
 * lapses    = 原值保留（复习历史不丢）
 * state     = 原值保留（NEW/LEARNING/REVIEW 三个状态两个算法通用）
 * dueAt     = 原值保留（硬性要求：迁移前后到期时间不变）
 * SM-2 的 easeFactor / interval / repetitions 列在版本 3 中保留为历史快照，
 * 不再参与调度，方便回溯核对。
 */
object Sm2ToFsrs {

    const val SM2_EF_DEFAULT = 2.5
    const val SM2_EF_MIN = 1.3f

    fun map(card: LegacySm2Card, weights: FsrsWeights = FsrsWeights.DEFAULT): FsrsMigrationFields {
        val w = weights.w
        val stability = if (card.state == CardState.NEW || card.intervalDays <= 0) {
            w[2].coerceIn(weights.sMin, weights.sMax)
        } else {
            card.intervalDays.toDouble().coerceIn(weights.sMin, weights.sMax)
        }

        val ef = card.easeFactor.coerceIn(SM2_EF_MIN, 5.0f)
        val normalized = ((SM2_EF_DEFAULT - ef) / (SM2_EF_DEFAULT - SM2_EF_MIN))
            .toDouble().coerceIn(0.0, 1.0)
        val difficulty = (w[4] + normalized * (weights.dMax - w[4]))
            .coerceIn(weights.dMin, weights.dMax)

        val lastReviewAt = if (card.intervalDays > 0) {
            (card.dueAt - card.intervalDays * Fsrs.DAY_MS).coerceAtLeast(0L)
        } else 0L

        return FsrsMigrationFields(
            stability = stability,
            difficulty = difficulty,
            reps = card.repetitions.coerceAtLeast(0),
            lastReviewAt = lastReviewAt,
        )
    }
}
