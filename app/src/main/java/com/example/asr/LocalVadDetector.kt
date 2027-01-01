package com.example.asr

import kotlin.math.sqrt

/**
 * Lightweight local energy-based Voice Activity Detector (VAD).
 * Used strictly on-device for live audio level metering and empty-speech guarding.
 * When native TinyASR is compiled with Silero VAD, TinyASR performs neural VAD internally.
 */
class LocalVadDetector(
    private val speechRmsThreshold: Float = 0.018f,
    private val minSpeechFrames: Int = 3
) {
    private var speechFrameCount = 0
    private var totalFrameCount = 0
    private var peakRms = 0f

    fun reset() {
        speechFrameCount = 0
        totalFrameCount = 0
        peakRms = 0f
    }

    /**
     * Analyzes normalized float PCM samples in [-1f, 1f] and returns a normalized
     * visual amplitude in [0f, 1f].
     */
    fun processFrame(pcmFloat: FloatArray, length: Int = pcmFloat.size): Float {
        if (length <= 0) return 0f
        var sumSquares = 0.0
        for (i in 0 until length) {
            val s = pcmFloat[i]
            sumSquares += s * s
        }
        val rms = sqrt(sumSquares / length).toFloat()
        totalFrameCount++
        if (rms > peakRms) peakRms = rms
        if (rms >= speechRmsThreshold) {
            speechFrameCount++
        }
        return (rms * 5.2f).coerceIn(0f, 1f)
    }

    fun hasDetectedSpeech(): Boolean = speechFrameCount >= minSpeechFrames

    fun getSpeechFrameCount(): Int = speechFrameCount

    fun getTotalFrameCount(): Int = totalFrameCount

    fun getPeakRms(): Float = peakRms
}
