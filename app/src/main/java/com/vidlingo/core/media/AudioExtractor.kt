package com.vidlingo.core.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import androidx.core.net.toUri
import com.vidlingo.core.crash.CrashLogStore
import com.vidlingo.core.dispatchers.DispatcherProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject

/** 音频抽取接口：ASR 与听写兜底只依赖该接口，便于 fake。 */
interface AudioExtractor {
    suspend fun extractPcm(
        videoUri: String,
        startMs: Long,
        endMs: Long,
        sampleRateHz: Int,
    ): ByteArray?

    /** 带解码进度的变体；默认回退到旧接口，便于测试 fake。 */
    suspend fun extractPcmWithProgress(
        videoUri: String,
        startMs: Long,
        endMs: Long,
        sampleRateHz: Int,
        onProgress: suspend (Float) -> Unit,
    ): ByteArray? = extractPcm(videoUri, startMs, endMs, sampleRateHz)

    /**
     * 文件/内存来源：长视频必须走分块读取，避免整段 PCM 驻留堆内 OOM。
     * 默认用 ByteArray 适配器，保持已有 fake 无需实现新方法。
     */
    suspend fun extractPcmSourceWithProgress(
        videoUri: String,
        startMs: Long,
        endMs: Long,
        sampleRateHz: Int,
        onProgress: suspend (Float) -> Unit,
    ): PcmSource? = extractPcmWithProgress(videoUri, startMs, endMs, sampleRateHz, onProgress)
        ?.let { ByteArrayPcmSource(it, sampleRateHz) }
}

