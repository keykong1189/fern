package com.vidlingo.feature.player

import com.vidlingo.core.database.ContentKind
import com.vidlingo.feature.subtitle.MaskMode

/**
 * v3.5 播放器菜单分层模型（纯 Kotlin，便于 JVM 单测）。
 *
 * 一级（播放工具）只保留 6 个高频入口：倍速 / 遮挡 / 循环 / 字幕 / 听写 / 分析。
 * 低频辅助功能（自动滚动、自动分段、导入/生成字幕、硬字幕识别……）收进
 * 「字幕」二级页里的「高级设置」分组，一级不再平铺十几项。
 */
enum class PlayerMenuPage {
    ROOT,
    SPEED,
    MASK,
    LOOP,
    SUBTITLE,
    ANALYSIS,
}

/**
 * 菜单项：要么进入某个二级页（page），要么直接执行一个动作（action）。
 * [group] 非空时渲染为分组小标题（「高级设置」）。
 */
data class PlayerMenuEntry(
    val label: String,
    val page: PlayerMenuPage? = null,
    val action: PlayerMoreAction? = null,
    /** 一级项右侧的当前状态提示。 */
    val hint: String? = null,
    /** 带取值的动作（如倍速 1.25x / 遮挡 HIDE_ZH）。 */
    val value: String? = null,
    val checked: Boolean = false,
    val group: String? = null,
)

/** 播放速度档位，与控制区 cycleSpeed 保持一致。 */
val PlayerMenuSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

object PlayerMenuCatalog {

    const val ADVANCED_GROUP = "高级设置"

    /** 「切换播放形态」项右侧显示当前形态，并提示点按会切到另一种。 */
    fun playerModeLabel(kind: ContentKind): String = when (kind) {
        ContentKind.LONG_FORM -> "当前：电视剧模式 · 点击切短剧"
        ContentKind.SHORT_DRAMA -> "当前：短剧模式 · 点击切电视剧"
    }

    fun title(page: PlayerMenuPage): String = when (page) {
        PlayerMenuPage.ROOT -> "播放工具"
        PlayerMenuPage.SPEED -> "倍速"
        PlayerMenuPage.MASK -> "遮挡字幕"
        PlayerMenuPage.LOOP -> "循环"
        PlayerMenuPage.SUBTITLE -> "字幕"
        PlayerMenuPage.ANALYSIS -> "分析"
    }

