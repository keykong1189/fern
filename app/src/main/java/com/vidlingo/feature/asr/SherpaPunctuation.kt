package com.vidlingo.feature.asr

import android.content.Context
import com.k2fsa.sherpa.onnx.OnlinePunctuation
import com.k2fsa.sherpa.onnx.OnlinePunctuationConfig
import com.k2fsa.sherpa.onnx.OnlinePunctuationModelConfig
import java.io.Closeable

/**
 * 轻量级标点恢复：sherpa-onnx online-punct-en（int8，7.2MB）。
 *
 * Moonshine 不输出标点，导致 FA 词流没有句子概念。这里在端侧把无标点词流
 * 恢复成带大小写/逗句号的自然文本，再把句末标点作为最高优先级断句点。
 */
class SherpaPunctuation(context: Context) : Closeable {
    private val engine = OnlinePunctuation(
        context.assets,
        OnlinePunctuationConfig(
            OnlinePunctuationModelConfig(
                cnnBilstm = "punct-en/model.int8.onnx",
                bpeVocab = "punct-en/bpe.vocab",
                numThreads = 2,
                debug = false,
                provider = "cpu",
            ),
        ),
    )

    fun addPunctuation(plainText: String): String = engine.addPunctuation(plainText)

    override fun close() = engine.release()
}