/** MediaExtractor + MediaCodec 解码为 PCM16；需要目标采样率时做线性重采样。 */
class MediaCodecAudioExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
    private val pcmCache: PcmCache,
) : AudioExtractor {
    companion object {
        private const val TAG = "AudioExtractor"
    }
    override suspend fun extractPcm(
        videoUri: String,
        startMs: Long,
        endMs: Long,
        sampleRateHz: Int,
    ): ByteArray? = extractPcmWithProgress(videoUri, startMs, endMs, sampleRateHz) {}

    override suspend fun extractPcmWithProgress(
        videoUri: String,
        startMs: Long,
        endMs: Long,
        sampleRateHz: Int,
        onProgress: suspend (Float) -> Unit,
    ): ByteArray? {
        val source = extractPcmSourceWithProgress(videoUri, startMs, endMs, sampleRateHz, onProgress)
            ?: return null
        return try {
            source.readChunk(0L, source.durationMs)
        } finally {
            source.close()
        }
    }

    /**
     * 边解码边下混+重采样，直接写临时文件。
     *
     * 旧做法先把整段立体声 PCM 攒进 ByteArrayOutputStream，15min 就要 ~172MB，
     * 扩容申请 256MB 直接 OOM（堆上限 192MB），还没开始识别；结尾 toByteArray
     * 又是一次等量分配。现在堆内只保留单个解码块，1h37m 也能稳定解码。
     */
    override suspend fun extractPcmSourceWithProgress(
        videoUri: String,
        startMs: Long,
        endMs: Long,
        sampleRateHz: Int,
        onProgress: suspend (Float) -> Unit,
    ): PcmSource? = withContext(dispatchers.io) {
        fun diag(msg: String) {
            Log.d(TAG, msg)
            CrashLogStore.appendDiagnostic(context, TAG, msg)
        }
        if (!FramePolicy.uriLooksUsable(videoUri) || sampleRateHz <= 0) {
            diag("abort uri_unusable uri=$videoUri rate=$sampleRateHz")
            return@withContext null
        }
        val expectedSamples = PcmRange.plannedSampleCount(startMs, endMs, sampleRateHz)
        if (expectedSamples <= 0) {
            diag("abort bad_range start=$startMs end=$endMs rate=$sampleRateHz")
            return@withContext null
        }
        val expectedBytes = expectedSamples * 2L

        // 命中缓存直接复用：省掉整段解码（长片可省 8min+）。指纹拿不到则跳过缓存。
        val fingerprint = pcmCache.sourceFingerprint(videoUri)
        val cacheKey = fingerprint?.let { (size, modified) ->
            PcmCachePolicy.keyFor(videoUri, size, modified, startMs, endMs, sampleRateHz)
        }
        if (cacheKey != null) {
            val cached = pcmCache.locate(cacheKey, expectedBytes)
            if (cached != null) {
                onProgress(1f)
                return@withContext FilePcmSource(
                    cached, sampleRateHz, deleteOnClose = false, fromCache = true,
                )
            }
        }

        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        val temp = if (cacheKey != null) {
            pcmCache.newTemp(cacheKey)
        } else {
            File.createTempFile("vidlingo_pcm_", ".raw", context.cacheDir)
        }
        var source: FilePcmSource? = null
        try {
            extractor.setDataSource(context, videoUri.toUri(), null)
            diag("setDataSource OK tracks=${extractor.trackCount}")
            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: run {
                val mimes = (0 until extractor.trackCount).joinToString(",") { i ->
                    extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: "?"
                }
                diag("abort no_audio_track tracks=${extractor.trackCount} mimes=$mimes")
                return@withContext null
            }

            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: run {
                diag("abort no_mime track=$trackIndex")
                return@withContext null
            }
            val sourceRate: Int = try {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } catch (_: Exception) {
                sampleRateHz
            }
            val startUs = startMs * 1_000L
            val endUs = endMs * 1_000L

            extractor.selectTrack(trackIndex)
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            diag("audio_track mime=$mime srcRate=$sourceRate startUs=$startUs endUs=$endUs expectedBytes=$expectedBytes")

            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(format, null, null, 0)
            decoder.start()

            // 解码器实际输出声道数以 INFO_OUTPUT_FORMAT_CHANGED 为准（AAC 立体声为 2）。
            // 必须先把交错数据下混成单声道，否则重采样会把 L/R 当一条波形，音频失真。
            var outputChannels = try {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } catch (_: Exception) {
                1
            }
            // 解码器实际输出采样率：HE-AAC(SBR) 的容器声明率可能是实际输出率的一半，
            // 若按容器率建重采样器，PCM 会差近一倍长度，触发 isUsable 失败并被静默吞掉。
            // 以 INFO_OUTPUT_FORMAT_CHANGED 报告的输出率为准；该事件在任何音频帧写入前到达。
            var effectiveRate = sourceRate
            // 跨 AAC 帧保留重采样相位：逐帧 floor(1024/3) 会每帧丢 0.33 样本，
            // 全片累积约 0.1% 时间轴漂移（字幕越到后段越早出现）。
            var resampler: StreamingResampler? = null
            fun rebuildResampler() {
                resampler = if (effectiveRate != sampleRateHz) {
                    StreamingResampler(effectiveRate, sampleRateHz)
                } else {
                    null
                }
            }
            rebuildResampler()
            fun convertBlock(bytes: ByteArray): ByteArray {
                if (bytes.size < 2) return ByteArray(0)
                val interleaved = ShortArray(bytes.size / 2)
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(interleaved)
                val mono = PcmResampler.downmixToMono(interleaved, outputChannels)
                val samples = resampler?.resample(mono) ?: mono
                val out = ByteArray(samples.size * 2)
                ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)
                return out
            }

            val spanUs = (endUs - startUs).coerceAtLeast(1L)
            val info = MediaCodec.BufferInfo()
            var lastReportedUs = startUs
            onProgress(0f)

            BufferedOutputStream(FileOutputStream(temp)).use { output ->
                var inputDone = false
                var idlePolls = 0
                loop@ while (true) {
                    var progressed = false

                    // 一次外层循环尽量喂满所有可用输入 buffer（旧实现每轮只喂一帧，
                    // 且用 10ms 超时等输出，27.5 万帧累积约 46min 纯等待）。
                    while (!inputDone) {
                        val inputIndex = decoder.dequeueInputBuffer(DecodePollPolicy.INPUT_TIMEOUT_US)
                        if (inputIndex < 0) break
                        val inputBuffer = decoder.getInputBuffer(inputIndex) ?: break@loop
                        val size = extractor.readSampleData(inputBuffer, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(
                                inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            val presentationUs = extractor.sampleTime
                            decoder.queueInputBuffer(inputIndex, 0, size, presentationUs, 0)
                            extractor.advance()
                        }
                        progressed = true
                    }

                    // 同样尽量取空所有已就绪输出，短超时避免空转。
                    while (true) {
                        val outputIndex = decoder.dequeueOutputBuffer(info, DecodePollPolicy.OUTPUT_TIMEOUT_US)
                        when {
                            outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                val outFormat = decoder.outputFormat
                                outputChannels = try {
                                    outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                } catch (_: Exception) {
                                    outputChannels
                                }
                                val reportedRate = try {
                                    outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                } catch (_: Exception) {
                                    0
                                }
                                if (reportedRate > 0 && reportedRate != effectiveRate) {
                                    diag("output_rate_changed container=$effectiveRate decoder=$reportedRate mime=$mime")
                                    effectiveRate = reportedRate
                                    rebuildResampler()
                                }
                                progressed = true
                            }

                            outputIndex == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> {
                                progressed = true
                            }

                            outputIndex >= 0 -> {
                                val buffer = decoder.getOutputBuffer(outputIndex)
                                if (buffer != null && info.size > 0 &&
                                    info.presentationTimeUs >= startUs && info.presentationTimeUs <= endUs
                                ) {
                                    buffer.position(info.offset)
                                    buffer.limit(info.offset + info.size)
                                    val bytes = ByteArray(info.size)
                                    buffer.get(bytes)
                                    output.write(convertBlock(bytes))
                                    if (info.presentationTimeUs - lastReportedUs >= 250_000L) {
                                        onProgress(
                                            ((info.presentationTimeUs - startUs).toFloat() / spanUs).coerceIn(0f, 1f),
                                        )
                                        lastReportedUs = info.presentationTimeUs
                                    }
                                }
                                val reachedEnd = info.presentationTimeUs >= endUs ||
                                    (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                                decoder.releaseOutputBuffer(outputIndex, false)
                                progressed = true
                                if (reachedEnd) break@loop
                            }

                            else -> break
                        }
                    }

                    // 输入满且输出空时yield，让出CPU给解码器线程，避免忙等烧核。
                    if (progressed) {
                        idlePolls = 0
                    } else {
                        idlePolls++
                        if (DecodePollPolicy.shouldYield(idlePolls)) {
                            yield()
                            idlePolls = 0
                        }
                    }
                }
            }
            val actualBytes = temp.length()
            if (!PcmCachePolicy.isUsable(temp, expectedBytes)) {
                diag("abort pcm_size_mismatch actual=$actualBytes expected=$expectedBytes delta=${actualBytes - expectedBytes} mime=$mime containerRate=$sourceRate effectiveRate=$effectiveRate")
                return@withContext null
            }
            diag("decodeDone actualBytes=$actualBytes expected=$expectedBytes cacheKey=${cacheKey != null}")
            onProgress(1f)
            val committed = cacheKey?.let { pcmCache.commit(it, temp, expectedBytes) }
            source = if (committed != null) {
                FilePcmSource(committed, sampleRateHz, deleteOnClose = false, fromCache = true)
            } else {
                FilePcmSource(temp, sampleRateHz)
            }
            return@withContext source
        } catch (t: Throwable) {
            val sw = java.io.StringWriter()
            t.printStackTrace(java.io.PrintWriter(sw))
            diag("abort exception ${t.javaClass.simpleName}: ${t.message}\n${sw.toString().take(600)}")
            return@withContext null
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
            if (source == null) {
                runCatching { temp.delete() }
                if (cacheKey != null) pcmCache.discard(cacheKey)
            }
        }
    }
}
