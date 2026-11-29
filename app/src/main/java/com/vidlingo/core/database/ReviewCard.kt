package com.vidlingo.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CardType { WORD, SENTENCE }
enum class CardState { NEW, LEARNING, REVIEW }
enum class Rating { AGAIN, HARD, GOOD, EASY }

@Entity(tableName = "review_cards")
data class ReviewCard(
    @PrimaryKey val id: String,
    val type: CardType,
    val front: String,
    val back: String,
    val mediaItemId: String,
    val clipStartMs: Long,
    val clipEndMs: Long,
    val contextSentence: String,
    val easeFactor: Float = 2.5f,
    val interval: Int = 0,
    val repetitions: Int = 0,
    val dueAt: Long,
    val lapses: Int = 0,
    val state: CardState = CardState.NEW,
    /** 来源：analysis / cloze / dictation / manual */
    val source: String = "",

    // ── FSRS-4.5 状态（版本 3 新增；迁移自 SM-2，见 Sm2ToFsrs 推导）─────────
    /** 稳定度 S（天）：可提取性降到目标保留率时的天数。0 表示尚未初始化。 */
    val stability: Double = 0.0,
    /** 难度 D ∈ [1,10]。0 表示尚未初始化。 */
    val difficulty: Double = 0.0,
    /** FSRS 复习次数（承接 SM-2 repetitions 语义）。 */
    val reps: Int = 0,
    /** 上次复习时间；迁移时由 dueAt - interval * DAY_MS 反推。 */
    val lastReviewAt: Long = 0L,
    // 注：easeFactor / interval / repetitions 保留为 SM-2 历史快照，不再参与调度。
)
