package com.vidlingo.feature.hardsubtitle

import com.vidlingo.core.model.NormalizedBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoBboxPolicyTest {
    @Test
    fun `bottom text lines produce a full width box covering both lines`() {
        val lines = listOf(
            OcrLine("english", 0.20f, 0.62f, 0.80f, 0.70f),
            OcrLine("中文", 0.30f, 0.72f, 0.70f, 0.78f),
            OcrLine("top noise", 0.10f, 0.10f, 0.50f, 0.14f),
        )

        val box = AutoBboxPolicy.fromLines(lines)!!

        assertEquals(0.02f, box.x, 0.0001f)
        assertEquals(0.96f, box.w, 0.0001f)
        assertEquals(true, box.y < 0.62f)
        assertEquals(true, box.y + box.h > 0.78f)
    }

    @Test
    fun `no subtitle-like lines returns null`() {
        assertNull(
            AutoBboxPolicy.fromLines(
                listOf(OcrLine("tiny", 0.10f, 0.10f, 0.14f, 0.12f)),
            ),
        )
    }

    @Test
    fun `combine covers the widest vertical span`() {
        val box = AutoBboxPolicy.combine(
            listOf(
                NormalizedBox(0.02f, 0.60f, 0.96f, 0.10f),
                NormalizedBox(0.02f, 0.68f, 0.96f, 0.14f),
            ),
            NormalizedBox(0.02f, 0.62f, 0.96f, 0.28f),
        )
        assertEquals(true, box.y <= 0.60f)
        assertEquals(true, box.y + box.h >= 0.82f)
    }
}
