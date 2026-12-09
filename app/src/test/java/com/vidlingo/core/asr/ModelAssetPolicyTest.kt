package com.vidlingo.core.asr

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ModelAssetPolicyTest {
    private val names = listOf("encoder_model.ort", "decoder_model_merged.ort", "tokenizer.bin")

    @Test
    fun `copy needed when any model file is missing or empty`() {
        val dir = Files.createTempDirectory("model-assets").toFile()
        assertTrue(ModelAssetPolicy.needsCopy(dir, names))

        names.forEach { File(dir, it).writeBytes(byteArrayOf(1, 2, 3)) }
        assertFalse(ModelAssetPolicy.needsCopy(dir, names))

        File(dir, names[1]).writeBytes(ByteArray(0))
        assertTrue(ModelAssetPolicy.needsCopy(dir, names))
    }

    @Test
    fun `empty model list never needs copy`() {
        assertFalse(ModelAssetPolicy.needsCopy(Files.createTempDirectory("model-assets-empty").toFile(), emptyList()))
    }
}
