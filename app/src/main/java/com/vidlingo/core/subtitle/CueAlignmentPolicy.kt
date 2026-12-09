package com.vidlingo.core.subtitle

/**
 * 「对齐字幕」的纯逻辑：只改变**选句用的时刻**，不改 Cue 的时间戳，不写库。
 *
 * ## 逐句锚点（v3.5.7）
 *
 * 用户在听到某句不准的瞬间点按钮，应用记一个锚点：
 *
 * ```
 * CueAnchor(cueStartMs = 当前气泡那句的原时间, mediaMs = 当时播放时刻)
 * ```
 *
 * 多个锚点之间做**分段线性**映射：锚点处精确对齐，锚点之间平滑过渡，
 * 首尾之外沿用最近锚点的固定偏移。于是同一视频里前后快慢不一致时，
 * 用户只需在不准的句子上逐个点一下，不必再选模式、拖时间轴。
 *
 * 单点锚点退化为原来的「整条时间轴平移」，旧调用方无需改动：
 * `effectiveMs(P, offset) == effectiveMs(P, listOf(CueAnchor(0, offset)))`。
 */
data class CueAnchor(
    /** 字幕时间轴上的锚点句起点（未平移的原值）。 */
    val cueStartMs: Long,
    /** 用户认为这句应当出现的媒体播放时刻。 */
    val mediaMs: Long,
) {
    /** 该锚点的平移量，正=字幕延后。 */
    val offsetMs: Long get() = mediaMs - cueStartMs
}

object CueAlignmentPolicy {

    /** 误点保护：单个锚点偏移上限 5 分钟，避免把字幕挪到离谱位置。 */
    const val MAX_OFFSET_MS: Long = 300_000L

    /** 一次点击的结果，供 UI 给准确反馈。 */
    enum class TapResult { ADDED, REMOVED, CLEARED_ALL, NOOP }

    // ---------------------------------------------------------------------
    // 旧单点偏移 API（保留给已有调用方 / 测试）
    // ---------------------------------------------------------------------

    /** 由当前播放时刻与锚点句起点算出偏移；夹在 ±[MAX_OFFSET_MS]。 */
    fun offsetFor(currentMs: Long, anchorCueStartMs: Long): Long =
        (currentMs - anchorCueStartMs).coerceIn(-MAX_OFFSET_MS, MAX_OFFSET_MS)

    /** 选句用的有效时刻。coerceAtLeast 保证负偏移过头时也不会得到负时间。 */
    fun effectiveMs(positionMs: Long, offsetMs: Long): Long =
        effectiveMs(positionMs, listOf(CueAnchor(0L, offsetMs)))

    /** 把 Cue 时间（字幕时间轴）换算回媒体播放时刻，供跳转 / A-B 使用。 */
    fun mediaMs(cueTimeMs: Long, offsetMs: Long): Long =
        mediaMs(cueTimeMs, listOf(CueAnchor(0L, offsetMs)))

    /** 旧调用：已对齐则清除，未对齐则以当前句为锚点重算。 */
    fun toggle(currentOffsetMs: Long, currentMs: Long, anchorCueStartMs: Long?): Long =
        if (currentOffsetMs != 0L) 0L
        else if (anchorCueStartMs == null) 0L
        else offsetFor(currentMs, anchorCueStartMs)

    fun isActive(offsetMs: Long): Boolean = offsetMs != 0L

    // ---------------------------------------------------------------------
    // 逐句锚点 API
    // ---------------------------------------------------------------------

    fun isActive(anchors: List<CueAnchor>): Boolean = anchors.isNotEmpty()

    /** 媒体播放时刻 → 用于选句的字幕时间（锚点间线性插值，两端按最近锚点平移）。 */
    fun effectiveMs(positionMs: Long, anchors: List<CueAnchor>): Long {
        if (anchors.isEmpty()) return positionMs.coerceAtLeast(0L)
        val byMedia = anchors.sortedBy { it.mediaMs }
        val first = byMedia.first()
        val last = byMedia.last()
        if (positionMs <= first.mediaMs) return (positionMs - first.offsetMs).coerceAtLeast(0L)
        if (positionMs >= last.mediaMs) return (positionMs - last.offsetMs).coerceAtLeast(0L)
        for (i in 0 until byMedia.size - 1) {
            val a = byMedia[i]
            val b = byMedia[i + 1]
            if (positionMs in a.mediaMs..b.mediaMs) {
                val span = b.mediaMs - a.mediaMs
                if (span <= 0L) return (positionMs - a.offsetMs).coerceAtLeast(0L)
                val ratio = (positionMs - a.mediaMs).toDouble() / span.toDouble()
                val cueTime = a.cueStartMs + (b.cueStartMs - a.cueStartMs).toDouble() * ratio
                return cueTime.toLong().coerceAtLeast(0L)
            }
        }
        return positionMs.coerceAtLeast(0L)
    }

    /** 字幕时间 → 媒体播放时刻（供跳句 / A-B / 列表点句使用）。 */
    fun mediaMs(cueTimeMs: Long, anchors: List<CueAnchor>): Long {
        if (anchors.isEmpty()) return cueTimeMs.coerceAtLeast(0L)
        val byCue = anchors.sortedBy { it.cueStartMs }
        val first = byCue.first()
        val last = byCue.last()
        if (cueTimeMs <= first.cueStartMs) return (cueTimeMs + first.offsetMs).coerceAtLeast(0L)
        if (cueTimeMs >= last.cueStartMs) return (cueTimeMs + last.offsetMs).coerceAtLeast(0L)
        for (i in 0 until byCue.size - 1) {
            val a = byCue[i]
            val b = byCue[i + 1]
            if (cueTimeMs in a.cueStartMs..b.cueStartMs) {
                val span = b.cueStartMs - a.cueStartMs
                if (span <= 0L) return (cueTimeMs + a.offsetMs).coerceAtLeast(0L)
                val ratio = (cueTimeMs - a.cueStartMs).toDouble() / span.toDouble()
                val media = a.mediaMs + (b.mediaMs - a.mediaMs).toDouble() * ratio
                return media.toLong().coerceAtLeast(0L)
            }
        }
        return cueTimeMs.coerceAtLeast(0L)
    }

    /**
     * 点一次对齐按钮：
     * - 当前句尚未锚定 → 新增锚点；
     * - 当前句已锚定 → 删除该句锚点（最后一条删除即全部恢复）；
     * - 无当前句且已有锚点 → 全部恢复；无当前句且无锚点 → 空操作。
     *
     * 始终按 `cueStartMs` 去重，因此反复点同一句不会堆出重复锚点。
     */
    fun tap(
        anchors: List<CueAnchor>,
        anchorCueStartMs: Long?,
        currentMs: Long,
    ): Pair<List<CueAnchor>, TapResult> {
        if (anchorCueStartMs == null) {
            return if (anchors.isEmpty()) anchors to TapResult.NOOP
            else emptyList<CueAnchor>() to TapResult.CLEARED_ALL
        }
        if (anchors.any { it.cueStartMs == anchorCueStartMs }) {
            val next = anchors.filterNot { it.cueStartMs == anchorCueStartMs }
            return next to if (next.isEmpty()) TapResult.CLEARED_ALL else TapResult.REMOVED
        }
        val offset = offsetFor(currentMs, anchorCueStartMs)
        val media = (anchorCueStartMs + offset).coerceAtLeast(0L)
        val next = (anchors + CueAnchor(anchorCueStartMs, media)).sortedBy { it.cueStartMs }
        return next to TapResult.ADDED
    }
}
