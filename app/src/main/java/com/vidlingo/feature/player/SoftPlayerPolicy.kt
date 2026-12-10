package com.vidlingo.feature.player

/**
 * v3.9 播放器纯策略：A-B 两段选点 + 菜单去重判定。
 * 无 Android/Compose 依赖，供 JVM 单测。
 */
object SoftPlayerPolicy {

    enum class AbStep { SET_A, SET_B, CLEAR }

    /** 有区间时清除；已设 A 点时选 B；否则设 A。 */
    fun nextAbStep(hasAnchor: Boolean, hasLoop: Boolean): AbStep = when {
        hasLoop -> AbStep.CLEAR
        hasAnchor -> AbStep.SET_B
        else -> AbStep.SET_A
    }

    /** 用当前句终点或当前位置作为 B 点；始终保证 B > A。 */
    fun resolveB(anchorMs: Long, cueEndMs: Long?, currentMs: Long): Long {
        val candidate = maxOf(cueEndMs ?: Long.MIN_VALUE, currentMs)
        return if (candidate > anchorMs) candidate else anchorMs + 1L
    }

    /** 高级设置里「字幕脚本」与「编辑字幕」重复指向 SCRIPT，只允许保留一个。 */
    fun hasDuplicateScriptEntry(labels: List<String>): Boolean =
        labels.count { it == "字幕脚本" || it == "编辑字幕" || it == "自动分段" } > 1

    /** 离线分析必须由 analyze() 触发 LocalFallback，UI 才显示 OfflineBasic 而非空 Idle。 */
    fun shouldRequestAnalysis(isOnline: Boolean): Boolean = true
}
