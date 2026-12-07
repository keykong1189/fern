package com.vidlingo.feature.asr

import android.content.Context
import android.os.SystemClock
import com.k2fsa.sherpa.onnx.ForcedAligner
import com.k2fsa.sherpa.onnx.ForcedAlignerConfig
import com.vidlingo.core.asr.ModelAssetPolicy
import com.vidlingo.core.asr.Pcm16Mono
import java.io.Closeable
import java.io.File

/**
 * Moonshine base-en 不返回词级时间戳（实测 TranscriptLine.words 全空）。
 * 本类用 sherpa-onnx MFA 英文强制对齐器给已识别的字幕补词级边界，
 * 再按固定词数重组 cue，提升字幕与语音的同步精度。
 *
 * 设计约束：
 * - 只改时间轴/切句，不重新识别文本；
 * - 任何一段对齐失败都保留原段，绝不因此中断 ASR；
 * - 对齐器实例可复用，任务结束必须 close() 释放 native 指针。
 */
class MoonshineWordAligner(private val context: Context) : Closeable {
    private var aligner: ForcedAligner? = null

    /** 复制模型并返回加载耗时（ms）；重复调用会先释放旧实例。 */
    @Synchronized
    fun load(): Long {
        close()
        val started = SystemClock.elapsedRealtime()
        val dir = prepareModelFiles()
        val config = ForcedAlignerConfig(
            modelDir = dir.absolutePath,
            lexicon = File(dir, LEXICON).absolutePath,
        )
        aligner = ForcedAligner(config = config)
        return SystemClock.elapsedRealtime() - started
    }

    fun isLoaded(): Boolean = aligner != null

    /**
     * 对已切句、已吸附静音边界的字幕做词级对齐。
     * @param shouldContinue 任务取消时中止后续对齐；未处理段原样保留。
     */
    fun align(
        segments: List<AsrSegment>,
        pcmPath: String,
        wordsPerCue: Int = DEFAULT_WORDS_PER_CUE,
        shouldContinue: () -> Boolean = { true },
    ): ForcedAlignmentResult {
        val engine = aligner ?: error("Forced aligner not loaded; call load() first")
        val started = SystemClock.elapsedRealtime()
        val file = File(pcmPath)
        require(file.exists()) { "PCM file not found: $pcmPath" }
        val totalMs = Pcm16Mono.durationMs(file.length())
        val out = mutableListOf<AsrSegment>()
        val allWords = mutableListOf<AlignedWord>()
        var aligned = 0

        for ((index, segment) in segments.withIndex()) {
            if (!shouldContinue()) {
                out += segment
                continue
            }
            val words = runCatching { alignWordsOne(engine, file, segment, index, totalMs) }
                .getOrNull()
            if (words.isNullOrEmpty()) {
                out += segment
                continue
            }
            allWords += words
            out += ForcedCueBuilder.group(words, wordsPerCue)
            aligned++
        }
        return ForcedAlignmentResult(
            segments = out,
            words = allWords,
            alignedSegments = aligned,
            failedSegments = segments.size - aligned,
            wordCount = allWords.size,
            elapsedMs = SystemClock.elapsedRealtime() - started,
        )
    }

    /** 返回该段所有词的绝对毫秒边界；失败时返回空列表，由调用方回退。 */
    private fun alignWordsOne(
        engine: ForcedAligner,
        pcmFile: File,
        segment: AsrSegment,
        segmentIndex: Int,
        totalMs: Long,
    ): List<AlignedWord> {
        val text = ForcedCueBuilder.tokenize(segment.text).joinToString(" ")
        if (text.isEmpty()) return emptyList()
        val windowStart = (segment.startMs - PAD_MS).coerceAtLeast(0L)
        val windowEnd = (segment.endMs + PAD_MS).coerceAtMost(totalMs)
        if (windowEnd - windowStart < MIN_WINDOW_MS) return emptyList()
        val samples = Pcm16Mono.readFloatRange(
            file = pcmFile,
            offsetMs = windowStart,
            durationMs = windowEnd - windowStart,
            totalDurationMs = totalMs,
        )
        val stream = engine.createStream()
        try {
            stream.acceptWaveform(samples, SAMPLE_RATE_HZ)
            val result = engine.compute(stream, text)
            val tier = result.tiers.firstOrNull { it.name == WORDS_TIER } ?: return emptyList()
            return tier.intervals
                .filter { it.text.isNotBlank() }
                .map {
                    AlignedWord(
                        startMs = (windowStart + it.start * 1_000f).toLong().coerceIn(0L, totalMs),
                        endMs = (windowStart + it.end * 1_000f).toLong().coerceIn(0L, totalMs),
                        text = it.text.trim(),
                        segmentIndex = segmentIndex,
                    )
                }
                .filter { it.endMs > it.startMs }
        } finally {
            stream.release()
        }
    }

