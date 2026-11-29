package com.vidlingo.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v3.5：数据流向提示的默认文案与动作契约。 */
class FlowNoticeTest {

    @Test
    fun `默认带可点击去复习文案`() {
        val notice = FlowNotice(message = "已存入生词本。")
        assertEquals("去复习 ->", notice.actionLabel)
    }

    @Test
    fun `传入动作可覆盖默认空实现`() {
        var clicked = false
        val notice = FlowNotice(message = "已记录听力盲区，错词已加入生词本。", onAction = { clicked = true })
        notice.onAction()
        assertTrue(clicked)
        assertEquals("已记录听力盲区，错词已加入生词本。", notice.message)
    }
}