    fun entries(
        page: PlayerMenuPage,
        currentSpeed: Float = 1f,
        currentMask: MaskMode = MaskMode.NONE,
        singleCueLoop: Boolean = false,
        autoScroll: Boolean = true,
        hasBbox: Boolean = false,
        hasHardCues: Boolean = false,
        hardMaskVisible: Boolean = false,
        hasCueAlignment: Boolean = false,
        contentKind: ContentKind = ContentKind.LONG_FORM,
    ): List<PlayerMenuEntry> = when (page) {
        PlayerMenuPage.ROOT -> listOf(
            PlayerMenuEntry("倍速", page = PlayerMenuPage.SPEED, hint = speedLabel(currentSpeed)),
            PlayerMenuEntry("遮挡", page = PlayerMenuPage.MASK, hint = maskLabel(currentMask)),
            PlayerMenuEntry(
                "循环",
                page = PlayerMenuPage.LOOP,
                hint = if (singleCueLoop) "单句循环" else "A-B",
            ),
            PlayerMenuEntry("字幕", page = PlayerMenuPage.SUBTITLE, hint = "脚本 / 查找"),
            PlayerMenuEntry("听写", action = PlayerMoreAction.DICTATION, hint = "错词 → 生词本"),
            PlayerMenuEntry("分析", page = PlayerMenuPage.ANALYSIS, hint = "句子 / 挖空"),
        )

        PlayerMenuPage.SPEED -> PlayerMenuSpeeds.map { speed ->
            PlayerMenuEntry(
                label = "${trimSpeed(speed)}x",
                action = PlayerMoreAction.SET_SPEED,
                value = speed.toString(),
                checked = speed == currentSpeed,
            )
        }

        PlayerMenuPage.MASK -> MaskMode.entries.map { mask ->
            PlayerMenuEntry(
                label = maskLabel(mask),
                action = PlayerMoreAction.SET_MASK,
                value = mask.name,
                checked = mask == currentMask,
            )
        }

        PlayerMenuPage.LOOP -> listOf(
            PlayerMenuEntry(
                label = "单句循环",
                action = PlayerMoreAction.TOGGLE_SINGLE_LOOP,
                checked = singleCueLoop,
            ),
            PlayerMenuEntry("设为 A-B（当前句）", action = PlayerMoreAction.SET_AB),
            PlayerMenuEntry("清除 A-B 区间", action = PlayerMoreAction.CLEAR_AB),
        )

        PlayerMenuPage.SUBTITLE -> buildList {
            add(PlayerMenuEntry("字幕脚本", action = PlayerMoreAction.SCRIPT))
            add(PlayerMenuEntry("字幕查找", action = PlayerMoreAction.SEARCH_CUE))
            add(PlayerMenuEntry("跳过空白（跳到下一句）", action = PlayerMoreAction.SKIP_BLANK))
            if (hasCueAlignment) {
                add(PlayerMenuEntry("恢复全部对齐", action = PlayerMoreAction.RESET_CUE_ALIGNMENT))
            }
            add(PlayerMenuEntry("字幕模式：精听 / 盲听 / 验证", action = PlayerMoreAction.SUBTITLE_MODE))
            add(PlayerMenuEntry("切换播放形态", action = PlayerMoreAction.SWITCH_KIND, hint = playerModeLabel(contentKind)))
            // 「高级设置」分组：低频辅助功能集中于此。
            add(
                PlayerMenuEntry(
                    label = "自动滚动",
                    action = PlayerMoreAction.TOGGLE_AUTO_SCROLL,
                    checked = autoScroll,
                    group = ADVANCED_GROUP,
                ),
            )
            // v3.9：高级设置里不再重复放「自动分段 / 编辑字幕」——编辑能力已在「字幕脚本」内。
            add(PlayerMenuEntry("导入外挂字幕", action = PlayerMoreAction.IMPORT_SUBTITLE, group = ADVANCED_GROUP))
            add(PlayerMenuEntry("生成字幕（本机 ASR）", action = PlayerMoreAction.GENERATE_SUBTITLE, group = ADVANCED_GROUP))
            add(PlayerMenuEntry("清除语音识别字幕", action = PlayerMoreAction.CLEAR_ASR_CUES, group = ADVANCED_GROUP))
            // v3.5.4：已有框选时，入口文案即时切为「重新框选 / 清除框选」，不再平铺一个模糊的「拖框」。
            add(
                PlayerMenuEntry(
                    label = if (hasBbox) "重新框选" else "① 框选画面字幕区域",
                    action = PlayerMoreAction.HARD_CUE,
                    group = ADVANCED_GROUP,
                ),
            )
            add(PlayerMenuEntry("自动识别字幕位置", action = PlayerMoreAction.AUTO_HARD_BBOX, group = ADVANCED_GROUP))
            add(PlayerMenuEntry("识别画面硬字幕", action = PlayerMoreAction.HARD_OCR, group = ADVANCED_GROUP))
            if (hasBbox) {
                add(PlayerMenuEntry("清除框选", action = PlayerMoreAction.CLEAR_BBOX, group = ADVANCED_GROUP))
            }
            if (hasHardCues) {
                add(
                    PlayerMenuEntry(
                        label = if (hardMaskVisible) "隐藏硬字幕遮挡框" else "显示硬字幕遮挡框",
                        action = PlayerMoreAction.TOGGLE_HARD_MASK,
                        checked = hardMaskVisible,
                        group = ADVANCED_GROUP,
                    ),
                )
                add(PlayerMenuEntry("清除已识别的遮挡字幕", action = PlayerMoreAction.CLEAR_HARD_CUES, group = ADVANCED_GROUP))
            }
            add(PlayerMenuEntry("沉浸全屏", action = PlayerMoreAction.FULLSCREEN, group = ADVANCED_GROUP))
        }

        PlayerMenuPage.ANALYSIS -> listOf(
            PlayerMenuEntry("句子分析", action = PlayerMoreAction.ANALYSIS),
            PlayerMenuEntry("挖空练习", action = PlayerMoreAction.CLOZE),
            PlayerMenuEntry("未掌握词", action = PlayerMoreAction.UNMASTERED),
            PlayerMenuEntry("学习面板", action = PlayerMoreAction.LEARNING_PANEL),
            PlayerMenuEntry("听力模式（精听 / 盲听 / 验证）", action = PlayerMoreAction.MODE),
        )
    }

    private fun trimSpeed(speed: Float): String =
        if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()

    fun speedLabel(speed: Float): String = "${trimSpeed(speed)}x"

    fun maskLabel(mask: MaskMode): String = when (mask) {
        MaskMode.NONE -> "无遮挡"
        MaskMode.HIDE_ZH -> "隐藏中文"
        MaskMode.HIDE_EN -> "隐藏英文"
        MaskMode.BLUR_ZH -> "模糊中文"
        MaskMode.BLUR_EN -> "模糊英文"
        MaskMode.CLOZE -> "挖空练习"
    }
}
