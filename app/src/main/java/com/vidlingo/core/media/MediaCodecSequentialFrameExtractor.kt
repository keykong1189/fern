package com.vidlingo.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import androidx.core.net.toUri
import com.vidlingo.core.dispatchers.DispatcherProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import javax.inject.Inject

/**
 * 顺序解码抽帧：从一个同步点开始只解一遍，按 PTS 取出目标时刻的帧。
 *
 * 旧路径用 MediaMetadataRetriever.OPTION_CLOSEST 每个目标 seek 一次；
 * 长 GOP（10.67s）时每帧要重解上百帧，400 帧/块放大成上万帧解码。
 * 这里 seek 一次 + 顺序喂入/取出，输出帧按 PTS 匹配采样点。
 *
 * 用 YUV420Flexible 的 ByteBuffer/Image 输出，避免 MuMu 等解码器
 * Surface 输出格式与 ImageReader 不一致（RGB_565 vs RGBA_8888）的崩溃。
 * MMR 单帧路径不动；异常时调用方回退。
 */
class MediaCodecSequentialFrameExtractor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider,
) : BatchFrameExtractor {

    override suspend fun extractFrames(
        videoUri: String,
        timesMs: List<Long>,
        onFrame: suspend (timeMs: Long, bitmap: Bitmap) -> Unit,
    ): Int = withContext(dispatchers.io) {
        if (!FramePolicy.uriLooksUsable(videoUri) || timesMs.isEmpty()) return@withContext -1

        val afd = try {
            context.contentResolver.openAssetFileDescriptor(videoUri.toUri(), "r")
        } catch (t: Throwable) {
            Log.w(TAG, "open failed: ${t.javaClass.simpleName}")
            null
        } ?: return@withContext -1

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            afd.fileDescriptor.let { extractor.setDataSource(it, afd.startOffset, afd.length) }
            val track = (0 until extractor.trackCount).firstOrNull { i ->
                extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: return@withContext -1
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext -1
            format.setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible,
            )
            val rotation = if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                format.getInteger(MediaFormat.KEY_ROTATION)
            } else {
                0
            }

            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            val matcher = FrameTimeMatcher(timesMs, FrameTimeMatcher.DEFAULT_TOLERANCE_MS)
            // 从第一个目标点前 PREROLL_MS 的关键帧开始；避免为后段采样从头解码整片。
            val firstUs = timesMs.minOrNull()!! * 1_000L
            val lastUs = timesMs.maxOrNull()!! * 1_000L
            extractor.seekTo(
                (firstUs - PREROLL_MS * 1_000L).coerceAtLeast(0L),
                MediaExtractor.SEEK_TO_PREVIOUS_SYNC,
            )

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var matched = 0
            val endUs = lastUs + FrameTimeMatcher.DEFAULT_TOLERANCE_MS * 1_000L

            while (!outputDone && isActive) {
                if (!inputDone) {
                    val inputIndex = decoder.dequeueInputBuffer(DEQUEUE_TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val input = decoder.getInputBuffer(inputIndex) ?: break
                        val size = extractor.readSampleData(input, 0)
                        val pts = extractor.sampleTime
                        if (size < 0 || pts > endUs) {
                            decoder.queueInputBuffer(
                                inputIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inputIndex, 0, size, pts, 0)
                            extractor.advance()
                        }
                    }
                }

                when (val outputIndex = decoder.dequeueOutputBuffer(info, DEQUEUE_TIMEOUT_US)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    else -> if (outputIndex >= 0) {
                        val target = matcher.offer(info.presentationTimeUs)
                        if (target != null) {
                            val image = try {
                                decoder.getOutputImage(outputIndex)
                            } catch (t: Throwable) {
                                Log.w(TAG, "getOutputImage failed: ${t.javaClass.simpleName}")
                                null
                            }
                            if (image != null) {
                                val bitmap = try {
                                    yuvToBitmap(image, rotation)
                                } finally {
                                    image.close()
                                }
                                // 必须先释放输出 buffer 再跑 OCR：否则回调期间解码器
                                // 无可用输出槽，顺序解码被 OCR 阻塞（MuMu 实测放大 9×）。
                                decoder.releaseOutputBuffer(outputIndex, false)
                                try {
                                    onFrame(target, bitmap)
                                    matched++
                                } finally {
                                    bitmap.recycle()
                                }
                            } else {
                                decoder.releaseOutputBuffer(outputIndex, false)
                                Log.w(TAG, "no image for target=$target")
                            }
                        } else {
                            decoder.releaseOutputBuffer(outputIndex, false)
                        }
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
                if (matcher.unmatched().isEmpty() && inputDone) break
            }

            // 允许少量目标缺帧：Worker 会按缺失时刻回退 MMR 单帧，保证采样点不丢。
            // 仅当一帧都没匹配到时返回 -1，让调用方整批回退。
            if (matched > 0) matched else -1
        } catch (t: Throwable) {
            Log.w(TAG, "sequential decode failed: ${t.javaClass.simpleName}: ${t.message}")
            -1
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
            runCatching { afd.close() }
        }
    }

    /** YUV420_888 → ARGB_8888，兼容 planar/semi-planar 的 stride/pixelStride。 */
    private fun yuvToBitmap(image: Image, rotation: Int): Bitmap {
        val width = image.width
        val height = image.height
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer
        val yRow = yPlane.rowStride
        val yPixel = yPlane.pixelStride
        val uRow = uPlane.rowStride
        val uPixel = uPlane.pixelStride
        val vRow = vPlane.rowStride
        val vPixel = vPlane.pixelStride
        val pixels = IntArray(width * height)
        for (row in 0 until height) {
            val chromaRow = row / 2
            for (col in 0 until width) {
                val y = (yBuffer.get(row * yRow + col * yPixel).toInt() and 0xFF) - 16
                val chromaCol = col / 2
                val u = (uBuffer.get(chromaRow * uRow + chromaCol * uPixel).toInt() and 0xFF) - 128
                val v = (vBuffer.get(chromaRow * vRow + chromaCol * vPixel).toInt() and 0xFF) - 128
                val r = clamp((298 * y + 409 * v + 128) shr 8)
                val g = clamp((298 * y - 100 * u - 208 * v + 128) shr 8)
                val b = clamp((298 * y + 516 * u + 128) shr 8)
                pixels[row * width + col] =
                    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val raw = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        raw.setPixels(pixels, 0, width, 0, 0, width, height)
        if (rotation == 90 || rotation == 270) {
            val rotated = Bitmap.createBitmap(
                raw, 0, 0, width, height,
                Matrix().apply { postRotate(rotation.toFloat()) },
                true,
            )
            raw.recycle()
            return rotated
        }
        return raw
    }

    private fun clamp(value: Int): Int = if (value < 0) 0 else if (value > 255) 255 else value

    companion object {
        private const val TAG = "VidLingoSeqFrame"
        private const val DEQUEUE_TIMEOUT_US = 10_000L
        private const val PREROLL_MS = 12_000L
    }
}
