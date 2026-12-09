package com.vidlingo.feature.asr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 全局预扫描 + 语法约束 + 融合防爆 10 条单测。 */
class SpeakerAwareCueBuilderTest {

    private fun sw(i: Int, start: Long, end: Long, text: String, spk: Int = 0) =
        SpeakerAwareCueBuilder.SpeakerWord(AlignedWord(start, end, text), spk)

    private fun runOn(words: List<String>, step: Long = 450L) = words.mapIndexed { i, w ->
        sw(i, i * step, i * step + 400L, w)
    }

    @Test
    fun `MUST_CUT speaker change regardless of grammar`() {
        // 换人是绝对铁律，即使左侧是虚词 to
        // 后句 >=5 词、A 尾词为普通名词 box（非介词/及物动词）、gap>300ms，不触发平滑。
        val words = listOf(
            sw(0, 0, 400, "open"),
            sw(1, 450, 850, "the", 0),
            sw(2, 900, 1300, "box", 0),
            sw(3, 2000, 2400, "what", 1),   // gap=700ms
            sw(4, 2450, 2850, "a", 1),
            sw(5, 2900, 3300, "big", 1),
            sw(6, 3350, 3750, "red", 1),
            sw(7, 3800, 4200, "box", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertTrue(cues[1].text.startsWith("what a big red box"))
    }

    @Test
    fun `MUST_CUT gap over 800ms`() {
        val words = listOf(
            sw(0, 0, 400, "first"),
            sw(1, 1250, 1650, "second"), // gap=850ms
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertEquals("first", cues[0].text)
    }

    @Test
    fun `gap 500ms between content words is NOT cut`() {
        val words = listOf(
            sw(0, 0, 400, "about"),
            sw(1, 900, 1300, "every"), // gap=500ms, 左侧 about 是虚词 → FORBID
        )
        assertEquals(1, SpeakerAwareCueBuilder.build(words).size)
    }

    @Test
    fun `SAFE_CUT period with content word before`() {
        val words = listOf(
            sw(0, 0, 400, "learn."),
            sw(1, 450, 850, "next"), // gap=50ms
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(2, cues.size)
        assertEquals("learn.", cues[0].text)
    }

    @Test
    fun `FORBID_CUT erases period after function word and merges`() {
        // "about a?" → a 是虚词 → 抹问号、合并
        val words = listOf(
            sw(0, 0, 400, "about"),
            sw(1, 450, 850, "a?"),
            sw(2, 900, 1300, "situation"),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(1, cues.size)
        assertFalse("no dangling ?: ${cues[0].text}", cues[0].text.contains("?"))
        assertEquals("about a situation", cues[0].text)
    }

    @Test
    fun `FORBID_CUT erases comma after about`() {
        val words = listOf(
            sw(0, 0, 400, "smiling"),
            sw(1, 450, 850, "about,"),
            sw(2, 900, 1300, "every"),
            sw(3, 1350, 1750, "single"),
            sw(4, 1800, 2200, "day."),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(1, cues.size)
        assertFalse(cues[0].text.contains("about,"))
        assertTrue(cues[0].text.contains("about every single day"))
    }

    @Test
    fun `All right then is not truncated`() {
        val words = listOf(
            sw(0, 0, 400, "all"),
            sw(1, 450, 850, "right,"),  // right 非虚词，逗号非句号 → 无 SAFE
            sw(2, 900, 1300, "then"),   // gap 50ms → 不切
            sw(3, 1350, 1750, "to"),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(1, cues.size)
        assertEquals("all right, then to", cues[0].text)
    }

    @Test
    fun `no hard word cut - 25 words without conjunction stay whole`() {
        // 25 词、>8s、但无连词可作切点 → 一整句，不按词数硬切。
        val words = runOn((0 until 25).map { "w$it" })
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals("no hard word cut: ${cues.map { it.text.split(' ').size }}", 1, cues.size)
        assertEquals(25, cues[0].text.split(' ').size)
    }

    @Test
    fun `visual burst cuts before conjunction and carries it to next cue`() {
        // 32 词无标点、>8s → 在最近连词前切，连词归下一句；不断头。
        val text = ("We spent almost 40 minutes in the store just picking birthday cards " +
            "I thought the one with the puppy was cute but he insisted on getting one " +
            "with more room to write").split(' ')
        val cues = SpeakerAwareCueBuilder.build(runOn(text))
        assertTrue("must burst: ${cues.map { it.text }}", cues.size >= 2)
        assertTrue("no And just so: ${cues.map { it.text }}",
            cues.none { it.text.lowercase().contains("and just so") })
    }

    @Test
    fun `burst never cuts after preposition or article`() {
        // 长句连词前有介词 to → 该连词不得作为切点。
        val text = ("I went to the store and bought some bread then came back home " +
            "again to the house and found the dog sleeping quietly on the floor " +
            "near the door with the cat and the bird").split(' ')
        val cues = SpeakerAwareCueBuilder.build(runOn(text))
        assertTrue("no dangling preposition: ${cues.map { it.text }}",
            cues.all { c ->
                val last = c.text.split(' ').lastOrNull().orEmpty().lowercase()
                last !in setOf("to", "of", "in", "on", "at", "for", "with", "the", "a", "an")
            })
    }

    @Test
    fun `hanging conjunction moves to next cue start`() {
        // just 前 MUST_CUT 会让 and 悬在行尾 → 后处理把切点前移，and 归下一句。
        val words = listOf(
            sw(0, 0, 400, "letters"),
            sw(1, 450, 850, "later"),
            sw(2, 900, 1300, "and"),
            sw(3, 1350, 1750, "just"),
            sw(4, 1800, 2200, "so"),
            sw(5, 2250, 2650, "we're"),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        // 新规则：just 前的脏连词直接删除，绝不拼成 "And just so"。
        assertTrue("dirty and must be deleted: ${cues.map { it.text }}",
            cues.none { it.text.startsWith("and just") || it.text.endsWith(" and") })
        assertTrue("just so intact: ${cues.map { it.text }}",
            cues.any { it.text.contains("just so") })
    }

    @Test
    fun `turn smoothing merges short speaker switches with tiny gap`() {
        // 抢话误判：S1 "I hope you" + S2 "Stay healthy." gap=0ms，两块均<5词 → 合并取 S1。
        val words = listOf(
            sw(0, 0, 400, "I"),
            sw(1, 450, 850, "hope"),
            sw(2, 900, 1300, "you", 0),
            sw(3, 1300, 1700, "Stay", 1),
            sw(4, 1750, 2150, "healthy.", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals(1, cues.size)
        // Case Normalizer：句内 Stay 降级为 stay，代词 I 保留大写。
        assertEquals("I hope you stay healthy.", cues[0].text)
        assertEquals(0, cues[0].speakerId)
    }

    @Test
    fun `case normalizer lowercase inside sentence and after comma cut`() {
        // 逗号断句：第二句的首词不升格；句内普通词降级；专有名词/I 保留。
        val words = listOf(
            sw(0, 0, 400, "I"),
            sw(1, 450, 850, "bought"),
            sw(2, 900, 1300, "your"),
            sw(3, 1350, 1750, "snacks,"),
            sw(4, 1800, 2200, "Hit"),
            sw(5, 2250, 2650, "everything"),
            sw(6, 2700, 3100, "Monica"),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("Hit lowered: ${cues.map { it.text }}",
            cues.any { it.text.contains("hit everything Monica") })
    }

    @Test
    fun `grammar coherence smooths store-This misjudged switch`() {
        // A 5词(不满足短句平滑) + gap=30ms + B首词 This(指示代词) → 强制平滑取 A speakerId。
        val words = listOf(
            sw(0, 0, 400, "I"),
            sw(1, 450, 850, "went"),
            sw(2, 900, 1300, "to"),
            sw(3, 1350, 1750, "the"),
            sw(4, 1800, 2200, "store", 0),
            sw(5, 2230, 2630, "This", 1),  // gap=30ms
            sw(6, 2680, 3080, "afternoon", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertEquals("must merge: ${cues.map { it.text }}", 1, cues.size)
        assertEquals(0, cues[0].speakerId)
        assertTrue(cues[0].text.startsWith("I went to the store this afternoon"))
    }

    @Test
    fun `turn smoothing skipped on big pause`() {
        // gap>500ms 明显停顿 → 不平滑，保持换人。
        val words = listOf(
            sw(0, 0, 400, "hope"),
            sw(1, 1000, 1400, "you", 0),
            sw(2, 2100, 2500, "Stay", 1), // gap=700ms
            sw(3, 2550, 2950, "healthy.", 1),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("no smoothing on big pause: ${cues.map { it.text }}", cues.size >= 2)
    }

    @Test
    fun `interjection What stays standalone`() {
        // 句首孤立 What（无逗号）独立成句，不与后句合并。
        val words = listOf(
            sw(0, 100, 400, "yours."),
            sw(1, 8000, 8300, "What"),  // gap=7600 → MUST_CUT
            sw(2, 9500, 9800, "next"),  // gap=1200 → MUST_CUT，What 成孤立词
            sw(3, 9850, 10150, "words"),
        )
        val cues = SpeakerAwareCueBuilder.build(words)
        assertTrue("What standalone: ${cues.map { it.text }}", cues.any { it.text == "What" })
    }

    @Test
    fun `long sentence split by SAFE periods only`() {
        val text = ("Welcome to ask a teacher a new Program where readers ask Questions. " +
            "And teachers answer them some of the first words. English students learn").split(' ')
        val cues = SpeakerAwareCueBuilder.build(runOn(text))
        assertTrue("split on periods only: ${cues.map { it.text }}", cues.size >= 3)
        assertTrue(cues.all { it.text.endsWith(".") || it.text.endsWith("learn") })
    }
}
