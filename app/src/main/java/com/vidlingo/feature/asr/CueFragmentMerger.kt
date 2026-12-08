package com.vidlingo.feature.asr

/**
 * 词级断句后处理：吸收 1~2 词碎片 cue。
 *
 * 背景（re.mp4 真机）：P1.5 词级路径在 Moonshine segment 边界、标点与说话人切换
 * 叠加时会产出 `happy` / `every` / `single day` / `stuff` / `to` / `our baby` 这类
 * 孤立碎片，触发 Worker 的 badCues 兜底拒绝，使整条词级路径回退到旧 cue 级方案。
 *
 * 解决：把一个短碎片并入相邻 cue，优先挑同说话人的邻居以不制造额外切换；
 * 若两侧说话人都不同则并入任一侧（碎片本身通常是插入语，归属哪个说话人
 * 都比单独成行好）。重复直到没有碎片。
 *
 * 回应词（what / all right / okay …）是合法独立句，不算碎片、不会被合并。
 */
object CueFragmentMerger {

    private val RESPONSE_WORDS = setOf(
        "what", "oh", "well", "yes", "no", "all", "right", "okay", "sure",
    )

    /** 悬空修饰语：出现在行尾说明词组被切断，碎片应向左并入补全。 */
    private val DANGLING_MODIFIERS = setOf(
        "your", "our", "the", "a", "an", "my", "his", "her", "their", "this", "that",
        "to", "in", "on", "at", "of", "for", "with", "under", "into", "about",
    )

    /** 形容词/限定词碎片：本身要挂在后面的名词上，应向右并入。 */
    private val LEADING_MODIFIERS = setOf(
        "happy", "every", "single", "fresh", "cutest", "prettiest", "troublesome",
        "birthday", "good", "great", "little", "own", "merry",
    )

    data class Config(
        /** ≤ 该词数的 cue 视为碎片。 */
        val maxFragmentWords: Int = 2,
        /**
         * 至少保留的 cue 数。设为 1：2 条里有 1 条碎片时也必须合并，
         * 否则 Worker 的 badCues*3<=size 会把整条词级路径判为拒绝。
         */
        val minCues: Int = 1,
    )

    fun merge(cues: List<AsrSegment>, config: Config = Config()): List<AsrSegment> {
        if (cues.size <= config.minCues) return cues
        val out = cues.toMutableList()
        var changed = true
        while (changed) {
            changed = false
            for (i in out.indices) {
                if (out.size <= config.minCues) break
                val frag = out[i]
                if (!isFragment(frag, config)) continue
                // 方向优先级（用户要求：宁可长 1~2 词也不切断词组）：
                //   1. 左邻居以悬空修饰语/介词结尾 → 向左补全词组（your|stuff）
                //   2. 碎片本身是形容词/限定词 → 向右挂到名词（happy|birthday）
                //   3. 其余优先同说话人邻居，最后就近左侧。
                val fragmentText = plain(frag.text)
                val candidates = listOf(i - 1, i + 1).filter { it in out.indices }
                val leftCue = out.getOrNull(i - 1)
                val leftEndsDangling = leftCue != null &&
                    plain(leftCue.text.split(' ').lastOrNull().orEmpty()) in DANGLING_MODIFIERS
                val neighborIndex = when {
                    leftEndsDangling && i - 1 in candidates -> i - 1
                    fragmentText in LEADING_MODIFIERS && i + 1 in candidates -> i + 1
                    else -> candidates.firstOrNull { out[it].speakerId == frag.speakerId }
                        ?: candidates.firstOrNull()
                } ?: continue
                val (a, b) = if (i < neighborIndex) i to neighborIndex else neighborIndex to i
                val merged = AsrSegment(
                    startMs = out[a].startMs,
                    endMs = out[b].endMs,
                    text = (out[a].text + " " + out[b].text).trim(),
                    speakerId = out[b].speakerId,
                )
                out[b] = merged
                out.removeAt(a)
                changed = true
                break
            }
        }
        return out
    }

    private fun isFragment(cue: AsrSegment, config: Config): Boolean {
        val words = cue.text.split(' ')
        if (words.isEmpty() || words.size > config.maxFragmentWords) return false
        return words.none { plain(it) in RESPONSE_WORDS }
    }

    private fun plain(text: String): String =
        text.lowercase().filter { it.isLetter() || it == '\'' }
}
