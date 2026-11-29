package com.vidlingo.core.subtitle

import java.util.Locale

/**
 * 字幕解析与双语拆分。全部为纯函数，可在任意线程安全调用，不执行 I/O。
 */
object SubtitleParser {

    // 同时支持 SRT 的 "HH:MM:SS,mmm" 与 VTT 的 "HH:MM:SS.mmm" / "MM:SS.mmm"。
    // 组：1=时/分 2=分/秒 3=秒(可选) 4=毫秒，5~8 为结束时间对应组。
    private val TIME_REGEX = Regex(
        """(\d{1,3}):(\d{2})(?::(\d{2}))?[,.](\d{1,3})\s*-->\s*(\d{1,3}):(\d{2})(?::(\d{2}))?[,.](\d{1,3})"""
    )
    private val ASS_TIME_REGEX = Regex("""(\d+):(\d{2}):(\d{2})\.(\d{1,3})""")
    private val BLANK_LINE_REGEX = Regex("""\n[ \t]*\n""")
    private val TAG_REGEX = Regex("""<[^>]*>""")
    private val BRACE_REGEX = Regex("""\{[^}]*\}""")
    private val ASS_STYLE_REGEX = Regex("""\{[^}]*\}""")

    /** 按扩展名分派解析，结果按开始时间升序。未知格式返回空列表。 */
    fun parse(fileName: String, text: String): List<Cue> {
        val name = fileName.lowercase(Locale.ROOT)
        val cues = when {
            name.endsWith(".srt") -> parseSrt(text)
            name.endsWith(".vtt") -> parseVtt(text)
            name.endsWith(".ass") -> parseAss(text)
            else -> emptyList()
        }
        return cues.sortedBy { it.startMs }
    }

    /**
     * SRT：按空行分块，在块内定位时间行；序号行、VTT 风格头、NOTE 等无时间行的块会被忽略。
     * 毫秒分隔符支持 `,` 与 `.`。
     */
    fun parseSrt(text: String): List<Cue> = parseBlocks(text) { it }

    /**
     * WebVTT：跳过 WEBVTT 头 / NOTE / STYLE / REGION / cue 标识行（均无时间行自然被忽略），
     * 并剥离 `<c...>`、`</c>`、`<v ...>`、`{...}` 等标签后保留可读文本。
     */
    fun parseVtt(text: String): List<Cue> = parseBlocks(text) { stripVttTags(it) }

    /**
     * ASS/SSA：仅读取 [Events] 段内的 Dialogue 行；按逗号最多切 9 段，第 10 段为文本；
     * 去掉 `{\...}` 样式标签，`\N` / `\n` 转为换行，时间格式 H:MM:SS.cc。
     */
    fun parseAss(text: String): List<Cue> {
        val cues = mutableListOf<Cue>()
        var inEvents = false
        for (rawLine in normalize(text).lineSequence()) {
            val line = rawLine.trim()
            if (line.startsWith("[")) {
                inEvents = line.equals("[Events]", ignoreCase = true)
                continue
            }
            if (!inEvents) continue
            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue

            val parts = line.substring("Dialogue:".length).trimStart().split(',', limit = 10)
            if (parts.size < 10) continue
            val startMs = parseAssTime(parts[1]) ?: continue
            val endMs = parseAssTime(parts[2]) ?: continue

            val body = ASS_STYLE_REGEX.replace(parts[9], "")
                .replace("\\N", "\n")
                .replace("\\n", "\n")
            val lines = body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            if (lines.isEmpty()) continue
            cues.add(buildCue(startMs, endMs, lines))
        }
        return cues
    }

