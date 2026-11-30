package com.vidlingo.core.ui

import com.vidlingo.core.model.NormalizedBox
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoBoxProjectorTest {
    @Test
    fun `landscape video with top and bottom letterbox maps correctly`() {
        val projected = VideoBoxProjector.projectBox(
            box = NormalizedBox(0.25f, 0.5f, 0.5f, 0.2f),
            videoWidth = 1600,
            videoHeight = 900,
            containerWidth = 1600,
            containerHeight = 1200,
        )!!
        assertEquals(400f, projected.left, 0.01f)
        assertEquals(600f, projected.top, 0.01f)
        assertEquals(1_200f, projected.right, 0.01f)
        assertEquals(780f, projected.bottom, 0.01f)
    }

    @Test
    fun `portrait video with side letterbox maps correctly`() {
        val projected = VideoBoxProjector.projectBox(
            box = NormalizedBox(0f, 0f, 1f, 1f),
            videoWidth = 900,
            videoHeight = 1600,
            containerWidth = 1600,
            containerHeight = 900,
        )!!
        assertEquals(546.875f, projected.left, 0.01f)
        assertEquals(0f, projected.top, 0.01f)
        assertEquals(1_053.125f, projected.right, 0.01f)
        assertEquals(900f, projected.bottom, 0.01f)
    }

    @Test
    fun `invalid dimensions return null`() {
        assertEquals(null, VideoBoxProjector.projectBox(NormalizedBox(0f, 0f, 1f, 1f), 0, 0, 100, 100))
    }

    @Test
    fun `crop scale fills container and clips overflow`() {
        // 16:9 视频铺进 1:1 容器：Crop 用 max scale（按高度 900），宽度溢出到 1600，左右被裁。
        val full = VideoBoxProjector.projectBox(
            box = NormalizedBox(0f, 0f, 1f, 1f),
            videoWidth = 1600, videoHeight = 900,
            containerWidth = 900, containerHeight = 900,
            fill = VideoFill.Crop,
        )!!
        assertEquals(-350f, full.left, 0.01f)  // (900-1600)/2
        assertEquals(1250f, full.right, 0.01f)
        assertEquals(0f, full.top, 0.01f)
        assertEquals(900f, full.bottom, 0.01f)
    }

    @Test
    fun `crop unproject round trips to full frame`() {
        // 框选容器中央一小块，反投影回整帧归一化坐标后再正投影，应回到原容器坐标。
        val videoW = 1600; val videoH = 900; val cw = 900; val ch = 900
        val box = VideoBoxProjector.unprojectBoxForCrop(
            x1 = 400f, y1 = 300f, x2 = 500f, y2 = 600f,
            videoWidth = videoW, videoHeight = videoH,
            containerWidth = cw, containerHeight = ch,
        )!!
        val back = VideoBoxProjector.projectBox(
            box = box, videoWidth = videoW, videoHeight = videoH,
            containerWidth = cw, containerHeight = ch, fill = VideoFill.Crop,
        )!!
        assertEquals(400f, back.left, 0.01f)
        assertEquals(300f, back.top, 0.01f)
        assertEquals(500f, back.right, 0.01f)
        assertEquals(600f, back.bottom, 0.01f)
    }

    @Test
    fun `crop unproject ignores drag direction`() {
        val args = arrayOf(500f, 600f, 400f, 300f)
        val box = VideoBoxProjector.unprojectBoxForCrop(
            x1 = args[0], y1 = args[1], x2 = args[2], y2 = args[3],
            videoWidth = 1600, videoHeight = 900,
            containerWidth = 900, containerHeight = 900,
        )!!
        val forward = VideoBoxProjector.unprojectBoxForCrop(
            x1 = args[2], y1 = args[3], x2 = args[0], y2 = args[1],
            videoWidth = 1600, videoHeight = 900,
            containerWidth = 900, containerHeight = 900,
        )!!
        assertEquals(forward, box)
        val back = VideoBoxProjector.projectBox(
            box = box, videoWidth = 1600, videoHeight = 900,
            containerWidth = 900, containerHeight = 900, fill = VideoFill.Crop,
        )!!
        assertEquals(400f, back.left, 0.01f)
        assertEquals(300f, back.top, 0.01f)
        assertEquals(500f, back.right, 0.01f)
        assertEquals(600f, back.bottom, 0.01f)
    }

    @Test
    fun `crop unproject handles portrait video cropped vertically`() {
        // 9:16 视频放进 16:9 容器：上下被裁，容器 y=100 对应整帧更靠下的位置。
        val box = VideoBoxProjector.unprojectBoxForCrop(
            x1 = 100f, y1 = 100f, x2 = 300f, y2 = 300f,
            videoWidth = 900, videoHeight = 1600,
            containerWidth = 1600, containerHeight = 900,
        )!!
        val back = VideoBoxProjector.projectBox(
            box = box, videoWidth = 900, videoHeight = 1600,
            containerWidth = 1600, containerHeight = 900, fill = VideoFill.Crop,
        )!!
        assertEquals(100f, back.left, 0.01f)
        assertEquals(100f, back.top, 0.01f)
        assertEquals(300f, back.right, 0.01f)
        assertEquals(300f, back.bottom, 0.01f)
    }

    @Test
    fun `fit unproject round trips within letterboxed full frame`() {
        val box = VideoBoxProjector.unprojectBox(
            x1 = 0f, y1 = 250f, x2 = 900f, y2 = 650f,
            videoWidth = 1600, videoHeight = 900,
            containerWidth = 900, containerHeight = 900,
            fill = VideoFill.Fit,
        )!!
        val back = VideoBoxProjector.projectBox(
            box = box, videoWidth = 1600, videoHeight = 900,
            containerWidth = 900, containerHeight = 900, fill = VideoFill.Fit,
        )!!
        assertEquals(0f, back.left, 0.01f)
        assertEquals(250f, back.top, 0.01f)
        assertEquals(900f, back.right, 0.01f)
        assertEquals(650f, back.bottom, 0.01f)
    }
}
