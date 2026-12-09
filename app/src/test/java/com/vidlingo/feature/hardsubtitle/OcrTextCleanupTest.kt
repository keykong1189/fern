package com.vidlingo.feature.hardsubtitle

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrTextCleanupTest {
    @Test
    fun `pure symbol line becomes blank`() {
        assertEquals("", OcrTextCleanup.clean("/"))
        assertEquals("", OcrTextCleanup.clean("... |"))
    }

    @Test
    fun `leading stray consonant before capital is dropped`() {
        assertEquals("You can have a toast", OcrTextCleanup.clean("tYou can have a toast"))
        // iPhone / eBay 的元音前缀保留，避免误伤品牌和缩写。
        assertEquals("iPhone", OcrTextCleanup.clean("iPhone"))
        assertEquals("eBay", OcrTextCleanup.clean("eBay"))
        assertEquals("fresh", OcrTextCleanup.clean("ftresh"))
        assertEquals("friendly", OcrTextCleanup.clean("friendly"))
    }

    @Test
    fun `cjk latin fragment is dropped but bilingual line survives`() {
        assertEquals("那好吧", OcrTextCleanup.clean("时Men 那好吧"))
        assertEquals("bought 买了", OcrTextCleanup.clean("bought 买了"))
    }

    @Test
    fun `repeated token and repeated phrase collapse`() {
        assertEquals("a natural", OcrTextCleanup.clean("a natural a natural"))
        assertEquals(
            "and we'll split the profits 70 30",
            OcrTextCleanup.clean("and we'll split the profits and we'll split the profits 70 30"),
        )
    }

    @Test
    fun `cleaning is idempotent`() {
        val once = OcrTextCleanup.clean("tYou can have a toast 时Men 那好吧 / a natural a natural")
        assertEquals(once, OcrTextCleanup.clean(once))
    }

    // ---- 2026-12-02 模拟器逐句核对 re.mp4 33 句后发现的三类差异 ----

    @Test
    fun `mixed case ocr tokens become lowercase`() {
        // 画面原文全是常规大小写；白色粗体字被 ML Kit 识别成词内大写。
        assertEquals(
            "to the cutest prettiest and occasionally most troublesome girl in the whole world",
            OcrTextCleanup.clean("to the cutest prettiest and oCcasionally most troublesome girl in the whole world"),
        )
        assertEquals("bought your favorite snacks", OcrTextCleanup.clean("bought your faVorite Snacks"))
        assertEquals(
            "hid everything in the freezer under that drawer where you usually keep your stuff",
            OcrTextCleanup.clean("hid everything in the freezer under that drawer where you USually keep your stuff"),
        )
        assertEquals(
            "to the cutest prettiest and occasionally most troublesome girl in the whole world",
            OcrTextCleanup.clean("to the utest prettiest and OCCasionally most troublesome girl in the whole world"),
        )
        // 句首与非句首都按位置修正；I / 品牌 / 缩写保留。
        assertEquals("I bought your favorite snacks", OcrTextCleanup.clean("I bought your faVorite Snacks"))
        assertEquals("iPhone eBay OK US Monday", OcrTextCleanup.clean("iPhone eBay OK US Monday"))
    }

    @Test
    fun `known ocr spelling errors are repaired and apostrophes restored`() {
        assertEquals("birthday girl can't have a few privileges", OcrTextCleanup.clean("birthday girl cant have a few privileges"))
        assertEquals("Come here sweetheart", OcrTextCleanup.clean("Gome here sweetheart"))
        assertEquals("and always have something worth smiling about every single day", OcrTextCleanup.clean("and alvways have something worth smiling about every single day"))
        assertEquals(
            "you're awfully good at sneaking your own wishes into hers",
            OcrTextCleanup.clean("youire awtully good at sneaking your own Wishes into hers"),
        )
        assertEquals(
            "we spent almost 40 minutes in the store just picking birthday cards",
            OcrTextCleanup.clean("we spent almost 40 minutes in the store just piking birthday ards"),
        )
        // 画面原文 `I thought...` 首词 I 被 OCR 漏掉，属缺词不做确定性补回。
        assertEquals(
            "thought the one with the puppy was cute",
            OcrTextCleanup.clean("thought the one with the puppy Was cute"),
        )
        assertEquals(
            "but he insisted on getting one with more room to write",
            OcrTextCleanup.clean("but he insisted on geting one with more oom to write"),
        )
        assertEquals("which means you're getting two love letters later", OcrTextCleanup.clean("which means youre getting two love letters later"))
        assertEquals("and just so we're clear", OcrTextCleanup.clean("and just so were dear"))
        assertEquals(
            "you're not allowed to play favorites just because his has more words",
            OcrTextCleanup.clean("NYouire not allowed to play favorites just because his has more Words"),
        )
        // 正确拼写不被再次改写。
        assertEquals("you're always coming", OcrTextCleanup.clean("you're always coming"))
    }

    @Test
    fun `separator between latin and cjk collapses to space and cjk inner space removed`() {
        assertEquals("to our baby 敬我们的宝贝", OcrTextCleanup.clean("to our baby |敬我们的宝贝"))
        assertEquals("what 什么", OcrTextCleanup.clean("what -什么"))
        assertEquals("把东西放在冰箱里", OcrTextCleanup.clean("把东西放在冰 箱里"))
        assertEquals("all right then 那好吧", OcrTextCleanup.clean("all right then 那好吧"))
    }

    @Test
    fun `confirmed chinese ocr typos are repaired`() {
        assertEquals("把所有东西都藏在你放东西的抽屉下面的冰箱里", OcrTextCleanup.clean("把所有东西都藏在饭放东西的抽屉下面的冰 箱里"))
        assertEquals("我就知道那两桶冰淇淋是你的", OcrTextCleanup.clean("我就知道那两桶冰淇林是你的"))
        assertEquals("我今天下午去商店买了新鲜的食材", OcrTextCleanup.clean("我今天下午去商店买了新鮮的食材"))
        assertEquals("你很擅长把自己的愿望偷偷灌输给她", OcrTextCleanup.clean("你很擅长把自包的原望偷偷灌输给她"))
        assertEquals("宝贝你知道这家伙今天有多难搞吗", OcrTextCleanup.clean("宝贝你知道这家伙今天有多难持吗"))
        assertEquals("我们最后每人买了一个", OcrTextCleanup.clean("我们最后每人买了ー个"))
    }

    @Test
    fun `new rules are idempotent`() {
        val samples = listOf(
            "bought your faVorite Snacks",
            "youire awtully good at sneaking your own Wishes into hers",
            "to our baby |敬我们的宝贝",
            "we spent almost 40 minutes in the store just piking birthday ards",
        )
        samples.forEach { raw ->
            val once = OcrTextCleanup.clean(raw)
            assertEquals("not idempotent: $raw", once, OcrTextCleanup.clean(once))
        }
    }
}
