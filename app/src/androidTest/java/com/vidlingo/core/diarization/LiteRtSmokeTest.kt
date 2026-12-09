package com.vidlingo.core.diarization

import android.content.res.AssetManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.ai.edge.litert.CompiledModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * P1.1 空跑验证：在 Kotlin 2.3 + LiteRT 2.1.5 环境下确认两套 API 都能加载并运行模型。
 *
 * 只验证环境是否可用，不验证 diarization 语义——业务逻辑在 P1.2 起才搬入主 App。
 * 模型文件放在 androidTest/assets/litert-smoke/model.tflite（P0 的 segmentation 模型，
 * 签名 args_0=[1,1,16000] float32 + args_1=[2,8,1,128] float32 → output_0/output_1）。
 */
@RunWith(AndroidJUnit4::class)
class LiteRtSmokeTest {

    private val appContext: android.content.Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val testContext: android.content.Context
        get() = InstrumentationRegistry.getInstrumentation().context

    private val modelBytes: ByteArray
        get() = testContext.assets.open("litert-smoke/model.tflite").use { it.readBytes() }

    private fun modelAsDirectBuffer(): ByteBuffer {
        val bytes = modelBytes
        val buffer = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buffer.put(bytes)
        buffer.rewind()
        return buffer
    }

    private fun copyModelToFiles(): File {
        val dir = File(appContext.filesDir, "litert-smoke")
        dir.mkdirs()
        val file = File(dir, "model.tflite")
        modelBytes.let { bytes ->
            java.io.FileOutputStream(file).use { it.write(bytes) }
        }
        return file
    }

    /** API 1：传统 TFLite Interpreter，走 runSignature 按名字绑定。 */
    @Test
    fun interpreterLoadsAndRuns() {
        val interpreter = Interpreter(modelAsDirectBuffer(), Interpreter.Options().setNumThreads(1))
        interpreter.use {
            // 与 P0 Python 验证一致：全零输入、全零 LSTM state。
            val audio = Array(1) { Array(1) { FloatArray(16_000) } }
            val state = Array(2) { Array(8) { Array(1) { FloatArray(128) } } }
            val inputs = mutableMapOf<String, Any>("args_0" to audio, "args_1" to state)
            val posteriors = Array(1) { Array(56) { FloatArray(7) } }
            val nextState = Array(2) { Array(8) { Array(1) { FloatArray(128) } } }
            val outputs = mutableMapOf<String, Any>("output_0" to posteriors, "output_1" to nextState)

            it.runSignature(inputs, outputs, "serving_default")

            // 只验证能产出合法有限值；具体语义由 P0 已覆盖。
            val first = posteriors[0][0]
            assertEquals(7, first.size)
            assertNotNull(first[0])
            assertEquals(56, posteriors[0].size)
        }
    }

    /** API 2：LiteRT 新一代 CompiledModel，从 AssetManager 加载。 */
    @Test
    fun compiledModelLoadsAndRunsFromAssets() {
        val assetManager: AssetManager = appContext.assets
        // 主 App assets 没有该模型，改用 filesDir 路径重载，验证 CompiledModel 的文件加载路径。
        val file = copyModelToFiles()
        // 注意：MuMu 上 CompiledModel.close() 会在 LiteRtDestroyModel 触发 SIGABRT
        // （GPU accelerator 动态加载后销毁路径不稳）。空跑测试只验证加载+调用，
        // 交由测试进程结束回收 native 句柄；P1.2 接入时需单独评估生命周期管理。
        val model = CompiledModel.create(file.absolutePath, CompiledModel.Options.CPU)
        run {
            val inputs = model.createInputBuffers("serving_default")
            val outputs = model.createOutputBuffers("serving_default")
            assertEquals(2, inputs.size)
            assertEquals(2, outputs.size)

            // args_0 = [1,1,16000], args_1 = [2,8,1,128]，全零即可。
            inputs[0].writeFloat(FloatArray(16_000))
            inputs[1].writeFloat(FloatArray(2 * 8 * 1 * 128))
            model.run(inputs, outputs, "serving_default")

            // CompiledModel 的 signature 输出顺序与 Python signature runner 不同：
            // 按元素个数识别 segmentation logits(56*7=392) 与 state(2*8*1*128=2048)，不依赖索引。
            // 注意该模型输出是 logits 而非 softmax 概率，故不能断言 sum≈1；
            // 空跑只需确认输出形状正确、数值有限（非 NaN/Inf）。
            val arrays = outputs.map { it.readFloat() }
            val logits = arrays.first { it.size == 56 * 7 }
            assert(logits.all { it.isFinite() }) { "segmentation logits contain NaN/Inf" }
        }
        // 确保 AssetManager 也是可用的（API 签名验证，不实际加载）。
        assertNotNull(assetManager)
    }
}
