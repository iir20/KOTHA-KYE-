package com.example

import com.example.asr.DictationError
import com.example.asr.DictationMetrics
import com.example.asr.LocalVadDetector
import com.example.asr.TinyAsrModelInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPipelineMathTest {

    @Test
    fun pcm16ToFloatClampsAndCountsNonZero() {
        val vad = LocalVadDetector()
        val src = shortArrayOf(0, Short.MAX_VALUE, Short.MIN_VALUE, 16384, -16384)
        val dst = FloatArray(src.size)
        val nonZero = vad.pcm16ToFloat(src, dst, src.size)

        assertEquals(4, nonZero)
        assertEquals(0f, dst[0], 0.0001f)
        assertTrue(dst[1] > 0.99f && dst[1] <= 1f)
        assertEquals(-1f, dst[2], 0.0001f)
        assertEquals(0.5f, dst[3], 0.001f)
        assertEquals(-0.5f, dst[4], 0.001f)
    }

    @Test
    fun leBytesToFloatMatchesLittleEndianPcm16() {
        // 0x0040 in LE = 16384 -> +0.5f
        val samplePos = LocalVadDetector.leBytesToFloat(0x00.toByte(), 0x40.toByte())
        assertEquals(0.5f, samplePos, 0.001f)
        // 0x0080 in LE = -32768 -> -1.0f
        val sampleMin = LocalVadDetector.leBytesToFloat(0x00.toByte(), 0x80.toByte())
        assertEquals(-1.0f, sampleMin, 0.0001f)
    }

    @Test
    fun quietAudioStillMarksMeaningfulSignalEvenIfBelowVadThreshold() {
        val vad = LocalVadDetector(speechRmsThreshold = 0.05f, minSpeechFrames = 3)
        val quiet = FloatArray(1600) { if (it % 2 == 0) 0.01f else -0.01f }
        val stats = vad.analyzeFrame(quiet)
        assertFalse(vad.hasDetectedSpeech())
        assertTrue(vad.hasMeaningfulSignal())
        assertEquals(0.01f, stats.peak, 0.0005f)
        assertTrue(stats.dbfs in -45f..-35f)
    }

    @Test
    fun diagnosticReportIncludesTelemetryWithoutRawAudio() {
        val metrics = DictationMetrics(
            recordingDurationMs = 8400L,
            recognitionTimeMs = 420L,
            modelLoadTimeMs = 1100L,
            audioSourceUsed = "MIC",
            fellBackToMicSource = true,
            totalSamplesRead = 134400L,
            nonZeroSamples = 128000L,
            maxRms = 0.082f,
            peakAmplitude = 0.451f,
            lastDbfs = -21.7f,
            vadScore = 0.90f,
            speechFrames = 42,
            totalFrames = 84,
            partialEventCount = 12,
            commitEventCount = 2
        )
        val report = metrics.toDiagnosticReport(
            TinyAsrModelInfo(nativeLibraryLoaded = true, isModelLoadedInMemory = true),
            DictationError.NoTranscriptWithAudio(0.451f, -21.7f)
        )
        assertTrue(report.contains("NO raw audio"))
        assertTrue(report.contains("fallbackToMic=true"))
        assertTrue(report.contains("134400"))
        assertTrue(report.contains("duration=8400ms"))
        assertFalse(report.contains("pcmBytes"))
    }
}
