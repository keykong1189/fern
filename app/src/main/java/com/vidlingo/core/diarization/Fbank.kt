package com.vidlingo.core.diarization

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

/**
 * Kaldi-style log-mel filterbank matching the defaults used by the WeSpeaker
 * embedding model card (torchaudio.compliance.kaldi.fbank):
 *   waveform in [-1, 1] * 2^15 -> preemphasis 0.97 -> 25ms/10ms hamming frames
 *   -> power spectrum -> 80 mel bins (slaney) -> log.
 *
 * CMN (subtract per-bin mean over all frames) is exposed separately because
 * the model card applies it to the fixed 500-frame window, not to arbitrary input.
 *
 * Pure JVM class: no Android dependencies so it can be unit-tested locally.
 * Migrated verbatim from experimental/diarization-poc (P0 verified).
 */
class Fbank(
    private val numMels: Int = 80,
    private val sampleRate: Int = 16000,
    frameLengthMs: Float = 25f,
    frameShiftMs: Float = 10f,
    private val preemphasis: Float = 0.97f,
    private val lowFreqHz: Double = 20.0,
) {
    private val frameLength: Int = (sampleRate * frameLengthMs / 1000f).toInt()
    private val hop: Int = (sampleRate * frameShiftMs / 1000f).toInt()
    private val fftSize: Int = nextPow2(frameLength)
    private val window: FloatArray = FloatArray(frameLength) { i ->
        (0.54 - 0.46 * cos(2.0 * PI * i / (frameLength - 1))).toFloat()
    }
    private val melBank: Array<FloatArray> = buildMelBank()
    private val fftReal = FloatArray(fftSize)
    private val fftImag = FloatArray(fftSize)

    val frameCountFor80240: Int = (80240 - frameLength) / hop + 1 // 500

    /** Returns [numFrames][numMels], without CMN. */
    fun compute(samples: FloatArray): Array<FloatArray> {
        require(samples.size >= frameLength) { "samples too short: ${samples.size}" }
        val x = FloatArray(samples.size) { samples[it] * 32768f }
        for (i in x.size - 1 downTo 1) {
            x[i] = x[i] - preemphasis * x[i - 1]
        }
        val numFrames = (x.size - frameLength) / hop + 1
        val out = Array(numFrames) { FloatArray(numMels) }
        for (f in 0 until numFrames) {
            val start = f * hop
            var mean = 0f
            for (i in 0 until frameLength) mean += x[start + i]
            mean /= frameLength
            for (i in 0 until frameLength) {
                fftReal[i] = (x[start + i] - mean) * window[i]
            }
            if (frameLength < fftSize) {
                java.util.Arrays.fill(fftReal, frameLength, fftSize, 0f)
            }
            fft(fftReal, fftImag)
            for (m in 0 until numMels) {
                val bank = melBank[m]
                var sum = 0f
                var k = 0
                while (k < bank.size) {
                    val w = bank[k]
                    if (w != 0f) {
                        val re = fftReal[k]
                        val im = fftImag[k]
                        sum += w * (re * re + im * im)
                    }
                    k++
                }
                out[f][m] = ln(sum.coerceAtLeast(1e-10f))
            }
        }
        return out
    }

    /** In-place CMN: subtract the per-bin mean over all frames. */
    fun cmn(features: Array<FloatArray>) {
        if (features.isEmpty()) return
        val means = FloatArray(numMels)
        for (frame in features) {
            for (m in 0 until numMels) means[m] += frame[m]
        }
        val inv = 1f / features.size
        for (m in 0 until numMels) means[m] *= inv
        for (frame in features) {
            for (m in 0 until numMels) frame[m] -= means[m]
        }
    }

    /**
     * np.resize-style tile-pad to exactly 80240 samples (repeat the signal cyclically).
     * Empty input is padded with zeros.
     */
    fun tilePad80240(samples: FloatArray): FloatArray {
        val target = 80240
        val out = FloatArray(target)
        if (samples.isEmpty()) return out
        var i = 0
        while (i < target) {
            out[i] = samples[i % samples.size]
            i++
        }
        return out
    }

    private fun buildMelBank(): Array<FloatArray> {
        val numBins = fftSize / 2 + 1
        val bank = Array(numMels) { FloatArray(numBins) }
        val highFreq = sampleRate / 2.0
        val melLow = hzToMel(lowFreqHz)
        val melHigh = hzToMel(highFreq)
        val melPoints = DoubleArray(numMels + 2) { melLow + (melHigh - melLow) * it / (numMels + 1) }
        val hzPoints = DoubleArray(numMels + 2) { melToHz(melPoints[it]) }
        for (m in 0 until numMels) {
            val left = hzPoints[m]
            val center = hzPoints[m + 1]
            val right = hzPoints[m + 2]
            for (k in 0 until numBins) {
                val hz = k.toDouble() * sampleRate / fftSize
                var w = when {
                    hz >= left && hz <= center && center > left -> (hz - left) / (center - left)
                    hz > center && hz <= right && right > center -> (right - hz) / (right - center)
                    else -> 0.0
                }
                if (w > 0.0) w /= (right - left)
                bank[m][k] = w.toFloat()
            }
        }
        return bank
    }

    private fun hzToMel(hz: Double): Double {
        val fSp = 200.0 / 3.0
        val logStep = ln(6.4) / 27.0
        return if (hz < 1000.0) hz / fSp else 15.0 + ln(hz / 1000.0) / logStep
    }

    private fun melToHz(mel: Double): Double {
        val fSp = 200.0 / 3.0
        val logStep = ln(6.4) / 27.0
        return if (mel < 15.0) mel * fSp else 1000.0 * exp((mel - 15.0) * logStep)
    }

    /** Iterative radix-2 Cooley-Tukey FFT, in-place. */
    private fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        im.fill(0f)
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                val half = len / 2
                for (k in 0 until half) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + half] * wRe - im[i + k + half] * wIm
                    val vIm = re[i + k + half] * wIm + im[i + k + half] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + half] = uRe - vRe
                    im[i + k + half] = uIm - vIm
                    val nextRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    private fun nextPow2(v: Int): Int {
        var p = 1
        while (p < v) p = p shl 1
        return p
    }

    companion object {
        const val EMB_SAMPLES = 80240
        const val EMB_FRAMES = 500
    }
}
