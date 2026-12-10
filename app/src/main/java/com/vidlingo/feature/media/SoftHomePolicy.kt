package com.vidlingo.feature.media

/** v3.9 Phase 2：首页纯布局/文案策略，便于 JVM 单测。 */
object SoftHomePolicy {
    /** v3.9：所有视频卡片统一尺寸，横竖屏源只影响封面裁切，不影响卡片高度。 */
    const val CARD_HEIGHT_DP = 184
    const val COVER_HEIGHT_DP = 112
    const val CARD_RADIUS_DP = 30

    fun cardHeightDp(): Int = CARD_HEIGHT_DP
    fun coverHeightDp(): Int = COVER_HEIGHT_DP
    fun cardRadiusDp(): Int = CARD_RADIUS_DP

    /** 按列数分行；单列时不额外拆行。 */
    fun <T> rows(items: List<T>, columns: Int): List<List<T>> {
        if (items.isEmpty()) return emptyList()
        val cols = columns.coerceAtLeast(1)
        return if (cols == 1) listOf(items) else items.chunked(cols)
    }

    /** 奇数行末位补位数量，避免单个视频被 weight(1f) 撑满整行。 */
    fun missingInRow(rowSize: Int, columns: Int): Int =
        (columns.coerceAtLeast(1) - rowSize).coerceAtLeast(0)

    fun goalRemaining(done: Int, total: Int): Int = (total - done).coerceAtLeast(0)

    fun orientationLabel(landscape: Boolean): String =
        if (landscape) "16:9 横屏源" else "9:16 竖屏源"
}
