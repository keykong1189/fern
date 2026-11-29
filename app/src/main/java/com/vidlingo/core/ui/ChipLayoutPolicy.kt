package com.vidlingo.core.ui

/**
 * v3.5.3：CEFR 六档胶囊的纯布局预算。
 * 设置页可用宽 = 屏宽 - 页面左右 padding - 分组卡左右 padding；
 * 余量扣除 5 个间隔后均分给 6 个胶囊。UI 与单测共用同一组常量。
 */
object ChipLayoutPolicy {
    const val DENSE_PADDING_DP = 2f
    const val DENSE_CHECK_SIZE_DP = 9f
    const val DENSE_GAP_DP = 1f
    const val DENSE_GAP_BETWEEN_DP = 3f
    const val PAGE_HORIZONTAL_PADDING_DP = 16f
    const val GROUP_HORIZONTAL_PADDING_DP = 16f
    const val CEFR_CHIP_COUNT = 6

    /** 单档最小宽：勾选图标 + 间隔 + 标签（近似字宽 0.62em）+ 左右内边距。 */
    fun minChipWidthDp(label: String, fontSizeSp: Float = 10f): Float =
        DENSE_CHECK_SIZE_DP + DENSE_GAP_DP + label.length * fontSizeSp * 0.62f + DENSE_PADDING_DP * 2f

    /** 最窄屏幕下每档能分到的宽度。 */
    fun availableChipWidthDp(screenWidthDp: Float): Float =
        (screenWidthDp - PAGE_HORIZONTAL_PADDING_DP * 2f - GROUP_HORIZONTAL_PADDING_DP * 2f
            - DENSE_GAP_BETWEEN_DP * (CEFR_CHIP_COUNT - 1)) / CEFR_CHIP_COUNT

    fun fits(screenWidthDp: Float, labels: List<String> = listOf("A1", "A2", "B1", "B2", "C1", "C2")): Boolean =
        labels.all { minChipWidthDp(it) <= availableChipWidthDp(screenWidthDp) }
}
