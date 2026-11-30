package com.vidlingo.core.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.core.net.toUri
import com.vidlingo.core.dispatchers.DispatcherProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject

/** 音频抽取接口：Whisper ASR 与听写兜底只依赖该接口，便于 fake。 */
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
}

/** MediaExtractor + MediaCodec 解码为 PCM16；需要目标采样率时做线性重采样。 */
class MediaCodecAudioExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : AudioExtractor {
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
    ): ByteArray? = withContext(dispatchers.io) {
        if (!FramePolicy.uriLooksUsable(videoUri) || sampleRateHz <= 0) return@withContext null
        val expectedSamples = PcmRange.plannedSampleCount(startMs, endMs, sampleRateHz)
        if (expectedSamples <= 0) return@withContext null

        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            extractor.setDataSource(context, videoUri.toUri(), null)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return@withContext null

            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext null
            val sourceRate: Int = try {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } catch (_: Exception) {
                sampleRateHz
            }
            val startUs = startMs * 1_000L
            val endUs = endMs * 1_000L

            extractor.selectTrack(trackIndex)
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(format, null, null, 0)
            decoder.start()

            val output = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            val timeoutUs = 10_000L
            val spanUs = (endUs - startUs).coerceAtLeast(1L)
            var lastReportedUs = startUs
            onProgress(0f)

            loop@ while (true) {
                val inputIndex = decoder.dequeueInputBuffer(timeoutUs)
                if (inputIndex >= 0) {
                    val inputBuffer = decoder.getInputBuffer(inputIndex) ?: break@loop
                    val size = extractor.readSampleData(inputBuffer, 0)
                    if (size < 0) {
                        decoder.queueInputBuffer(
                            inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                        )
                    } else {
                        val presentationUs = extractor.sampleTime
                        decoder.queueInputBuffer(inputIndex, 0, size, presentationUs, 0)
                        extractor.advance()
                    }
                }

                while (true) {
                    val outputIndex = decoder.dequeueOutputBuffer(info, timeoutUs)
                    when {
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED ||
                            outputIndex == MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit

                        outputIndex >= 0 -> {
                            val buffer = decoder.getOutputBuffer(outputIndex)
                            if (buffer != null && info.size > 0 &&
                                info.presentationTimeUs >= startUs && info.presentationTimeUs <= endUs
                            ) {
                                buffer.position(info.offset)
                                buffer.limit(info.offset + info.size)
                                val bytes = ByteArray(info.size)
                                buffer.get(bytes)
                                output.write(bytes)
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
                            if (reachedEnd) break@loop
                        }

                        else -> break
                    }
                }
            }

            val raw = output.toByteArray()
            if (raw.size < 2) return@withContext null
            val pcm = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).let { buffer ->
                ShortArray(raw.size / 2) { buffer.short }
            }
            val resampled = PcmResampler.resample(pcm, sourceRate, sampleRateHz)
            val trimmed = if (resampled.size > expectedSamples) resampled.copyOf(expectedSamples) else resampled
            onProgress(1f)
            ByteBuffer.allocate(trimmed.size * 2).order(ByteOrder.LITTLE_ENDIAN).let { buffer ->
                trimmed.forEach { buffer.putShort(it) }
                buffer.array()
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }
}
