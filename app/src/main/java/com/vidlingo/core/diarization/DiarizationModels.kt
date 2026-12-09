package com.vidlingo.core.diarization

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Process-scoped owner of the two LiteRT interpreters.
 *
 * P1.1 discovered that on MuMu `CompiledModel.close()` reliably SIGABRTs in
 * LiteRtDestroyModel. The硬约束 from the user is therefore: NEVER create-and-close
 * per inference. This singleton loads each model exactly once and keeps the
 * native handles for the whole process lifetime (reclaimed by the OS on exit).
 * No public close() is exposed on purpose.
 */
object DiarizationModels {

    const val SEGMENTATION_ASSET = "models/pyannote-segmentation.tflite"
    const val EMBEDDING_ASSET = "models/wespeaker_emb_fp16.tflite"

    class Models internal constructor(
        val segmentation: Interpreter,
        val embedding: Interpreter,
    )

    @Volatile
    private var instance: Models? = null
    private val lock = Any()

    /** Idempotent: repeated calls (even concurrently) return the same interpreters. */
    fun get(context: Context): Models {
        instance?.let { return it }
        return synchronized(lock) {
            instance?.let { return@synchronized it }
            val app = context.applicationContext
            val seg = Interpreter(directBuffer(app, SEGMENTATION_ASSET), options(4))
            val emb = Interpreter(directBuffer(app, EMBEDDING_ASSET), options(4))
            Models(seg, emb).also { instance = it }
        }
    }

    /** For tests / diagnostics only: whether the singleton has been initialized. */
    fun isInitialized(): Boolean = instance != null

    private fun options(threads: Int): Interpreter.Options =
        Interpreter.Options().setNumThreads(threads).setUseXNNPACK(true)

    private fun directBuffer(context: Context, asset: String): ByteBuffer {
        val bytes = context.assets.open(asset).use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buffer.put(bytes)
        buffer.rewind()
        return buffer
    }
}
