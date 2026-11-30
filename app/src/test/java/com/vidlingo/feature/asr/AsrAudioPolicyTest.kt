package com.vidlingo.feature.asr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AsrAudioPolicyTest {
    @Test
    fun `silence is skipped`() {
        assertTrue(AsrAudioPolicy.shouldSkip(ByteArray(3_200)))
    }

    @Test
    fun `quiet speech is not skipped`() {
        val pcm = ByteArray(3_200)
        for (i in pcm.indices step 2) {
            val value = (sin(i * 0.05) * 4_000).toInt().toShort()
            pcm[i] = value.toByte()
            pcm[i + 1] = (value.toInt() shr 8).toByte()
        }
        assertFalse(AsrAudioPolicy.shouldSkip(pcm))
    }
}
