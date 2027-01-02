package com.example

import com.example.asr.AsrWordTiming
import com.example.asr.CommitDecision
import com.example.asr.SpeechGate
import com.example.asr.SpeechGateConfig
import com.example.asr.SpeechGateState
import com.example.asr.SpeechRejectReason
import com.example.asr.VadFrameStats
import com.example.asr.VadStrictness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechGateTest {

    private fun frame(
        rms: Float,
        peak: Float = rms * 1.5f,
        vadScore: Float,
        isSpeech: Boolean = vadScore >= 0.30f
    ): VadFrameStats {
        return VadFrameStats(
            level = (rms * 10f).coerceIn(0f, 1f),
            rms = rms,
            peak = peak,
            dbfs = SpeechGate.rmsToDbfs(rms),
            vadScore = vadScore,
            isSpeech = isSpeech,
            nonZeroSamples = 720
        )
    }

    @Test
    fun nothingA059_realSilenceNoiseProfile_staysClosedAndRejectsTai() {
        val gate = SpeechGate(SpeechGateConfig(strictness = VadStrictness.BALANCED))
        var gateEverOpened = false

        // Replicate exact real-device diagnostics:
        // maxRMS=0.0171, peak=0.0246, lastDb=-43.7 dBFS, vadScore=0.30, 3/12 frames, ~1359ms
        repeat(27) { idx ->
            val rms = if (idx in 12..14) 0.0171f else 0.0085f
            val peak = if (idx in 12..14) 0.0246f else 0.014f
            val vad = if (idx in 12..14) 0.30f else 0.08f
            val decision = gate.processFrame(frame(rms = rms, peak = peak, vadScore = vad), 50L)
            if (decision.isGateOpen) gateEverOpened = true
        }

        assertFalse("Gate must NEVER open on Nothing A059 silence profile", gateEverOpened)
        assertEquals(SpeechRejectReason.NO_SPEECH, gate.evaluatePreCommit())

        val post = gate.evaluatePostAsr(
            transcript = "তাই।",
            partialEventCount = 1,
            wordTimings = listOf(AsrWordTiming("তাই।", 0.2f, 0.35f))
        )
        assertTrue("Silence hallucination 'তাই।' must be rejected", post is CommitDecision.Reject)
    }

    @Test
    fun constantFanNoise_withSmallBump_rejectedForLowSnr() {
        val gate = SpeechGate(SpeechGateConfig(strictness = VadStrictness.BALANCED))
        // Calibrate high steady fan noise floor around 0.018 RMS
        repeat(12) {
            gate.processFrame(frame(rms = 0.018f, peak = 0.032f, vadScore = 0.15f, isSpeech = false), 50L)
        }
        // Small bump barely above fan noise (SNR ~3.6 dB)
        repeat(10) {
            gate.processFrame(frame(rms = 0.028f, peak = 0.045f, vadScore = 0.50f, isSpeech = true), 50L)
        }

        assertFalse("Low-SNR bump over steady fan noise must not open gate", gate.isOpen())
        assertTrue(gate.evaluatePreCommit() != SpeechRejectReason.NONE)
    }

    @Test
    fun tapTransientInFirst160ms_followedBySilence_rejectedAsTapTransient() {
        val gate = SpeechGate(SpeechGateConfig(strictness = VadStrictness.BALANCED, noSpeechTimeoutMs = 1500L))
        // Loud tap click inside tap blanking window (first 160ms)
        repeat(3) {
            val d = gate.processFrame(frame(rms = 0.12f, peak = 0.45f, vadScore = 0.85f), 50L)
            assertFalse("Gate must ignore tap transient during blanking window", d.isGateOpen)
        }
        var stoppedWithTap = false
        repeat(30) {
            val d = gate.processFrame(frame(rms = 0.005f, peak = 0.009f, vadScore = 0.05f, isSpeech = false), 50L)
            if (d.shouldEndpointStop && d.stopReason == SpeechRejectReason.TAP_TRANSIENT) {
                stoppedWithTap = true
            }
        }
        assertTrue("Expected TAP_TRANSIENT stop reason after blanked click + silence", stoppedWithTap)
        assertEquals(SpeechRejectReason.TAP_TRANSIENT, gate.evaluatePreCommit())
    }

    @Test
    fun clearSpokenSentence_opensGate_drainsPreRoll_andEndpointsAfter850ms() {
        val gate = SpeechGate(SpeechGateConfig(strictness = VadStrictness.BALANCED, endpointSilenceMs = 850L))
        var gateOpenedCount = 0
        var endpointTriggered = false

        // Quiet ambient floor
        repeat(10) {
            val samples = FloatArray(800) { 0.003f }
            gate.pushPreRoll(samples, samples.size)
            gate.processFrame(frame(rms = 0.005f, peak = 0.010f, vadScore = 0.06f, isSpeech = false), 50L)
        }

        // Strong spoken speech for 1200ms (24 * 50ms)
        repeat(24) {
            val samples = FloatArray(800) { 0.06f }
            if (!gate.isOpen()) gate.pushPreRoll(samples, samples.size)
            val d = gate.processFrame(frame(rms = 0.065f, peak = 0.16f, vadScore = 0.82f), 50L)
            if (d.gateOpenedNow) {
                gateOpenedCount++
                assertTrue("Pre-roll must contain audio buffered before gate opened", gate.drainPreRoll().isNotEmpty())
            }
        }
        assertEquals(1, gateOpenedCount)
        assertEquals(SpeechGateState.SPEAKING, gate.state)

        // Trailing silence: 850ms (17 * 50ms) should trigger endpointing
        repeat(17) {
            val d = gate.processFrame(frame(rms = 0.005f, peak = 0.010f, vadScore = 0.05f, isSpeech = false), 50L)
            if (d.shouldEndpointStop) endpointTriggered = true
        }
        assertTrue("Endpointing must trigger after 850ms trailing silence", endpointTriggered)

        val decision = gate.evaluatePostAsr(
            transcript = "তুমি কেমন আছো",
            partialEventCount = 3,
            wordTimings = listOf(
                AsrWordTiming("তুমি", 0.1f, 0.35f),
                AsrWordTiming("কেমন", 0.4f, 0.7f),
                AsrWordTiming("আছো", 0.75f, 1.05f)
            )
        )
        assertEquals(CommitDecision.Accept, decision)
    }

    @Test
    fun clearSpokenSingleWordTai_isAcceptedWhenAudioIsStrong() {
        val gate = SpeechGate(SpeechGateConfig(strictness = VadStrictness.BALANCED))
        repeat(10) {
            gate.processFrame(frame(rms = 0.006f, peak = 0.012f, vadScore = 0.05f, isSpeech = false), 50L)
        }
        repeat(9) { // 450ms strong speech
            gate.processFrame(frame(rms = 0.060f, peak = 0.14f, vadScore = 0.75f), 50L)
        }
        val decision = gate.evaluatePostAsr(
            transcript = "তাই",
            partialEventCount = 1,
            wordTimings = listOf(AsrWordTiming("তাই", 0.10f, 0.45f))
        )
        assertEquals("Genuinely spoken strong 'তাই' must NOT be hard-blocked", CommitDecision.Accept, decision)
    }

    @Test
    fun singleWordWithTooShortTiming_isRejected() {
        val gate = SpeechGate(SpeechGateConfig(strictness = VadStrictness.BALANCED))
        repeat(10) {
            gate.processFrame(frame(rms = 0.006f, peak = 0.012f, vadScore = 0.05f, isSpeech = false), 50L)
        }
        repeat(10) {
            gate.processFrame(frame(rms = 0.060f, peak = 0.14f, vadScore = 0.75f), 50L)
        }
        val decision = gate.evaluatePostAsr(
            transcript = "তাই",
            partialEventCount = 1,
            wordTimings = listOf(AsrWordTiming("তাই", 0.10f, 0.18f)) // 0.08s < 0.12s
        )
        assertTrue(decision is CommitDecision.Reject)
        assertEquals(SpeechRejectReason.WEAK_ONE_WORD_COMMIT, (decision as CommitDecision.Reject).reason)
    }

    @Test
    fun singleWordWithZeroPartialsAndBorderlineSnr_isRejected() {
        val gate = SpeechGate(SpeechGateConfig(strictness = VadStrictness.BALANCED))
        // Floor ~0.009 -> signal 0.028 => SNR ~9.8 dB (< 9.5 + 2 = 11.5 dB)
        repeat(10) {
            gate.processFrame(frame(rms = 0.009f, peak = 0.016f, vadScore = 0.08f, isSpeech = false), 50L)
        }
        repeat(9) { // 450ms borderline speech
            gate.processFrame(frame(rms = 0.028f, peak = 0.050f, vadScore = 0.48f), 50L)
        }
        val decision = gate.evaluatePostAsr(
            transcript = "কলম",
            partialEventCount = 0,
            wordTimings = emptyList()
        )
        assertTrue(decision is CommitDecision.Reject)
        assertEquals(SpeechRejectReason.WEAK_ONE_WORD_COMMIT, (decision as CommitDecision.Reject).reason)
    }

    @Test
    fun gentleNoiseGate_attenuatesFloorOnly_neverAmplifiesSilence() {
        val gate = SpeechGate(SpeechGateConfig())
        val samples = floatArrayOf(0.002f, -0.003f, 0.08f, -0.05f)
        gate.applyGentleNoiseGate(samples, samples.size)
        assertTrue("Quiet sample must be attenuated, never amplified", kotlin.math.abs(samples[0]) < 0.002f)
        assertTrue("Quiet negative sample must be attenuated", kotlin.math.abs(samples[1]) < 0.003f)
        assertEquals("Strong speech sample must remain untouched", 0.08f, samples[2], 1e-6f)
        assertEquals("Strong negative speech sample must remain untouched", -0.05f, samples[3], 1e-6f)
    }

    @Test
    fun quietClearVoiceAtNormalDistance_opensGateAndAgcBoostsCleanly() {
        val gate = SpeechGate(
            SpeechGateConfig(
                strictness = VadStrictness.BALANCED,
                sensitivity = com.example.asr.SensitivityProfile.NORMAL,
                noiseMode = com.example.asr.NoiseMode.QUIET_ROOM
            )
        )
        // Very quiet room floor ~0.003 RMS
        repeat(10) {
            gate.processFrame(frame(rms = 0.003f, peak = 0.006f, vadScore = 0.05f, isSpeech = false), 50L)
        }
        // Clear normal voice at 30–45 cm: RMS=0.014, SNR=13.4 dB, VAD=0.52
        var opened = false
        repeat(12) {
            val d = gate.processFrame(frame(rms = 0.014f, peak = 0.030f, vadScore = 0.52f, isSpeech = true), 50L)
            if (d.gateOpenedNow) opened = true
        }
        assertTrue("Clear 30–45 cm voice with strong SNR must open gate", opened)

        val buf = FloatArray(800) { if (it % 2 == 0) 0.014f else -0.014f }
        val gain = gate.agc.process(
            samples = buf,
            count = buf.size,
            frameRms = 0.014f,
            noiseFloorRms = 0.003f,
            isSpeechLike = true,
            snrDb = 13.4f
        )
        assertTrue("AGC should boost quiet clear speech (> 1.2x)", gain > 1.2f)
        assertTrue("Boosted samples must remain unclipped", buf.all { kotlin.math.abs(it) < 0.995f })

        val decision = gate.evaluatePostAsr(
            transcript = "আমি বাংলায় কথা বলছি",
            partialEventCount = 2,
            wordTimings = listOf(AsrWordTiming("আমি", 0.1f, 0.3f))
        )
        assertEquals(CommitDecision.Accept, decision)
    }

    @Test
    fun adaptiveGainProcessor_softLimitsLoudCloseSpeech_andNeverAmplifiesSilence() {
        val agc = com.example.asr.AdaptiveGainProcessor(targetSpeechRms = 0.14f, maxGain = 6.0f)

        // 1. Silence must NEVER be amplified
        val silence = floatArrayOf(0.002f, -0.0015f, 0.001f, -0.002f)
        agc.process(
            samples = silence,
            count = silence.size,
            frameRms = 0.002f,
            noiseFloorRms = 0.002f,
            isSpeechLike = false,
            snrDb = 0f
        )
        assertTrue("Silence must be attenuated or kept low", kotlin.math.abs(silence[0]) < 0.002f)

        // 2. Loud close voice should be soft-limited without exceeding +/- 0.99
        agc.reset(initialGain = 2.0f)
        val loud = floatArrayOf(0.95f, -0.95f, 0.85f, -0.88f)
        agc.process(
            samples = loud,
            count = loud.size,
            frameRms = 0.90f,
            noiseFloorRms = 0.004f,
            isSpeechLike = true,
            snrDb = 47f
        )
        assertTrue("Soft-knee limiter must prevent clipping", loud.all { kotlin.math.abs(it) <= 0.99f })
    }

    @Test
    fun buildCalibration_producesBoundedGainAndCorrectSnr() {
        val cal = SpeechGate.buildCalibration(noiseFloorRms = 0.004f, normalSpeechRms = 0.020f)
        assertTrue(cal.isCalibrated)
        assertTrue("Recommended gain should boost 0.020 RMS toward 0.14", cal.recommendedGain in 5.0f..6.0f)
        assertTrue("Calibrated SNR should be around 14 dB", cal.calibratedSnrDb in 13.0f..15.0f)
    }

    @Test
    fun fanWindNoiseMode_requiresHigherSnrThanQuietRoom() {
        val quiet = SpeechGateConfig(noiseMode = com.example.asr.NoiseMode.QUIET_ROOM)
        val fan = SpeechGateConfig(noiseMode = com.example.asr.NoiseMode.FAN_WIND)
        val street = SpeechGateConfig(noiseMode = com.example.asr.NoiseMode.STREET_MARKET)
        assertTrue(fan.effectiveMinStartSnrDb() > quiet.effectiveMinStartSnrDb())
        assertTrue(street.effectiveMinStartSnrDb() > fan.effectiveMinStartSnrDb())
    }
}
