package com.vidlingo.feature.asr

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.vidlingo.app.BuildConfig
import com.vidlingo.core.asr.MoonshineTranscriber
import com.vidlingo.core.asr.Pcm16Mono
import com.vidlingo.core.crash.CrashLogStore
import com.vidlingo.core.database.CueDao
import com.vidlingo.core.database.CueEntity
import com.vidlingo.core.diarization.CueSpeakerSplitter
import com.vidlingo.core.diarization.DiarizationEngine
import com.vidlingo.core.diarization.DiarizationModels
import com.vidlingo.core.diarization.EmbeddingEngine
import com.vidlingo.core.diarization.SpeakerTimeline
import com.vidlingo.core.dispatchers.DispatcherProvider
import com.vidlingo.core.media.AudioExtractor
import com.vidlingo.core.media.FilePcmSource
import com.vidlingo.core.media.PcmSource
import com.vidlingo.core.storage.MediaRepository
import com.vidlingo.core.storage.SettingsRepository
import com.vidlingo.core.subtitle.SpeakerLabelAligner
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File

/** 无字幕视频：全片 PCM → Moonshine Base 识别 → 翻译 → 写 source=ASR 的 Cue。 */
class AsrSubtitleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    /** 系统重启后重新调度 Worker 会先要求前台通知；缺此 override 会抛异常。 */
    override suspend fun getForegroundInfo(): ForegroundInfo =
        AsrForegroundNotification.foregroundInfo(applicationContext, id, "字幕生成中", 0)

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface AsrEntryPoint {
        fun mediaRepository(): MediaRepository
        /** 供 P1.3 仪器测试直接造媒体记录；生产路径不使用。 */
        fun mediaDao(): com.vidlingo.core.database.MediaDao
        fun audioExtractor(): AudioExtractor
        fun translationRepository(): AsrTranslationRepository
        fun cueDao(): CueDao
        fun dispatchers(): DispatcherProvider
        fun settingsRepository(): SettingsRepository
    }

    override suspend fun doWork(): Result {
        val mediaId = inputData.getString(KEY_MEDIA_ID) ?: return Result.failure()
        val ep = EntryPointAccessors.fromApplication(applicationContext, AsrEntryPoint::class.java)

        return withContext(ep.dispatchers().io) {
            fun diag(message: String) {
                Log.d(TAG, message)
                CrashLogStore.appendDiagnostic(applicationContext, TAG, message)
            }
            val foregroundThrottle = AsrForegroundThrottle()
            suspend fun report(data: Data) {
                val percent = data.getInt(PROGRESS, 0)
                val stage = data.getString(STAGE).orEmpty()
                setProgress(data)
                if (foregroundThrottle.accept(percent, stage, SystemClock.elapsedRealtime())) {
                    setForeground(
                        AsrForegroundNotification.foregroundInfo(applicationContext, id, stage, percent),
                    )
                }
            }
            suspend fun scanSilences(src: PcmSource, totalMs: Long): List<SilenceSpan> {
                val scanner = AsrAudioPolicy.SilenceScanner()
                var offsetMs = 0L
                while (offsetMs < totalMs) {
                    if (isStopped) break
                    val bytes = src.readChunk(offsetMs, SILENCE_SCAN_READ_MS) ?: break
                    if (bytes.isEmpty()) break
                    scanner.accept(bytes)
                    offsetMs += bytes.size / BYTES_PER_MS
                }
                return scanner.finish()
            }
            diag("start mediaId=$mediaId")
            val perfT0 = SystemClock.elapsedRealtime()
            var tDecodeDone = perfT0
            var tDiarizationDone = perfT0
            var tModelLoaded = perfT0
            var tRecognized = perfT0
            var tBoundaryDone = perfT0
            var tAlignDone = perfT0
            var tTranslated = perfT0
            var moonshineTranscribeMs = 0L
            var speakerTimeline: SpeakerTimeline? = null
            fun failure(reason: String, abortStage: String? = null): Result {
                if (abortStage != null) {
                    AsrPerfLog.abort(applicationContext, perfT0, abortStage)
                }
                return Result.failure(
                    Data.Builder().putString(KEY_FAILURE_REASON, reason).build(),
                )
            }
            val media = ep.mediaRepository().getById(mediaId)
                ?: return@withContext failure("视频不存在")
            val probedMs = probeDurationMs(media.uri)
            val durationMs = AsrDurationPolicy.resolve(media.durationMs, probedMs, DEFAULT_DURATION_MS)
            diag("durationMs metadata=${media.durationMs} probed=$probedMs resolved=$durationMs")
            AsrPerfLog.start(applicationContext, mediaId, durationMs, MODEL_NAME)
            report(progress(0, "解码音频"))

            // Debug-only：仪器测试直接喂现成 PCM，跳过 MediaExtractor 解码，
            // 这样 P1.3 能在 30s bro 片段上跑完整 Worker（Diarization→ASR→对齐→落库）。
            val pcmOverride = inputData.getString(KEY_PCM_PATH_OVERRIDE)
                ?.takeIf { BuildConfig.DEBUG && it.isNotBlank() }
            val forceDiarizationFailure = BuildConfig.DEBUG &&
                inputData.getBoolean(KEY_FORCE_DIARIZATION_FAILURE, false)
            val source = if (pcmOverride != null) {
                diag("debug pcm override=$pcmOverride")
                FilePcmSource(
                    file = File(pcmOverride),
                    sampleRateHz = SAMPLE_RATE_HZ,
                    durationMs = inputData.getLong(KEY_PCM_DURATION_OVERRIDE_MS, -1L),
                    deleteOnClose = false,
                )
            } else {
                ep.audioExtractor().extractPcmSourceWithProgress(
                    media.uri,
                    0L,
                    durationMs,
                    SAMPLE_RATE_HZ,
                ) { fraction ->
                    val decodePercent = (fraction * 5).toInt().coerceIn(0, 5)
                    report(progress(decodePercent, "解码音频 ${(fraction * 100).toInt()}%"))
                } ?: return@withContext failure("音频解码失败，视频可能无音轨")
            }
            tDecodeDone = SystemClock.elapsedRealtime()

            try {
                val decodedDurationMs = source.durationMs
                diag("pcm durationMs=$decodedDurationMs (metadata resolved=$durationMs) cache=${source.fromCache}")
                AsrPerfLog.stage(
                    applicationContext, perfT0, "decodeDone",
                    "pcmDurationMs=$decodedDurationMs cache=${if (source.fromCache) "hit" else "miss"}",
                )
                if (isStopped) return@withContext Result.success()

                val pcmPath = source.filePath
                    ?: return@withContext failure("moonshine_pcm_file_missing")

                // P1-A：串行支路先跑 Diarization。失败一律静默跳过标签，不拖垮 ASR。
                if (forceDiarizationFailure) {
                    diag("diarization force-skipped by debug flag")
                    AsrPerfLog.stage(applicationContext, perfT0, "diarizationSkipped", "debug_forced")
                } else {
                    report(progress(5, "正在分析说话人…"))
                    val tDiarization = SystemClock.elapsedRealtime()
                    speakerTimeline = DiarizationEngine.diarize(
                        context = applicationContext,
                        pcmPath = pcmPath,
                        startMs = 0L,
                        durationMs = decodedDurationMs,
                        overlapMs = 0,
                        onProgress = { doneMs, totalMs ->
                            val percent = AsrProgressMapper.diarizationPercent(doneMs, totalMs)
                            runBlocking { report(progress(percent, "正在分析说话人 ${percent - 5}%")) }
                        },
                    )
                    val timeline = speakerTimeline
                    if (timeline == null) {
                        diag("diarization failed, continuing without speaker labels")
                        AsrPerfLog.stage(applicationContext, perfT0, "diarizationSkipped", "null_timeline")
                    } else {
                        diag(
                            "diarization timeline speakers=${timeline.speakerCount} turns=${timeline.turns.size} " +
                                "switches=${timeline.switchCount} elapsedMs=${timeline.elapsedMs} " +
                                "turnSpeakerCounts=${timeline.turns.groupingBy { it.speakerId }.eachCount().toSortedMap()} " +
                                "turnsHead=${timeline.turns.take(20).joinToString(" ") { "[${it.startMs},${it.endMs},S${it.speakerId + 1}]" }}",
                        )
                        AsrPerfLog.stage(
                            applicationContext, perfT0, "diarizationDone",
                            "speakers=${timeline.speakerCount} turns=${timeline.turns.size} elapsedMs=${SystemClock.elapsedRealtime() - tDiarization}",
                        )
                    }
                }
                tDiarizationDone = SystemClock.elapsedRealtime()
                if (isStopped) return@withContext Result.success()
                report(progress(10, "加载 Moonshine 模型…"))
                val segments = mutableListOf<AsrSegment>()
                val moonshine = MoonshineTranscriber(applicationContext)
                val keyterms = AsrKeytermsPolicy.parse(ep.settingsRepository().asrKeytermsOnce(mediaId))
                if (keyterms.isNotEmpty()) diag("asr keyterms=${keyterms.joinToString(",")}")
                try {
                    val loadMs = moonshine.load()
                    diag("moonshine loadMs=$loadMs pcm=$pcmPath")
                    AsrPerfLog.stage(
                        applicationContext, perfT0, "modelLoaded", "mode=moonshine loadMs=$loadMs",
                    )
                    tModelLoaded = SystemClock.elapsedRealtime()
                    report(progress(10, "Moonshine 识别中…"))
                    val result = moonshine.transcribePcmFile(
                        pcmPath = pcmPath,
                        startMs = 0L,
                        durationMs = decodedDurationMs,
                        chunkMs = CHUNK_MS,
                        overlapMs = OVERLAP_MS,
                        onProgress = { doneMs, totalMs ->
                            // 识别阶段独占 10→50 区间；长音频每 60s 一块，逐块推进而非卡在 10%。
                            // 回调是同步的，report 是 suspend；此处已在 IO 线程，runBlocking 就地执行不切线程。
                            val percent = AsrProgressMapper.recognizePercent(doneMs, totalMs)
                            runBlocking { report(progress(percent, "Moonshine 识别中 ${percent - 10}%")) }
                        },
                        onSegment = { segment ->
                            segments += AsrSegment(
                                startMs = segment.startMs,
                                endMs = segment.endMs.coerceAtMost(decodedDurationMs),
                                text = segment.text.trim(),
                            )
                        },
                    )
                    report(progress(50, "Moonshine 识别完成"))
                    tRecognized = SystemClock.elapsedRealtime()
                    moonshineTranscribeMs = result.transcribeMs
                    diag("moonshine transcribeMs=${result.transcribeMs} segments=${result.segments.size}")
                } catch (t: Throwable) {
                    Log.e(TAG, "moonshine failed", t)
                    return@withContext failure(
                        "moonshine_failed: ${t.message ?: t.javaClass.simpleName}",
                        "FAILED:moonshine_failed",
                    )
                } finally {
                    moonshine.close()
                }
                if (isStopped) return@withContext Result.success()

                diag("asr total segments=${segments.size}")
                AsrPerfLog.stage(
                    applicationContext, perfT0, "recognitionDone", "segments=${segments.size}",
                )
                // native keyterms 在 base-en 上不可用，改用保守文本校正（仅用户填的词）。
                val corrected = if (keyterms.isEmpty()) {
                    segments
                } else {
                    segments.map { it.copy(text = AsrKeytermsCorrector.apply(it.text, keyterms)) }
                }
                if (keyterms.isNotEmpty()) {
                    diag("asr keyterms corrected=${corrected.indices.count { corrected[it].text != segments[it].text }}")
                }
                val filtered = AsrQuality.usableSegments(corrected)
                    .map { it.copy(text = AsrQuality.collapseIntraSentenceRepeat(it.text)) }
                val dialogueSplit = filtered.flatMap(MoonshineDialogueSplit::split)
                val split = AsrQuality.splitLongSegments(dialogueSplit)
                val deduped = AsrQuality.dedupeOverlap(AsrQuality.dedupeRepeats(split))

                report(progress(49, "校准字幕边界…"))
                val silences = scanSilences(source, decodedDurationMs)
                val usable = AsrBoundarySnapper.snap(
                    deduped,
                    silences,
                    AsrBoundarySnapper.Config(mediaDurationMs = decodedDurationMs),
                )
                val moved = usable.withIndex().count { (index, seg) ->
                    val before = deduped.getOrNull(index)
                    before != null && (seg.startMs != before.startMs || seg.endMs != before.endMs)
                }
                diag("asr quality raw=${segments.size} filtered=${filtered.size} dialogueSplit=${dialogueSplit.size} split=${split.size} usable=${usable.size} pauses=${silences.size} snapped=$moved")
                AsrPerfLog.stage(
                    applicationContext, perfT0, "boundaryDone",
                    "pauses=${silences.size} snapped=$moved usable=${usable.size}",
                )
                tBoundaryDone = SystemClock.elapsedRealtime()
                AsrResultPolicy.failureReason(1, 0, usable.size)?.let { reason ->
                    diag("ASR FAILED reason=$reason raw=${segments.size} usable=${usable.size}")
                    AsrPerfLog.abort(applicationContext, perfT0, "FAILED:$reason")
                    report(progress(100, reason))
                    return@withContext failure(reason)
                }
                if (isStopped) return@withContext Result.success()

                val timelineSpeakerCount = speakerTimeline?.turns
                    ?.map { it.speakerId }
                    ?.distinct()
                    ?.size ?: 0

                // 词级强制对齐：只改时间轴并按词切句，失败一律回退原字幕。
                report(progress(49, "词级对齐中…"))
                var aligned = usable
                var faSegments = 0
                var faAligned = 0
                var speakerAwareCues = false
                val wordAligner = MoonshineWordAligner(applicationContext)
                try {
                    val loadMs = wordAligner.load()
                    val fa = wordAligner.align(
                        segments = usable,
                        pcmPath = pcmPath,
                        wordsPerCue = FA_WORDS_PER_CUE,
                        shouldContinue = { !isStopped },
                    )
                    aligned = fa.segments
                    faSegments = usable.size
                    faAligned = fa.alignedSegments

                    // P1.5：拿到 FA 的全部词级时间戳后，先给每个词分配说话人，
                    // 再按“换人必切”重组 cue。大区 Diarization 与 FA 本身都不改。
                    if (fa.words.isNotEmpty()) {
                        // 端侧 7.2MB 标点模型：先恢复句子边界，再让标点成为最高优先级断句点。
                        val punctuated = try {
                            SherpaPunctuation(applicationContext).use { engine ->
                                engine.addPunctuation(fa.words.joinToString(" ") { it.text })
                            }
                        } catch (t: Throwable) {
                            Log.w(TAG, "punctuation failed, using raw words", t)
                            diag("punctuation skipped: ${t.message ?: t.javaClass.simpleName}")
                            ""
                        }
                        val punctResult = PunctuationCueSplitter.apply(fa.words, punctuated)
                        val words = punctResult.words
                        diag("punctuation breaks=${punctResult.breaks.size} words=${words.size}")

                        var cueCentroids: List<FloatArray>? = null
                        var cueVectors: List<FloatArray> = emptyList()
                        val wordEmbeddings = if (timelineSpeakerCount == 1) {
                            val embeddingEngine = EmbeddingEngine(DiarizationModels.get(applicationContext).embedding)
                            val pcmFile = File(pcmPath)
                            // cue 级 embedding 更稳，先用 5 词 cue 求出两个说话人质心。
                            cueVectors = fa.segments.map { seg ->
                                val s = (seg.startMs - 100L).coerceAtLeast(0L)
                                val d = (seg.endMs - seg.startMs + 200L).coerceAtLeast(200L)
                                embeddingEngine.embed(Pcm16Mono.readFloat(pcmFile, s, d))
                            }
                            if (cueVectors.size >= 4) {
                                var idx = 0
                                val use = CueSpeakerSplitter.split(
                                    cues = fa.segments.map { CueSpeakerSplitter.CueAudio(it.startMs, it.endMs) },
                                    source = CueSpeakerSplitter.EmbeddingSource { _, _ -> cueVectors[idx++] },
                                )
                                if (use != null && use.distinct().size == 2) {
                                    cueCentroids = (0 until 2).map { j ->
                                        val members = cueVectors.filterIndexed { i, _ -> use[i] == j }
                                        val sum = FloatArray(members[0].size) { v ->
                                            members.sumOf { it[v].toDouble() }.toFloat()
                                        }
                                        val norm = kotlin.math.sqrt(sum.sumOf { (it * it).toDouble() }).toFloat()
                                        if (norm > 1e-8f) sum.map { it / norm }.toFloatArray() else sum
                                    }
                                }
                            }
                            words.map { w ->
                                val s = (w.startMs - 100L).coerceAtLeast(0L)
                                val d = (w.endMs - w.startMs + 200L).coerceAtLeast(200L)
                                embeddingEngine.embed(Pcm16Mono.readFloat(pcmFile, s, d))
                            }
                        } else {
                            null
                        }
                        val labels = WordSpeakerAssigner.assign(
                            words = words,
                            timeline = speakerTimeline,
                            embeddings = wordEmbeddings,
                            centroids = cueCentroids,
                        )
                        if (cueCentroids == null) {
                            diag("word speaker split skipped: cue centroids unavailable")
                        }
                        if (labels == null) {
                            diag("word speaker split skipped: assigner returned null")
                        }
                        if (labels != null) {
                            val rebuilt = SpeakerAwareCueBuilder.build(
                                words = words.mapIndexed { i, w ->
                                    SpeakerAwareCueBuilder.SpeakerWord(w, labels[i])
                                },
                                segmentBoundaries = usable.map { it.startMs },
                                punctuationBreaks = punctResult.breaks,
                            ).let { built ->
                                val reassigned = run {
                                    val centers = cueCentroids
                                    if (centers != null && cueVectors.size == built.size) {
                                        CueSpeakerReassigner.reassign(built, cueVectors, centers)
                                    } else {
                                        built
                                    }
                                }
                                // P1.5: 吸收 segment 边界/标点/换人叠加产生的 1~2 词碎片，
                                // 避免整条词级路径被 badCues 兜底拒绝。
                                CueFragmentMerger.merge(reassigned)
                            }
                            // 允许 3~4 词短句；只拒绝大量 1~2 词碎片，且回应词不算碎片。
                            val responseWords = setOf("what", "oh", "well", "yes", "no", "all", "right", "okay")
                            val badCues = rebuilt.count { c ->
                                val ts = c.text.split(' ')
                                ts.size <= 2 && ts.none { it.lowercase() in responseWords }
                            }
                            if (rebuilt.isNotEmpty() && badCues * 3 <= rebuilt.size) {
                                aligned = rebuilt
                                speakerAwareCues = true
                                diag("word speaker split cues=${rebuilt.size} speakers=${labels.distinct().size}")
                                AsrPerfLog.stage(
                                    applicationContext, perfT0, "wordSpeakerSplitDone",
                                    "words=${fa.words.size} cues=${rebuilt.size}",
                                )
                            } else {
                                diag("word speaker split rejected: badCues=$badCues/${rebuilt.size}")
                            }
                        }
                    }

                    diag("fa loadMs=$loadMs alignMs=${fa.elapsedMs} aligned=${fa.alignedSegments}/${usable.size} words=${fa.wordCount} cues=${aligned.size}")
                    AsrPerfLog.stage(
                        applicationContext, perfT0, "forcedAlignmentDone",
                        "loadMs=$loadMs alignMs=${fa.elapsedMs} " +
                            "aligned=${fa.alignedSegments}/${usable.size} cues=${aligned.size}",
                    )
                } catch (t: Throwable) {
                    // 模型缺失/原生库加载失败不能影响已经识别出的字幕。
                    Log.w(TAG, "forced alignment failed, keeping original cues", t)
                    diag("fa skipped: ${t.message ?: t.javaClass.simpleName}")
                    AsrPerfLog.stage(applicationContext, perfT0, "forcedAlignmentSkipped", t.javaClass.simpleName)
                } finally {
                    wordAligner.close()
                }
                tAlignDone = SystemClock.elapsedRealtime()
                if (isStopped) return@withContext Result.success()

                // FA 逐段对齐，失败段整段回退会留下 17~20 词超长 cue（多句合并），
                // 这里按词数兜底切分；FA 成功段已 ≤5 词不受影响。
                if (!speakerAwareCues) {
                    val beforeLongSplit = aligned.size
                    aligned = AsrLongCueSplit.apply(aligned, silences)
                    diag("long cue split $beforeLongSplit -> ${aligned.size}")
                }

                // 真机实测 Moonshine 分段起点系统性偏早 ~210ms，整体后移使字幕与语音对齐。
                val shifted = AsrTimingShift.apply(
                    aligned,
                    AsrTimingShift.Config(
                        shiftMs = TIMING_SHIFT_MS,
                        mediaDurationMs = decodedDurationMs,
                    ),
                )
                diag("timing shift +${TIMING_SHIFT_MS}ms cues=${shifted.size}")
                aligned = shifted
                // P1.3 时间校准证据：同一份 PCM 上 Moonshine 原始/平移后 cue 与 Diarization turn 并列打印。
                diag("asr raw starts=${usable.take(24).joinToString(",") { it.startMs.toString() }}")
                diag("asr stored ranges=${aligned.take(24).joinToString(" ") { "[${it.startMs},${it.endMs}]" }}")

                report(progress(50, "翻译字幕"))
                val english = aligned.map { it.text }
                val chinese = if (english.isEmpty()) {
                    emptyList()
                } else {
                    ep.translationRepository().translate(english) { done, total ->
                        report(progress(50 + done * 50 / total.coerceAtLeast(1), "翻译字幕"))
                    }
                }
                tTranslated = SystemClock.elapsedRealtime()
                if (isStopped) return@withContext Result.success()

                val baseCues = aligned.mapIndexed { index, segment ->
                    val en = segment.text
                    val zh = chinese.getOrNull(index).orEmpty()
                    CueEntity(
                        id = "$mediaId:asr:${segment.startMs}:$index",
                        mediaItemId = mediaId,
                        startMs = segment.startMs,
                        endMs = segment.endMs.coerceAtLeast(segment.startMs + 1_000L),
                        zh = zh,
                        en = en,
                        raw = listOf(en, zh).filter { it.isNotBlank() }.joinToString("\n"),
                        source = SOURCE_ASR,
                        speakerId = segment.speakerId,
                    )
                }
                // 兜底：短片上两个说话人声学特征接近时，segmentation 会把他们
                // 粘成同一个 powerset class。此时 diarization 只报 1 人，整段
                // cue 都会被贴成 S1。只在“只有 1 个 speaker”时启用 cue 级
                // embedding + 强制 K=2，绝不影响 bro 这类已识别出多人的长片。
                var forcedLabels: IntArray? = null
                if (!speakerAwareCues && timelineSpeakerCount == 1 && baseCues.size >= CueSpeakerSplitter.Config().minCues) {
                    try {
                        val embeddingEngine = EmbeddingEngine(DiarizationModels.get(applicationContext).embedding)
                        val offset = SpeakerLabelAligner.DEFAULT_TIMING_OFFSET_MS
                        val pcmFile = File(pcmPath)
                        forcedLabels = CueSpeakerSplitter.split(
                            cues = baseCues.map { CueSpeakerSplitter.CueAudio(it.startMs, it.endMs) },
                            source = CueSpeakerSplitter.EmbeddingSource { startMs, endMs ->
                                val readStart = (startMs + offset).coerceAtLeast(0L)
                                val duration = (endMs - startMs).coerceAtLeast(200L)
                                embeddingEngine.embed(Pcm16Mono.readFloat(pcmFile, readStart, duration))
                            },
                        )
                    } catch (t: Throwable) {
                        Log.w(TAG, "cue speaker split failed, keeping timeline labels", t)
                        diag("cue split skipped: ${t.message ?: t.javaClass.simpleName}")
                    }
                }

                // 策略 C 合流点：整句字幕不切，只把 Diarization 时间线贴到 cue 上。
                report(progress(99, "标注说话人…"))
                val alignedLabels = if (speakerAwareCues) {
                    // 词级路径已给出逐词说话人和换人必切 cue，无需再按时间线二次贴标。
                    baseCues.map { SpeakerLabelAligner.LabeledCue(it, it.speakerId, 1f, false) }
                } else {
                    SpeakerLabelAligner.align(
                        cues = baseCues,
                        timeline = speakerTimeline,
                        config = SpeakerLabelAligner.Config(
                            timingOffsetMs = SpeakerLabelAligner.DEFAULT_TIMING_OFFSET_MS,
                        ),
                    )
                }
                val forced = forcedLabels
                val labeled = if (forced != null && forced.size == alignedLabels.size) {
                    alignedLabels.mapIndexed { i, l ->
                        l.copy(speakerId = forced[i], confidence = 1f, isMixed = false)
                    }
                } else {
                    alignedLabels
                }
                if (forced != null) {
                    val counts = forced.toList().groupingBy { it }.eachCount()
                    diag("forced cue split applied counts=$counts")
                    AsrPerfLog.stage(applicationContext, perfT0, "cueSpeakerSplitDone", "cues=${forced.size} counts=$counts")
                }
                val labeledCount = labeled.count { it.speakerId != null }
                diag("speaker labels applied=$labeledCount/${labeled.size} offsetMs=${SpeakerLabelAligner.DEFAULT_TIMING_OFFSET_MS} mixed=${labeled.count { it.isMixed }}")
                AsrPerfLog.stage(
                    applicationContext, perfT0, "speakerLabelDone",
                    "labeled=$labeledCount cues=${labeled.size} offsetMs=${SpeakerLabelAligner.DEFAULT_TIMING_OFFSET_MS}",
                )
                // 标点模型输出规整：句号后单字母降级为逗号、非句首强制小写后重做首字母大写。
                val cleaned = labeled.map { l ->
                    l.copy(cue = l.cue.copy(en = PunctuationNormalizer.clean(l.cue.en))).toCueEntity()
                }
                val cues = CueDeduplicator.dedupeEntities(cleaned)
                if (cues.size != cleaned.size) {
                    diag("adjacent duplicate cues merged: ${cleaned.size} -> ${cues.size}")
                }
                ep.cueDao().deleteForMediaAndSource(mediaId, SOURCE_ASR)
                if (cues.isNotEmpty()) ep.cueDao().insertAll(cues)
                diag("asr cues written=${cues.size}")
                AsrPerfLog.stage(applicationContext, perfT0, "translationDone", "cues=${cues.size}")
                val tEnd = SystemClock.elapsedRealtime()
                AsrPerfLog.summary(
                    context = applicationContext,
                    audioMs = decodedDurationMs,
                    totalMs = tEnd - perfT0,
                    decodeMs = tDecodeDone - perfT0,
                    loadMs = tModelLoaded - tDiarizationDone,
                    recognizeMs = tRecognized - tModelLoaded,
                    postMs = tBoundaryDone - tRecognized,
                    alignMs = tAlignDone - tBoundaryDone,
                    translateMs = tTranslated - tAlignDone,
                    writeMs = tEnd - tTranslated,
                    moonshineTranscribeMs = moonshineTranscribeMs,
                    cueCount = cues.size,
                    faSegments = faSegments,
                    faAligned = faAligned,
                )
                AsrPerfLog.finish(applicationContext, perfT0, cues.size, 0, segments.size)
                report(progress(100, "完成"))
                Result.success(
                    Data.Builder()
                        .putInt(KEY_CUE_COUNT, cues.size)
                        .putInt(KEY_LABELED_COUNT, labeledCount)
                        .build(),
                )
            } finally {
                source.close()
            }
        }
    }

    /** 从媒体文件读真实时长；失败返回 0，交给 AsrDurationPolicy 用默认值。 */
    private fun probeDurationMs(uri: String): Long = runCatching {
        val retriever = android.media.MediaMetadataRetriever()
        try {
            retriever.setDataSource(applicationContext, uri.toUri())
            retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
    }.getOrDefault(0L)

    private fun progress(percent: Int, stage: String): Data = Data.Builder()
        .putInt(PROGRESS, percent.coerceIn(0, 100))
        .putString(STAGE, stage)
        .build()

    companion object {
        private const val TAG = "AsrSubtitleWorker"
        const val KEY_MEDIA_ID = "media_id"
        const val PROGRESS = "asr_progress"
        const val STAGE = "asr_stage"
        const val SAMPLE_RATE_HZ = 16_000
        /** 16kHz 单声道 PCM16 每毫秒字节数；静音扫描窗口换算用。 */
        const val BYTES_PER_MS = SAMPLE_RATE_HZ * 2L / 1_000L
        const val CHUNK_MS = 60_000L
        const val OVERLAP_MS = 1_000L
        const val SILENCE_SCAN_READ_MS = 5_000L
        /** FA 实测 F1@1000 最优的切句粒度（见 ALIGNMENT-TRADEOFF-REPORT.md）。 */
        const val FA_WORDS_PER_CUE = 5
        /** 真机 32 句真值实测分段起点 median −259ms；+250ms 虽令 median 归零但把 8 句本来准的句子推晚，
         *  平移量扫描显示 +100ms 最优（F1@500 0.6984、改善 21 句/变差 2 句，见 txt-vs-backup-comparison.md）。 */
        const val TIMING_SHIFT_MS = 100L
        const val DEFAULT_DURATION_MS = 120_000L
        const val SOURCE_ASR = "ASR"
        const val KEY_CUE_COUNT = "asr_cue_count"
        const val KEY_LABELED_COUNT = "asr_labeled_count"
        const val KEY_FAILURE_REASON = "asr_failure_reason"
        /** Debug-only 仪器测试入口：直接喂 PCM16 文件，跳过 MediaExtractor。 */
        const val KEY_PCM_PATH_OVERRIDE = "debug_pcm_path"
        const val KEY_PCM_DURATION_OVERRIDE_MS = "debug_pcm_duration_ms"
        const val KEY_FORCE_DIARIZATION_FAILURE = "debug_force_diarization_failure"
        const val WORK_NAME_PREFIX = "asr_"
        private const val MODEL_NAME = "moonshine-base"
        fun tagFor(mediaId: String): String = "$WORK_NAME_PREFIX$mediaId"
    }
}