    /**
     * 双语拆分，返回 `zh to en`。
     *
     * - 纯中文行（CJK 比例 > 0.3）归入中文，其余归入英文；
     * - 单行中英混排（如 `Hello 你好`、`I love 北京`）在行内切分，CJK 片段归中文、拉丁片段归英文。
     */
    fun splitBilingual(text: String): Pair<String, String> {
        val zhParts = mutableListOf<String>()
        val enParts = mutableListOf<String>()
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (isMixedLine(line)) {
                val (zh, en) = splitMixedLine(line)
                if (zh.isNotEmpty()) zhParts.add(zh)
                if (en.isNotEmpty()) enParts.add(en)
            } else if (cjkRatio(line) > 0.3) {
                zhParts.add(line)
            } else {
                enParts.add(line)
            }
        }
        return zhParts.joinToString(" ").trim() to enParts.joinToString(" ").trim()
    }

    /**
     * 查找覆盖 positionMs 的字幕。先二分定位 startMs <= pos 的最后一条并判断 endMs；
     * 若落在间隙，则回退检查该条及其之前共 3 条字幕，取 endMs >= pos 且最接近 pos 的一条。
     */
    fun findCue(cues: List<Cue>, positionMs: Long): Cue? {
        if (cues.isEmpty()) return null
        var lo = 0
        var hi = cues.lastIndex
        var candidate = -1
        while (lo <= hi) {
            val mid = lo + (hi - lo) / 2
            if (cues[mid].startMs <= positionMs) {
                candidate = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        if (candidate < 0) return null

        val hit = cues[candidate]
        if (positionMs <= hit.endMs) return hit

        var best: Cue? = null
        val from = maxOf(0, candidate - 2)
        for (i in from..candidate) {
            val c = cues[i]
            if (c.endMs >= positionMs && (best == null || c.endMs < best.endMs)) {
                best = c
            }
        }
        return best
    }

    // ---------------- 内部实现 ----------------

    private fun normalize(text: String): String = text.replace("\r\n", "\n").replace('\r', '\n')

    private fun parseBlocks(text: String, strip: (String) -> String): List<Cue> {
        val cues = mutableListOf<Cue>()
        for (block in normalize(text).split(BLANK_LINE_REGEX)) {
            val lines = block.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            val timingIndex = lines.indexOfFirst { TIME_REGEX.containsMatchIn(it) }
            if (timingIndex < 0) continue
            val match = TIME_REGEX.find(lines[timingIndex]) ?: continue
            val startMs = timestampToMs(match, 1, 2, 3, 4)
            val endMs = timestampToMs(match, 5, 6, 7, 8)
            val body = lines.drop(timingIndex + 1).map(strip).filter { it.isNotEmpty() }
            if (body.isEmpty()) continue
            cues.add(buildCue(startMs, endMs, body))
        }
        return cues
    }

    private fun timestampToMs(match: MatchResult, hIdx: Int, mIdx: Int, sIdx: Int, msIdx: Int): Long {
        val h = match.groupValues[hIdx].toLongOrNull() ?: 0L
        val m = match.groupValues[mIdx].toLongOrNull() ?: 0L
        val s = match.groupValues[sIdx].let { if (it.isEmpty()) 0L else it.toLongOrNull() ?: 0L }
        val ms = match.groupValues[msIdx].padEnd(3, '0').toLongOrNull() ?: 0L
        return ((h * 60 + m) * 60 + s) * 1000 + ms
    }

    private fun parseAssTime(value: String): Long? {
        val match = ASS_TIME_REGEX.matchEntire(value.trim()) ?: return null
        val h = match.groupValues[1].toLongOrNull() ?: return null
        val m = match.groupValues[2].toLongOrNull() ?: return null
        val s = match.groupValues[3].toLongOrNull() ?: return null
        val cs = match.groupValues[4].padEnd(3, '0').toLongOrNull() ?: return null
        return ((h * 60 + m) * 60 + s) * 1000 + cs
    }

    private fun stripVttTags(value: String): String =
        BRACE_REGEX.replace(TAG_REGEX.replace(value, ""), "").trim()

    private fun buildCue(startMs: Long, endMs: Long, lines: List<String>): Cue {
        val raw = lines.joinToString("\n")
        val (zh, en) = splitBilingual(raw)
        return Cue(startMs, endMs, zh, en, raw)
    }

    private fun isCjk(ch: Char): Boolean =
        ch in '\u4E00'..'\u9FFF' || ch in '\u3040'..'\u30FF'

    private fun isLatinLetter(ch: Char): Boolean =
        ch in 'A'..'Z' || ch in 'a'..'z'

    private fun cjkRatio(line: String): Double {
        var cjk = 0
        var total = 0
        for (ch in line) {
            if (ch.isWhitespace()) continue
            total++
            if (isCjk(ch)) cjk++
        }
        return if (total == 0) 0.0 else cjk.toDouble() / total
    }

    private fun isMixedLine(line: String): Boolean {
        var hasCjk = false
        var hasLatin = false
        for (ch in line) {
            if (isCjk(ch)) hasCjk = true else if (isLatinLetter(ch)) hasLatin = true
            if (hasCjk && hasLatin) return true
        }
        return false
    }

    /** 行内切分：连续的 CJK 片段归中文，连续的拉丁片段归英文；标点/空白附加到当前片段。 */
    private fun splitMixedLine(line: String): Pair<String, String> {
        // true = 中文片段，false = 英文片段
        val fragments = mutableListOf<Pair<Boolean, StringBuilder>>()
        for (ch in line) {
            when {
                isCjk(ch) -> {
                    if (fragments.isEmpty() || !fragments.last().first) fragments.add(true to StringBuilder())
                    fragments.last().second.append(ch)
                }
                isLatinLetter(ch) -> {
                    if (fragments.isEmpty() || fragments.last().first) fragments.add(false to StringBuilder())
                    fragments.last().second.append(ch)
                }
                else -> {
                    if (fragments.isNotEmpty()) fragments.last().second.append(ch)
                }
            }
        }
        val zh = fragments.filter { it.first }.map { it.second.toString().trim() }
            .filter { it.isNotEmpty() }.joinToString(" ")
        val en = fragments.filter { !it.first }.map { it.second.toString().trim() }
            .filter { it.isNotEmpty() }.joinToString(" ")
        return zh to en
    }
}
