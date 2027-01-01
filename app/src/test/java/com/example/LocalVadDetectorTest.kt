package com.example

import com.example.asr.LocalVadDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalVadDetectorTest {

    @Test
    fun silenceDoesNotTriggerSpeechDetection() {
        val vad = LocalVadDetector(speechRmsThreshold = 0.02f, minSpeechFrames = 3)
        val silence = FloatArray(1600) { 0.001f }
        repeat(5) {
            vad.processFrame(silence)
        }
        assertFalse(vad.hasDetectedSpeech())
        assertEquals(0, vad.getSpeechFrameCount())
    }

    @Test
    fun sustainedVoiceEnergyTriggersSpeechDetection() {
        val vad = LocalVadDetector(speechRmsThreshold = 0.02f, minSpeechFrames = 3)
        val speech = FloatArray(1600) { if (it % 2 == 0) 0.15f else -0.15f }
        repeat(4) {
            val level = vad.processFrame(speech)
            assertTrue(level > 0.5f)
        }
        assertTrue(vad.hasDetectedSpeech())
        assertEquals(4, vad.getSpeechFrameCount())
    }
}
