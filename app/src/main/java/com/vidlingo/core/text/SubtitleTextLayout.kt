package com.vidlingo.core.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

/**
 * v3.5.4：字幕排版统一入口。
 *
 * 旧实现用 EnglishTokenizer 重建整句，只保留字母词，导致数字与标点被丢弃；
 * 且每个 token 附带尾随空格（annotation 覆盖了空格），在窄屏上数字/短词会被孤立。
 * 这里改为「原文字符原样保留 + 仅给真实单词挂 annotation」，并用 NBSP 保护句尾数字。
 */
object SubtitleTextLayout {
    const val WORD_ANNOTATION = "word"

    private val WHITESPACE = Regex("\\s+")
    private val TRAILING_NUMBER = Regex(" (\\d+[.)]?)\$")
    private val WORD = Regex("[A-Za-z]+(?:'[A-Za-z]+)?")

    /** 折叠不可见空白；句尾数字（如 "number 1."）与前词用 NBSP 绑定，避免孤字掉行。 */
    fun normalize(text: String): String {
        val collapsed = text.replace(WHITESPACE, " ").trim()
        return collapsed.replace(TRAILING_NUMBER, "\u00A0$1")
    }

    /**
     * 保留原文字面内容，只给英文单词挂点击 annotation。
     * @param wordStyle 可选逐词样式（CEFR 高亮）；未命中单词的字符沿用外部 TextStyle。
     */
    fun annotate(
        text: String,
        wordStyle: (String) -> SpanStyle? = { null },
    ): AnnotatedString = buildAnnotatedString {
        var cursor = 0
        WORD.findAll(text).forEach { match ->
            if (match.range.first > cursor) append(text.substring(cursor, match.range.first))
            val start = length
            pushStringAnnotation(WORD_ANNOTATION, match.value.lowercase())
            val style = wordStyle(match.value)
            if (style == null) append(match.value) else withStyle(style) { append(match.value) }
            pop()
            cursor = match.range.last + 1
        }
        if (cursor < text.length) append(text.substring(cursor))
    }

    /** 一步到位：规范化原文 + 挂词 annotation。 */
    fun prepare(text: String): AnnotatedString = annotate(normalize(text))
}
