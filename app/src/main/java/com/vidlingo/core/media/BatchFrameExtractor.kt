package com.vidlingo.core.media

import android.graphics.Bitmap

/**
 * 顺序解码批量抽帧：一次 MediaCodec 解码覆盖整段，按目标时刻交付帧。
 * 与 [FrameExtractor] 的单帧 MMR 路径并存；失败时调用方回退到单帧路径。
 */
interface BatchFrameExtractor {
    /** @return 成功匹配的目标点数；任一目标点缺帧或解码异常返回 -1（调用方回退）。 */
    suspend fun extractFrames(
        videoUri: String,
        timesMs: List<Long>,
        onFrame: suspend (timeMs: Long, bitmap: Bitmap) -> Unit,
    ): Int
}
