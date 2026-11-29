package com.vidlingo.core.ui

/**
 * v3.5.2 紧凑排版基线（纯 Kotlin，便于 JVM 单测锁定不变量）。
 *
 * 核心：视觉尺寸与点击热区分离——图标/胶囊/卡片的**视觉**回归精致小巧，
 * 但可点击控件的**命中区**仍 ≥48dp。禁止再把有背景容器直接 heightIn(48) 撑大。
 */
object CompactLayoutPolicy {
    /** 透明命中区下限（dp），与 Material3 触控规范一致。 */
    const val HitTargetDp: Int = 48

    // 视觉尺寸基线（dp / sp），均显著小于命中区。
    const val BottomNavIconDp: Int = 22
    const val BottomNavTextSp: Int = 10
    const val DeckIconDp: Int = 20
    const val DeckToolIconDp: Int = 18
    const val CategoryChipIconDp: Int = 13
    const val CategoryChipTextSp: Int = 11
    const val CategoryChipPadVerticalDp: Int = 5

    /** 视觉尺寸必须小于命中区——这是"消肿但不牺牲可点性"的核心约束。 */
    fun visualFitsHit(visualDp: Int): Boolean = visualDp < HitTargetDp
}
