package com.vidlingo.core.ui.soft

import com.vidlingo.core.ui.WindowSize

/** v3.9：把现有响应式断点映射成 Soft Tactile 的布局模式。 */
enum class SoftLayout {
    /** 手机竖屏：Instagram 式底栏，无选中底色块。 */
    BOTTOM_BAR,

    /** 平板竖屏 / 中等宽度：左侧 Rail + 单列内容。 */
    RAIL_SINGLE,

    /** 平板横屏 / 手机横屏展开：左侧 Rail + 两列内容。 */
    RAIL_TWO_COLUMN,
}

object SoftLayoutPolicy {
    fun forWindowSize(size: WindowSize): SoftLayout = when (size) {
        WindowSize.COMPACT -> SoftLayout.BOTTOM_BAR
        WindowSize.MEDIUM -> SoftLayout.RAIL_SINGLE
        WindowSize.EXPANDED -> SoftLayout.RAIL_TWO_COLUMN
    }

    fun showRail(size: WindowSize): Boolean = forWindowSize(size) != SoftLayout.BOTTOM_BAR

    /** v3.9 Bento：手机两列、平板三列，避免一行只放一个视频。 */
    fun columns(size: WindowSize): Int = when (forWindowSize(size)) {
        SoftLayout.BOTTOM_BAR -> 2
        SoftLayout.RAIL_SINGLE -> 2
        SoftLayout.RAIL_TWO_COLUMN -> 3
    }
}
