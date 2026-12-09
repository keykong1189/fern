package com.vidlingo.core.diarization

import com.vidlingo.core.asr.Pcm16Mono
import java.io.File
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * End-to-end diarization: PCM -> segmentation -> per-block speaker embeddings
 * -> agglomerative clustering -> global timeline. No ASR involvement.
 *
 * P1.2 change vs POC: default overlap is 0 (the A/C decision). The POC default
 * of 500 produced 14 turns; 0 produces the verified 10 turns / 3 speakers.
 */
class DiarizationPipeline(
    private val segmentation: SegmentationEngine,
    private val embedding: EmbeddingEngine,
    private val clusterer: SpeakerClusterer,
    private val blockMs: Int = 5000,
    private val minSoloFrames: Int = 20, // ~357 ms at 17.86 ms/frame
    /** Debug-only offline tuning hook; no-op in production. */
    private val onArtifacts: ((Artifacts) -> Unit)? = null,
) {
    /** Intermediate artifacts captured before speaker clustering for offline sweeps. */
    data class Artifacts(
        val units: List<SpeakerClusterer.Unit>,
        val frameClasses: IntArray,
        val frameBlock: IntArray,
        val frameMs: Float,
        val globalIds: IntArray,
        val unitLocal: IntArray,
        val durationMs: Long,
    )

    data class Timings(
        var segmentationMs: Long = 0,
        var embeddingMs: Long = 0,
        var embeddingCount: Int = 0,
        var clusteringMs: Long = 0,
        var stitchingMs: Long = 0,
        var chunkTimingsMs: List<Long> = emptyList(),
    )

    data class Result(
        val timeline: List<SpeakerTurn>,
        val stats: TimelineStitcher.LengthStats,
        val speakerCount: Int,
        val frameCount: Int,
        val activeFrameRatio: Double,
        val switchCount: Int,
        val unitCount: Int,
        val timings: Timings,
        val frameClassHistogram: IntArray,
    )

    fun run(
        pcm: FloatArray,
        overlapMs: Int = 0,
        onProgress: ((doneMs: Long, totalMs: Long) -> Unit)? = null,
    ): Result {
        val timings = Timings()
        val totalMs = (pcm.size / 16L).coerceAtLeast(1L)
        onProgress?.invoke(0L, totalMs)

        val t0 = System.currentTimeMillis()
        val seg = segmentation.segment(pcm, overlapMs)
        timings.segmentationMs = System.currentTimeMillis() - t0
        // 分段覆盖整段音频；随后 embedding/聚类仍可能耗时数分钟，
        // 因此按 1/3 → 2/3 → 完成三段上报，避免进度条卡死。
        onProgress?.invoke(totalMs / 3, totalMs)
        timings.chunkTimingsMs = seg.chunkTimingsMs
        if (seg.classes.isEmpty()) {
            onProgress?.invoke(totalMs, totalMs)
            return Result(
                emptyList(), TimelineStitcher.lengthStats(emptyList()), 0, 0,
                0.0, 0, 0, timings, IntArray(7)
            )
        }

        val frameMs = seg.frameMs
        val frames = seg.classes
        val histogram = IntArray(7)
        for (c in frames) histogram[c]++

        val numBlocks = maxOf(1, ((frames.size * frameMs) / blockMs).roundToInt())
        val blockOfFrame = IntArray(frames.size) { f ->
            minOf(numBlocks - 1, floor(f * frameMs / blockMs).toInt())
        }

        val units = mutableListOf<SpeakerClusterer.Unit>()
        val unitKeyToIndex = HashMap<Pair<Int, Int>, Int>()
        val samplesPerFrame = (16000.0 * frameMs / 1000.0).roundToInt().coerceAtLeast(1)
        val tEmb = System.currentTimeMillis()
        for (b in 0 until numBlocks) {
            for (local in 0..2) {
                val chunks = mutableListOf<FloatArray>()
                val lengths = mutableListOf<Int>()
                for (f in frames.indices) {
                    if (blockOfFrame[f] != b) continue
                    val active = SegmentationEngine.POWERSET[frames[f]]
                    if (active.size == 1 && active.first() == local) {
                        val start = f * samplesPerFrame
                        val end = minOf(start + samplesPerFrame, pcm.size)
                        if (start < end) {
                            chunks.add(pcm.copyOfRange(start, end))
                            lengths.add(end - start)
                        }
                    }
                }
                val totalLen = lengths.sum()
                if (totalLen < minSoloFrames * samplesPerFrame) continue
                val snippet = FloatArray(totalLen)
                var off = 0
                for (chunk in chunks) {
                    System.arraycopy(chunk, 0, snippet, off, chunk.size)
                    off += chunk.size
                }
                val embeddingVec = embedding.embed(snippet)
                timings.embeddingCount++
                unitKeyToIndex[Pair(b, local)] = units.size
                units.add(
                    SpeakerClusterer.Unit(
                        startMs = b * blockMs,
                        endMs = minOf((b + 1) * blockMs, (frames.size * frameMs).roundToInt()),
                        embedding = embeddingVec,
                    )
                )
            }
        }
        timings.embeddingMs = System.currentTimeMillis() - tEmb
        onProgress?.invoke(totalMs * 2 / 3, totalMs)

        val tCluster = System.currentTimeMillis()
        val globalIds = clusterIds(units, totalMs)
        timings.clusteringMs = System.currentTimeMillis() - tCluster
        val localIds = IntArray(units.size)
        for ((k, v) in unitKeyToIndex) localIds[v] = k.second
        onArtifacts?.invoke(
            Artifacts(units, frames.toIntArray(), blockOfFrame, frameMs, globalIds, localIds, totalMs),
        )

        val frameToGlobal = IntArray(frames.size) { -1 }
        for (f in frames.indices) {
            val active = SegmentationEngine.POWERSET[frames[f]]
            if (active.isEmpty()) continue
            val b = blockOfFrame[f]
            for (local in active) {
                val idx = unitKeyToIndex[Pair(b, local)] ?: continue
                frameToGlobal[f] = globalIds[idx]
                break
            }
        }

        val tStitch = System.currentTimeMillis()
        val turns = TimelineStitcher.stitch(frames, frameToGlobal, frameMs)
        timings.stitchingMs = System.currentTimeMillis() - tStitch
        onProgress?.invoke(totalMs, totalMs)

        val activeFrames = frames.count { it != 0 }
        var switches = 0
        for (i in 1 until turns.size) {
            if (turns[i].speakerId != turns[i - 1].speakerId) switches++
        }

        return Result(
            timeline = turns,
            stats = TimelineStitcher.lengthStats(turns),
            speakerCount = if (globalIds.isEmpty()) 0 else (globalIds.maxOrNull()!! + 1),
            frameCount = frames.size,
            activeFrameRatio = if (frames.isEmpty()) 0.0 else activeFrames.toDouble() / frames.size,
            switchCount = switches,
            unitCount = units.size,
            timings = timings,
            frameClassHistogram = histogram,
        )
    }

    /**
     * P1.4 streaming variant for long files: never materializes the whole PCM.
     * 5s blocks (≈640KB float) keep heap flat on mid-range devices; LSTM state
     * is carried across blocks so results stay equivalent to [run].
     */
    fun runFromFile(
        file: File,
        startMs: Long = 0L,
        durationMs: Long,
        overlapMs: Int = 0,
        onProgress: ((doneMs: Long, totalMs: Long) -> Unit)? = null,
    ): Result {
        require(overlapMs == 0) { "streaming diarization supports overlap=0 only" }
        val timings = Timings()
        segmentation.resetState()
        val classes = mutableListOf<Int>()
        val frameBlock = mutableListOf<Int>()
        val histogram = IntArray(7)
        val units = mutableListOf<SpeakerClusterer.Unit>()
        val unitKeyToIndex = HashMap<Pair<Int, Int>, Int>()
        val samplesPerFrame = (16000.0 * (1000.0 / 56.0) / 1000.0).roundToInt()
        var frameMs = 1000f / 56f
        var pos = 0L
        var block = 0
        var segmentationMs = 0L
        onProgress?.invoke(0L, durationMs)

        val tEmb = System.currentTimeMillis()
        while (pos < durationMs) {
            val len = minOf(blockMs.toLong(), durationMs - pos)
            val tSeg = System.currentTimeMillis()
            val samples = Pcm16Mono.readFloat(file, startMs + pos, len)
            val seg = segmentation.segmentChunk(samples, 0)
            segmentationMs += System.currentTimeMillis() - tSeg
            if (seg.classes.isNotEmpty()) {
                frameMs = seg.frameMs
                seg.classes.forEach { c ->
                    classes.add(c)
                    frameBlock.add(block)
                    histogram[c]++
                }
                val localFrames = seg.classes
                for (local in 0..2) {
                    val chunks = mutableListOf<FloatArray>()
                    var totalLen = 0
                    for (f in localFrames.indices) {
                        val active = SegmentationEngine.POWERSET[localFrames[f]]
                        if (active.size != 1 || active.first() != local) continue
                        val s = f * samplesPerFrame
                        val e = minOf(s + samplesPerFrame, samples.size)
                        if (s >= e) continue
                        chunks += samples.copyOfRange(s, e)
                        totalLen += e - s
                    }
                    if (totalLen < minSoloFrames * samplesPerFrame) continue
                    val snippet = FloatArray(totalLen)
                    var off = 0
                    for (chunk in chunks) {
                        System.arraycopy(chunk, 0, snippet, off, chunk.size)
                        off += chunk.size
                    }
                    val embeddingVec = embedding.embed(snippet)
                    timings.embeddingCount++
                    unitKeyToIndex[Pair(block, local)] = units.size
                    units.add(
                        SpeakerClusterer.Unit(
                            startMs = pos.toInt(),
                            endMs = (pos + len).toInt(),
                            embedding = embeddingVec,
                        ),
                    )
                }
            }
            pos += len
            block++
            onProgress?.invoke(pos, durationMs)
        }
        timings.segmentationMs = segmentationMs
        timings.embeddingMs = System.currentTimeMillis() - tEmb - segmentationMs

        if (classes.isEmpty()) {
            onProgress?.invoke(durationMs, durationMs)
            return Result(emptyList(), TimelineStitcher.lengthStats(emptyList()), 0, 0, 0.0, 0, 0, timings, histogram)
        }

        val frames = classes.toTypedArray()
        val tCluster = System.currentTimeMillis()
        val globalIds = clusterIds(units, durationMs)
        timings.clusteringMs = System.currentTimeMillis() - tCluster
        val localIds = IntArray(units.size)
        for ((k, v) in unitKeyToIndex) localIds[v] = k.second
        onArtifacts?.invoke(
            Artifacts(units, frames.toIntArray(), frameBlock.toIntArray(), frameMs, globalIds, localIds, durationMs),
        )

        val frameToGlobal = IntArray(frames.size) { -1 }
        for (f in frames.indices) {
            val active = SegmentationEngine.POWERSET[frames[f]]
            if (active.isEmpty()) continue
            val b = frameBlock[f]
            for (local in active) {
                val idx = unitKeyToIndex[Pair(b, local)] ?: continue
                frameToGlobal[f] = globalIds[idx]
                break
            }
        }

        val tStitch = System.currentTimeMillis()
        val turns = TimelineStitcher.stitch(frames, frameToGlobal, frameMs)
        timings.stitchingMs = System.currentTimeMillis() - tStitch
        onProgress?.invoke(durationMs, durationMs)
        val activeFrames = frames.count { it != 0 }
        var switches = 0
        for (i in 1 until turns.size) if (turns[i].speakerId != turns[i - 1].speakerId) switches++
        return Result(
            timeline = turns,
            stats = TimelineStitcher.lengthStats(turns),
            speakerCount = if (globalIds.isEmpty()) 0 else globalIds.maxOrNull()!! + 1,
            frameCount = frames.size,
            activeFrameRatio = activeFrames.toDouble() / frames.size,
            switchCount = switches,
            unitCount = units.size,
            timings = timings,
            frameClassHistogram = histogram,
        )
    }

    /**
     * P1.4 tuning: long files use 15-minute local windows (max 3 speakers per
     * window, centroid ID alignment across windows). Short clips keep the
     * original global clustering so the 30s / 3-speaker baseline is unchanged.
     */
    private fun clusterIds(units: List<SpeakerClusterer.Unit>, durationMs: Long): IntArray =
        if (durationMs >= LOCAL_MIN_DURATION_MS) {
            clusterer.clusterLocal(
                units,
                windowMs = LOCAL_WINDOW_MS,
                maxPerWindow = LOCAL_MAX_PER_WINDOW,
                mapThreshold = LOCAL_MAP_THRESHOLD,
                localThreshold = LOCAL_THRESHOLD,
            )
        } else {
            clusterer.cluster(units)
        }

    private companion object {
        const val LOCAL_MIN_DURATION_MS = 1_800_000L
        const val LOCAL_WINDOW_MS = 900_000L
        const val LOCAL_MAX_PER_WINDOW = 3
        const val LOCAL_MAP_THRESHOLD = 0.60f
        const val LOCAL_THRESHOLD = 0.65f
    }
}
