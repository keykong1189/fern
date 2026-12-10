package com.vidlingo.feature.player

import com.vidlingo.core.database.ContentKind
import com.vidlingo.feature.subtitle.MaskMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v3.5：播放器两级菜单结构单测——一级清爽、低频项沉入「高级设置」。 */
class PlayerMenuCatalogTest {

    @Test
    fun `一级菜单恰好六个高频入口`() {
        val root = PlayerMenuCatalog.entries(PlayerMenuPage.ROOT)
        assertEquals(
            listOf("倍速", "遮挡", "循环", "字幕", "听写", "分析"),
            root.map { it.label },
        )
        assertTrue(root.all { it.group == null })
    }

    @Test
    fun `一级菜单不直接放低频辅助功能`() {
        val forbidden = setOf(
            PlayerMoreAction.TOGGLE_AUTO_SCROLL,
            PlayerMoreAction.SCRIPT,
            PlayerMoreAction.IMPORT_SUBTITLE,
            PlayerMoreAction.GENERATE_SUBTITLE,
            PlayerMoreAction.HARD_CUE,
            PlayerMoreAction.HARD_OCR,
        )
        val root = PlayerMenuCatalog.entries(PlayerMenuPage.ROOT)
        assertTrue(root.none { it.action in forbidden })
        // 一级除了「听写」是直控动作，其余均进入二级页。
        assertEquals(listOf(PlayerMoreAction.DICTATION), root.mapNotNull { it.action })
    }

    @Test
    fun `自动滚动留在高级设置且脚本入口唯一`() {
        val subtitle = PlayerMenuCatalog.entries(PlayerMenuPage.SUBTITLE)
        val advanced = subtitle.filter { it.group == PlayerMenuCatalog.ADVANCED_GROUP }
        val labels = advanced.map { it.label }
        assertTrue(labels.contains("自动滚动"))
        assertFalse(labels.any { it == "自动分段" || it == "编辑字幕" })
        assertEquals(1, subtitle.count { it.action == PlayerMoreAction.SCRIPT })
        assertTrue(
            advanced.mapNotNull { it.action }.containsAll(
                listOf(
                    PlayerMoreAction.TOGGLE_AUTO_SCROLL,
                    PlayerMoreAction.IMPORT_SUBTITLE,
                    PlayerMoreAction.GENERATE_SUBTITLE,
                    PlayerMoreAction.HARD_CUE,
                    PlayerMoreAction.HARD_OCR,
                ),
            ),
        )
        // 分组项必须在普通项之后，视觉上先高频后低频。
        val firstAdvanced = subtitle.indexOfFirst { it.group == PlayerMenuCatalog.ADVANCED_GROUP }
        assertTrue(firstAdvanced > 0)
        assertFalse(subtitle.subList(0, firstAdvanced).any { it.group != null })
    }

    @Test
    fun `倍速与遮挡二级页列出全部档位并标记当前值`() {
        val speeds = PlayerMenuCatalog.entries(PlayerMenuPage.SPEED, currentSpeed = 1.25f)
        assertEquals(PlayerMenuSpeeds.size, speeds.size)
        assertEquals(1, speeds.count { it.checked })
        assertEquals("1.25", speeds.first { it.checked }.value)

        val masks = PlayerMenuCatalog.entries(PlayerMenuPage.MASK, currentMask = MaskMode.HIDE_ZH)
        assertEquals(MaskMode.entries.size, masks.size)
        assertEquals(1, masks.count { it.checked })
        assertEquals("隐藏中文", masks.first { it.checked }.label)
    }

    @Test
    fun `已有框选时高级设置提供重新框选与清除框选`() {
        val without = PlayerMenuCatalog.entries(PlayerMenuPage.SUBTITLE)
        assertTrue(without.any { it.label == "① 框选画面字幕区域" })
        assertTrue(without.none { it.label == "清除框选" })

        val withBox = PlayerMenuCatalog.entries(PlayerMenuPage.SUBTITLE, hasBbox = true)
        val labels = withBox.map { it.label }
        assertTrue("重新框选" in labels)
        assertTrue("清除框选" in labels)
        assertEquals(
            PlayerMoreAction.CLEAR_BBOX,
            withBox.first { it.label == "清除框选" }.action,
        )
    }

    @Test
    fun `听写入口明确提示错词流向生词本`() {
        val dictation = PlayerMenuCatalog.entries(PlayerMenuPage.ROOT).first { it.label == "听写" }
        assertEquals("错词 → 生词本", dictation.hint)
    }

    @Test
    fun `高级设置提供清除语音识别字幕入口`() {
        val entry = PlayerMenuCatalog.entries(PlayerMenuPage.SUBTITLE)
            .firstOrNull { it.action == PlayerMoreAction.CLEAR_ASR_CUES }
        assertTrue(entry != null)
        assertEquals("清除语音识别字幕", entry!!.label)
        assertEquals(PlayerMenuCatalog.ADVANCED_GROUP, entry.group)
    }

    @Test
    fun `恢复全部对齐只在有锚点时出现`() {
        val without = PlayerMenuCatalog.entries(PlayerMenuPage.SUBTITLE)
        assertFalse(without.any { it.action == PlayerMoreAction.RESET_CUE_ALIGNMENT })

        val with = PlayerMenuCatalog.entries(PlayerMenuPage.SUBTITLE, hasCueAlignment = true)
        val entry = with.first { it.action == PlayerMoreAction.RESET_CUE_ALIGNMENT }
        assertEquals("恢复全部对齐", entry.label)
    }

    @Test
    fun `标题与档位文案稳定`() {
        assertEquals("播放工具", PlayerMenuCatalog.title(PlayerMenuPage.ROOT))
        assertEquals("高级设置", PlayerMenuCatalog.ADVANCED_GROUP)
        assertEquals("1x", PlayerMenuCatalog.speedLabel(1f))
        assertEquals("1.5x", PlayerMenuCatalog.speedLabel(1.5f))
    }

    @Test
    fun `硬字幕遮挡框默认关闭且可在高级设置切换`() {
        val hidden = PlayerMenuCatalog.entries(PlayerMenuPage.SUBTITLE, hasHardCues = true)
            .first { it.action == PlayerMoreAction.TOGGLE_HARD_MASK }
        assertEquals("显示硬字幕遮挡框", hidden.label)
        assertEquals(false, hidden.checked)

        val shown = PlayerMenuCatalog.entries(
            PlayerMenuPage.SUBTITLE, hasHardCues = true, hardMaskVisible = true,
        ).first { it.action == PlayerMoreAction.TOGGLE_HARD_MASK }
        assertEquals("隐藏硬字幕遮挡框", shown.label)
        assertEquals(true, shown.checked)
    }

    @Test
    fun `切换播放形态显示当前形态提示`() {
        val tv = PlayerMenuCatalog.entries(
            PlayerMenuPage.SUBTITLE, contentKind = ContentKind.LONG_FORM,
        ).first { it.action == PlayerMoreAction.SWITCH_KIND }
        assertTrue(tv.hint!!.contains("电视剧"))

        val drama = PlayerMenuCatalog.entries(
            PlayerMenuPage.SUBTITLE, contentKind = ContentKind.SHORT_DRAMA,
        ).first { it.action == PlayerMoreAction.SWITCH_KIND }
        assertTrue(drama.hint!!.contains("短剧"))
    }
}