    private fun prepareModelFiles(): File = synchronized(ASSET_LOCK) {
        val dir = File(context.filesDir, "forced-alignment/$MODEL_NAME")
        dir.mkdirs()
        if (!ModelAssetPolicy.needsCopy(dir, MODEL_FILES)) return@synchronized dir
        MODEL_FILES.forEach { name ->
            val target = File(dir, name)
            if (target.exists() && target.length() > 0L) return@forEach
            val tmp = File(dir, "$name.tmp")
            runCatching {
                context.assets.open("forced-alignment/$MODEL_NAME/$name").use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                target.delete()
                if (!tmp.renameTo(target)) error("rename failed: $name")
            }.onFailure { throw IllegalStateException("copy FA asset failed: $name", it) }
        }
        dir
    }

    @Synchronized
    override fun close() {
        aligner?.release()
        aligner = null
    }

    companion object {
        private const val TAG = "MoonshineWordAligner"
        const val SAMPLE_RATE_HZ = 16_000
        const val DEFAULT_WORDS_PER_CUE = 5
        private const val MODEL_NAME = "english-mfa-v3.1.0"
        private const val LEXICON = "lexicon.txt"
        private const val WORDS_TIER = "words"
        private const val PAD_MS = 300L
        private const val MIN_WINDOW_MS = 100L
        private const val MIN_WORDS_TO_SPLIT = 2
        private val MODEL_FILES = listOf(
            "meta.json", "final.alimdl", "tree", "lda.mat", "phones.txt", LEXICON,
        )
        /** 与 Moonshine 资产预热共享语义：多个 Worker 不会并发复制同一份资产。 */
        private val ASSET_LOCK = Any()
    }
}

/** 词级时间戳。start/end 为整段音频中的绝对毫秒。 */
data class AlignedWord(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    /** 来源 Moonshine segment 下标，便于回溯原句。 */
    val segmentIndex: Int = -1,
)

data class ForcedAlignmentResult(
    val segments: List<AsrSegment>,
    /** 全片词级时间戳，供说话人切分与换人必切使用。 */
    val words: List<AlignedWord> = emptyList(),
    val alignedSegments: Int,
    val failedSegments: Int,
    val wordCount: Int,
    val elapsedMs: Long,
)

/** 纯逻辑：词分组与失败回退，便于 JVM 单测。 */
object ForcedCueBuilder {
    private val WORD_RE = Regex("[A-Za-z0-9']+")

    fun tokenize(text: String): List<String> =
        WORD_RE.findAll(text).map { it.value }.toList()

    /** 每 N 词合成一个 cue；词边界决定 cue 边界，文本保持对齐结果原文。 */
    fun group(words: List<AlignedWord>, wordsPerCue: Int): List<AsrSegment> {
        require(wordsPerCue > 0) { "wordsPerCue must be positive" }
        val out = mutableListOf<AsrSegment>()
        var index = 0
        while (index < words.size) {
            val endIndex = minOf(index + wordsPerCue, words.size)
            val group = words.subList(index, endIndex)
            val start = group.first().startMs
            val end = maxOf(group.last().endMs, start + 1L)
            out += AsrSegment(start, end, group.joinToString(" ") { it.text })
            index = endIndex
        }
        return out
    }

    /**
     * 单段失败时保留原字幕，已成功段用拆分结果替换。
     * @param wordsByIndex 原始 segment 下标 → 词级时间戳
     */
    fun withFallback(
        original: List<AsrSegment>,
        wordsByIndex: Map<Int, List<AlignedWord>>,
        wordsPerCue: Int,
    ): List<AsrSegment> = original.flatMapIndexed { index, segment ->
        val words = wordsByIndex[index]
        if (words.isNullOrEmpty() || words.size < 2) listOf(segment)
        else group(words, wordsPerCue)
    }
}
