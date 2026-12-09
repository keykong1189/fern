package com.vidlingo.core.asr

import ai.moonshine.voice.JNI
import ai.moonshine.voice.Transcriber
import android.content.Context
import java.io.Closeable
import java.io.File
import java.io.RandomAccessFile

/**
 * v3.5.7 对照实验：Moonshine Base 英文并行 ASR 引擎。
 *
 * App 唯一的本地语音识别引擎；Worker 通过本类复用已解码的 PCM 文件。
 * 0.1.6 的 loadFromAssets 只接受 AppCompatActivity，而宿主是 ComponentActivity，
 * 因此这里先把 assets 落到内部 files 目录，再走官方 loadFromFiles；模型文件名与
 * loadFromAssets 完全一致（encoder_model.ort / decoder_model_merged.ort / tokenizer.bin）。
 */
class MoonshineTranscriber(private val context: Context) : Closeable {
    private var transcriber: Transcriber? = null

    fun isLoaded(): Boolean = transcriber?.isLoaded == true

    /**
     * 设置专名偏置：Moonshine 0.1.6 原生支持，失败不影响识别主流程。
     * 必须在 load() 之后、transcribe 之前调用。
     */
    fun setKeyterms(terms: List<String>) {
        if (terms.isEmpty()) return
        runCatching { transcriber?.setKeyterms(terms) }
            .onFailure { first ->
                android.util.Log.w("MoonshineTranscriber", "setKeyterms failed, trying context", first)
                // base-en 的 native keyterms 可能返回 Unknown error；退到官方上下文接口。
                runCatching { transcriber?.setContext(terms.joinToString(", ")) }
                    .onFailure { android.util.Log.w("MoonshineTranscriber", "setContext failed", it) }
            }
    }

    /** @return 模型加载耗时（ms）。重复调用会先关闭旧实例。 */
    @Synchronized
    fun load(): Long {
        close()
        val started = System.nanoTime()
        val dir = prepareModelFiles()
        val t = Transcriber()
        t.loadFromFiles(dir.absolutePath, JNI.MOONSHINE_MODEL_ARCH_BASE)
        transcriber = t
        return (System.nanoTime() - started) / 1_000_000L
    }

    /**
     * @param pcmPath 16kHz 单声道 PCM16 文件
     * @param startMs 从该时间点开始识别
     * @param durationMs null 表示到文件末尾
     * @param chunkMs 单次送模型的窗口长度（长音频分段）
     * @param overlapMs 窗口重叠，用于避免边界切词
     */
    fun transcribePcmFile(
        pcmPath: String,
        startMs: Long = 0L,
        durationMs: Long? = null,
        chunkMs: Long = DEFAULT_CHUNK_MS,
        overlapMs: Long = DEFAULT_OVERLAP_MS,
        onSegment: ((MoonshineSegment) -> Unit)? = null,
        /** 分块识别进度回调：[doneMs] 已处理时长、[totalMs] 总时长。同步调用，供 Worker 上报 UI。 */
        onProgress: ((doneMs: Long, totalMs: Long) -> Unit)? = null,
    ): MoonshineResult {
        val engine = transcriber ?: error("Moonshine model not loaded; call load() first")
        require(chunkMs > overlapMs && overlapMs >= 0) { "invalid chunk/overlap" }
        val file = File(pcmPath)
        require(file.exists()) { "PCM file not found: $pcmPath" }

        val started = System.nanoTime()
        val total = durationMs ?: (Pcm16Mono.durationMs(file.length()) - startMs)
        require(total > 0) { "empty PCM range" }

        val segments = mutableListOf<MoonshineSegment>()
        var previousWords: List<String> = emptyList()
        // P1.0：窗口规划抽成纯 JVM 类，短输入/尾段不再被静默丢弃；见 AsrWindowPlanner。
        val windows = AsrWindowPlanner.plan(total, chunkMs, overlapMs)
        for (window in windows) {
            val offset = startMs + window.startMs
            val len = window.durationMs
            val pcm = Pcm16Mono.readFloat(file, offset, len)
            val transcript = engine.transcribeWithoutStreaming(pcm, SAMPLE_RATE_HZ)
            val lines = transcript.lines
                .map { it.text.trim() to it }
                .filter { it.first.isNotEmpty() }
            val allWords = lines.flatMap { OverlapDeduper.words(it.first) }
            val joined = allWords.joinToString(" ")
            val drop = OverlapDeduper.dropCount(previousWords, joined, overlapMs)
            var seen = 0
            lines.forEach { (text, line) ->
                val lineWords = OverlapDeduper.words(text)
                val kept = lineWords.drop((drop - seen).coerceAtLeast(0))
                seen += lineWords.size
                if (kept.isNotEmpty()) {
                    val relStart = (line.startTime * 1000f).toLong().coerceAtLeast(0L)
                    val relDuration = (line.duration * 1000f).toLong().coerceAtLeast(1L)
                    val segment = MoonshineSegment(
                        offset + relStart,
                        offset + relStart + relDuration,
                        kept.joinToString(" "),
                    )
                    segments += segment
                    onSegment?.invoke(segment)
                }
            }
            previousWords = allWords
            // 每识别完一块上报进度，用「当前窗口实际读到的末端」，避免重叠进度提前报满。
            onProgress?.invoke(
                (window.startMs + window.durationMs).coerceAtMost(total).coerceAtLeast(0L),
                total,
            )
        }
        return MoonshineResult(
            text = segments.joinToString(" ") { it.text },
            segments = segments,
            loadMs = null,
            transcribeMs = (System.nanoTime() - started) / 1_000_000L,
        )
    }

