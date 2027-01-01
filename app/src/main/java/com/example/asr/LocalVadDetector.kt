package com.example.asr

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class VadFrameStats(
    val level: Float,
    val rms: Float,
    val peak: Float,
    val dbfs: Float,
    val vadScore: Float,
    val isSpeech: Boolean,
    val nonZeroSamples: Int
)

/**
 * Lightweight local energy-based Voice Activity Detector & audio meter.
 * Pure Kotlin so it is fully testable on the JVM.
 *
 * IMPORTANT: VAD metrics are advisory and visual only. AudioCaptureController
 * never hard-discards an entire recording when VAD misses speech.
 */
class LocalVadDetector(
    private val speechRmsThreshold: Float = 0.008f,
    private val minSpeechFrames: Int = 2
) {
    private var speechFrameCount = 0
    private var totalFrameCount = 0
    private var overallPeak = 0f
    private var overallMaxRms = 0f
    private var lastRms = 0f
    private var lastDbfs = -96f
    private var lastVadScore = 0f
    private var totalNonZeroSamples = 0L

    fun reset() {
        speechFrameCount = 0
        totalFrameCount = 0
        overallPeak = 0f
        overallMaxRms = 0f
        lastRms = 0f
        lastDbfs = -96f
        lastVadScore = 0f
        totalNonZeroSamples = 0L
    }

    /**
     * Converts little-endian signed 16-bit PCM samples to normalized float [-1f, 1f].
     */
    fun pcm16ToFloat(src: ShortArray, dst: FloatArray, count: Int): Int {
        val safeCount = count.coerceIn(0, minOf(src.size, dst.size))
        var nonZero = 0
        for (i in 0 until safeCount) {
            val s = src[i]
            if (s.toInt() != 0) nonZero++
            dst[i] = (s / 32768.0f).coerceIn(-1.0f, 1.0f)
        }
        return nonZero
    }

    fun analyzeFrame(pcmFloat: FloatArray, length: Int = pcmFloat.size): VadFrameStats {
        if (length <= 0) {
            return VadFrameStats(0f, 0f, 0f, -96f, 0f, false, 0)
        }
        var sumSquares = 0.0
        var framePeak = 0f
        var nonZero = 0
        for (i in 0 until length) {
            val s = pcmFloat[i].coerceIn(-1f, 1f)
            val a = abs(s)
            if (a > 0f) nonZero++
            if (a > framePeak) framePeak = a
            sumSquares += s * s
        }
        val rms = sqrt(sumSquares / length).toFloat()
        val dbfs = if (rms > 1e-6f) (20.0 * log10(rms.toDouble())).toFloat().coerceIn(-96f, 0f) else -96f
        // Smooth score mapping from [-60 dBFS .. -18 dBFS] -> [0 .. 1]
        val vadScore = ((dbfs + 55f) / 37f).coerceIn(0f, 1f)
        val isSpeech = rms >= speechRmsThreshold || framePeak >= speechRmsThreshold * 4f

        totalFrameCount++
        totalNonZeroSamples += nonZero
        if (framePeak > overallPeak) overallPeak = framePeak
        if (rms > overallMaxRms) overallMaxRms = rms
        if (isSpeech) speechFrameCount++
        lastRms = rms
        lastDbfs = dbfs
        lastVadScore = vadScore

        // Responsive visual meter scaling so normal voice fills 25%-95% of waveform bar
        val visualLevel = ((dbfs + 58f) / 46f).coerceIn(0f, 1f)
        return VadFrameStats(
            level = visualLevel,
            rms = rms,
            peak = framePeak,
            dbfs = dbfs,
            vadScore = vadScore,
            isSpeech = isSpeech,
            nonZeroSamples = nonZero
        )
    }

    /** Backwards-compatible convenience returning visual level [0f, 1f]. */
    fun processFrame(pcmFloat: FloatArray, length: Int = pcmFloat.size): Float =
        analyzeFrame(pcmFloat, length).level

    fun hasDetectedSpeech(): Boolean = speechFrameCount >= minSpeechFrames

    fun hasMeaningfulSignal(): Boolean = overallPeak >= 0.002f || overallMaxRms >= 0.001f

    fun getSpeechFrameCount(): Int = speechFrameCount
    fun getTotalFrameCount(): Int = totalFrameCount
    fun getPeak(): Float = overallPeak
    fun getPeakRms(): Float = overallMaxRms
    fun getLastRms(): Float = lastRms
    fun getLastDbfs(): Float = lastDbfs
    fun getLastVadScore(): Float = lastVadScore
    fun getTotalNonZeroSamples(): Long = totalNonZeroSamples

    companion object {
        /** Converts raw little-endian PCM16 byte pair to normalized float [-1, 1]. */
        fun leBytesToFloat(lo: Byte, hi: Byte): Float {
            val sample = ((hi.toInt() shl 8) or (lo.toInt() and 0xFF)).toShort()
            return (sample / 32768.0f).coerceIn(-1.0f, 1.0f)
        }
    }
}