    /** App 启动后台预热：把 141MB assets 落盘，避免用户点「开始生成」时阻塞。 */
    fun warmUpAssets() {
        prepareModelFiles()
    }

    private fun prepareModelFiles(): File = synchronized(ASSET_LOCK) {
        val dir = File(context.filesDir, "moonshine/base-en")
        dir.mkdirs()
        if (ModelAssetPolicy.needsCopy(dir, MODEL_FILES)) {
            MODEL_FILES.forEach { name ->
                val target = File(dir, name)
                if (!target.exists() || target.length() <= 0) {
                    context.assets.open("base-en/$name").use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
        }
        dir
    }

    @Synchronized
    override fun close() {
        transcriber?.close()
        transcriber = null
    }

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
        const val DEFAULT_CHUNK_MS = 60_000L
        const val DEFAULT_OVERLAP_MS = 1_000L
        val MODEL_FILES = listOf("encoder_model.ort", "decoder_model_merged.ort", "tokenizer.bin")
        /** 跨 Application/Worker 实例共享，避免预热与任务同时复制同一份 141MB 资产。 */
        private val ASSET_LOCK = Any()
    }
}

data class MoonshineSegment(val startMs: Long, val endMs: Long, val text: String)

data class MoonshineResult(
    val text: String,
    val segments: List<MoonshineSegment>,
    val loadMs: Long?,
    val transcribeMs: Long,
)

/** 纯 JVM PCM16 工具，便于单测。 */
object Pcm16Mono {
    fun durationMs(byteLength: Long): Long = byteLength / 32L // 16kHz * 2B/sample

    fun readFloat(file: File, offsetMs: Long, durationMs: Long): FloatArray =
        readFloatRange(file, offsetMs, durationMs)

    /**
     * 读取任意时间窗的 PCM16 单声道样本，供强制对齐使用。
     * 越界部分按 0 补齐，避免段尾 ±300ms 窗口越界时抛异常。
     */
    fun readFloatRange(
        file: File,
        offsetMs: Long,
        durationMs: Long,
        totalDurationMs: Long = durationMs(file.length()),
    ): FloatArray {
        require(offsetMs >= 0L && durationMs > 0L) { "invalid PCM range" }
        val sampleCount = (durationMs * SAMPLES_PER_MS).toInt()
        val out = FloatArray(sampleCount)
        val availableSamples = ((totalDurationMs - offsetMs).coerceAtLeast(0L) * SAMPLES_PER_MS).toLong()
        val toRead = minOf(sampleCount.toLong(), availableSamples).toInt()
        if (toRead <= 0) return out
        RandomAccessFile(file, "r").use { reader ->
            reader.seek(offsetMs * 32L) // 16kHz * 2 bytes/sample
            val bytes = ByteArray(toRead * 2)
            reader.readFully(bytes)
            for (i in 0 until toRead) {
                val lo = bytes[i * 2].toInt() and 0xFF
                val hi = bytes[i * 2 + 1].toInt() and 0xFF
                out[i] = ((lo or (hi shl 8)).toShort().toInt() / 32768f)
            }
        }
        return out
    }

    private const val SAMPLES_PER_MS = 16
    private const val SAMPLE_RATE_HZ = 16_000
}

/** 重叠窗口去重：丢弃当前块开头与上一块结尾重复的整词。 */
object OverlapDeduper {
    private val wordRegex = Regex("[A-Za-z0-9']+")

    fun words(text: String): List<String> =
        wordRegex.findAll(text.lowercase()).map { it.value }.toList()

    fun dropCount(previousWords: List<String>, currentText: String, overlapMs: Long): Int {
        if (previousWords.isEmpty() || overlapMs <= 0) return 0
        val current = words(currentText)
        if (current.isEmpty()) return 0
        // 1s 重叠最多约 5 个英文词；留余量到 8。
        val maxWords = minOf(8, (overlapMs / 200L).toInt().coerceAtLeast(1))
        val limit = minOf(maxWords, previousWords.size, current.size)
        for (n in limit downTo 1) {
            if (previousWords.takeLast(n) == current.take(n)) return n
        }
        return 0
    }
}
