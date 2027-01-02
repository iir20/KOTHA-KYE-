package com.example.asr

import kotlin.math.log10
import kotlin.math.max

enum class SpeechGateState(val labelBn: String) {
    LISTENING("শুরু হচ্ছে"),
    CALIBRATING("নয়েজ পরিমাপ"),
    WAITING_FOR_SPEECH("কথার অপেক্ষায়"),
    SPEAKING("কথা শনাক্ত"),
    FINISHING("শেষ হচ্ছে")
}

enum class SpeechRejectReason {
    NONE,
    TOO_QUIET,
    LOW_SNR,
    TOO_SHORT,
    LOW_VAD_RATIO,
    TAP_TRANSIENT,
    WEAK_ONE_WORD_COMMIT,
    NO_SPEECH
}

enum class VadStrictness(
    val displayBn: String,
    val minStartRms: Float,
    val minStopRms: Float,
    val minStartSnrDb: Float,
    val minStartVadScore: Float,
    val minStopVadScore: Float,
    val minValidSpeechMs: Long,
    val minSpeechRatio: Float
) {
    STRICT(
        displayBn = "কঠোর (কম ভুল)",
        minStartRms = 0.032f,
        minStopRms = 0.020f,
        minStartSnrDb = 11.5f,
        minStartVadScore = 0.52f,
        minStopVadScore = 0.34f,
        minValidSpeechMs = 420L,
        minSpeechRatio = 0.25f
    ),
    BALANCED(
        displayBn = "স্বাভাবিক (প্রস্তাবিত)",
        minStartRms = 0.026f,
        minStopRms = 0.017f,
        minStartSnrDb = 9.5f,
        minStartVadScore = 0.45f,
        minStopVadScore = 0.30f,
        minValidSpeechMs = 350L,
        minSpeechRatio = 0.20f
    ),
    SENSITIVE(
        displayBn = "সংবেদনশীল (মৃদু কণ্ঠ)",
        minStartRms = 0.019f,
        minStopRms = 0.013f,
        minStartSnrDb = 7.5f,
        minStartVadScore = 0.38f,
        minStopVadScore = 0.25f,
        minValidSpeechMs = 280L,
        minSpeechRatio = 0.16f
    )
}

data class SpeechGateConfig(
    val strictness: VadStrictness = VadStrictness.BALANCED,
    val tapBlankingMs: Long = 160L,
    val calibrationMs: Long = 350L,
    val consecutiveFramesToOpen: Int = 3, // ~150ms at 50ms chunks
    val endpointSilenceMs: Long = 850L,
    val noSpeechTimeoutMs: Long = 5500L,
    val maxPreRollMs: Long = 500L,
    val sampleRateHz: Int = 16_000
)

data class GateDecision(
    val state: SpeechGateState,
    val gateOpenedNow: Boolean,
    val isGateOpen: Boolean,
    val isSpeechFrame: Boolean,
    val shouldEndpointStop: Boolean,
    val stopReason: SpeechRejectReason?,
    val noiseFloorRms: Float,
    val noiseFloorDbfs: Float,
    val speechRms: Float,
    val speechDbfs: Float,
    val snrDb: Float,
    val consecutiveSpeechFrames: Int,
    val validSpeechDurationMs: Long,
    val speechRatio: Float
)

sealed class CommitDecision {
    data object Accept : CommitDecision()
    data class Reject(val reason: SpeechRejectReason, val detail: String) : CommitDecision()
}

/**
 * Pure Kotlin adaptive speech gate + pre-roll buffer + endpointing + post-ASR hallucination filter.
 *
 * Designed specifically to eliminate false silence commits (like "তাই।" / "তুমি" from -43.7 dBFS
 * room noise on Nothing Phone A059) while keeping normal spoken Bangla snappy and reliable.
 */
class SpeechGate(private val config: SpeechGateConfig = SpeechGateConfig()) {

    var state: SpeechGateState = SpeechGateState.LISTENING
        private set

    private var elapsedAudioMs: Long = 0L
    private var lastFrameSpeech = false
    private var consecutiveSpeechFrames = 0
    private var maxConsecutiveSpeechFrames = 0
    private var validSpeechMs: Long = 0L
    private var totalPostBlankMs: Long = 0L
    private var speechFrameCount = 0
    private var totalPostBlankFrames = 0
    private var trailingSilenceMs: Long = 0L
    private var firstSpeechStartMs: Long = -1L
    private var lastSpeechEndMs: Long = -1L
    private var tapTransientOnly = false

    // Adaptive ambient noise floor stats
    private var noiseFloorRms: Float = 0.008f
    private var noiseFloorPeak: Float = 0.015f
    private var noiseSamplesCount = 0
    private var noiseRmsSum = 0.0

    // Active speech energy stats
    private var speechRmsSum = 0.0
    private var speechRmsCount = 0
    private var maxSpeechRms = 0f
    private var maxSpeechPeak = 0f
    private var maxSpeechVadScore = 0f

    // Pre-roll ring buffer (stores recent float chunks before gate opens)
    private val preRollChunks = ArrayDeque<FloatArray>()
    private var preRollSamples = 0
    private val maxPreRollSamples = ((config.maxPreRollMs * config.sampleRateHz) / 1000L).toInt()

    fun reset() {
        state = SpeechGateState.LISTENING
        elapsedAudioMs = 0L
        lastFrameSpeech = false
        consecutiveSpeechFrames = 0
        maxConsecutiveSpeechFrames = 0
        validSpeechMs = 0L
        totalPostBlankMs = 0L
        speechFrameCount = 0
        totalPostBlankFrames = 0
        trailingSilenceMs = 0L
        firstSpeechStartMs = -1L
        lastSpeechEndMs = -1L
        tapTransientOnly = false

        noiseFloorRms = 0.008f
        noiseFloorPeak = 0.015f
        noiseSamplesCount = 0
        noiseRmsSum = 0.0

        speechRmsSum = 0.0
        speechRmsCount = 0
        maxSpeechRms = 0f
        maxSpeechPeak = 0f
        maxSpeechVadScore = 0f

        preRollChunks.clear()
        preRollSamples = 0
    }

    fun isOpen(): Boolean = state == SpeechGateState.SPEAKING || state == SpeechGateState.FINISHING

    fun pushPreRoll(samples: FloatArray, count: Int) {
        if (isOpen() || count <= 0) return
        val copy = samples.copyOf(count)
        preRollChunks.addLast(copy)
        preRollSamples += count
        while (preRollSamples > maxPreRollSamples && preRollChunks.isNotEmpty()) {
            val removed = preRollChunks.removeFirst()
            preRollSamples -= removed.size
        }
    }

    fun drainPreRoll(): List<FloatArray> {
        val out = preRollChunks.toList()
        preRollChunks.clear()
        preRollSamples = 0
        return out
    }

    fun processFrame(stats: VadFrameStats, frameDurationMs: Long): GateDecision {
        val prevElapsed = elapsedAudioMs
        elapsedAudioMs += frameDurationMs.coerceAtLeast(1L)
        val strict = config.strictness

        // 1. Ignore initial tap/click transient after pressing mic button
        if (elapsedAudioMs <= config.tapBlankingMs) {
            state = SpeechGateState.LISTENING
            if (stats.rms >= strict.minStartRms * 1.1f || stats.peak >= 0.08f) {
                tapTransientOnly = true
            }
            return buildDecision(gateOpenedNow = false, isSpeech = false, shouldStop = false, stopReason = null)
        }

        totalPostBlankMs += frameDurationMs
        totalPostBlankFrames++

        val snrDb = computeSnrDb(stats.rms, max(noiseFloorRms, 0.0015f))
        val isStrongStart = stats.rms >= strict.minStartRms &&
            stats.vadScore >= strict.minStartVadScore &&
            snrDb >= strict.minStartSnrDb &&
            stats.peak >= strict.minStartRms * 1.35f

        val isSustainSpeech = stats.rms >= strict.minStopRms &&
            stats.vadScore >= strict.minStopVadScore &&
            snrDb >= (strict.minStartSnrDb - 3.5f).coerceAtLeast(4f)

        // 2. Calibration phase (still allows immediate loud speech to open gate quickly!)
        val inCalibrationWindow = elapsedAudioMs <= (config.tapBlankingMs + config.calibrationMs)
        if (inCalibrationWindow && !isStrongStart) {
            state = SpeechGateState.CALIBRATING
            updateNoiseFloor(stats.rms, stats.peak)
            return buildDecision(gateOpenedNow = false, isSpeech = false, shouldStop = false, stopReason = null)
        }

        // 3. Hysteresis speech decision for this frame
        val frameIsSpeech = if (lastFrameSpeech || isOpen()) isSustainSpeech else isStrongStart
        lastFrameSpeech = frameIsSpeech

        var gateOpenedNow = false
        var shouldStop = false
        var stopReason: SpeechRejectReason? = null

        if (frameIsSpeech) {
            consecutiveSpeechFrames++
            if (consecutiveSpeechFrames > maxConsecutiveSpeechFrames) {
                maxConsecutiveSpeechFrames = consecutiveSpeechFrames
            }
            speechFrameCount++
            validSpeechMs += frameDurationMs
            trailingSilenceMs = 0L
            tapTransientOnly = false
            if (firstSpeechStartMs < 0L) firstSpeechStartMs = prevElapsed
            lastSpeechEndMs = elapsedAudioMs

            speechRmsSum += stats.rms
            speechRmsCount++
            if (stats.rms > maxSpeechRms) maxSpeechRms = stats.rms
            if (stats.peak > maxSpeechPeak) maxSpeechPeak = stats.peak
            if (stats.vadScore > maxSpeechVadScore) maxSpeechVadScore = stats.vadScore

            if (!isOpen() && consecutiveSpeechFrames >= config.consecutiveFramesToOpen) {
                state = SpeechGateState.SPEAKING
                gateOpenedNow = true
            }
        } else {
            consecutiveSpeechFrames = 0
            if (!isOpen()) {
                // Slowly adapt ambient noise floor during non-speech
                updateNoiseFloor(stats.rms, stats.peak)
                state = SpeechGateState.WAITING_FOR_SPEECH
                if (elapsedAudioMs >= config.noSpeechTimeoutMs) {
                    state = SpeechGateState.FINISHING
                    shouldStop = true
                    stopReason = if (tapTransientOnly) SpeechRejectReason.TAP_TRANSIENT else SpeechRejectReason.NO_SPEECH
                }
            } else {
                trailingSilenceMs += frameDurationMs
                if (trailingSilenceMs >= config.endpointSilenceMs) {
                    state = SpeechGateState.FINISHING
                    shouldStop = true
                    stopReason = null
                }
            }
        }

        return buildDecision(gateOpenedNow, frameIsSpeech, shouldStop, stopReason)
    }

    /**
     * Evaluates whether a recording contains enough real speech to keep its TinyASR transcript.
     */
    fun evaluatePreCommit(): SpeechRejectReason {
        val strict = config.strictness
        val speechRms = getMeanSpeechRms()
        val snrDb = getOverallSnrDb()
        val ratio = getSpeechRatio()

        if (maxConsecutiveSpeechFrames == 0 && speechFrameCount == 0) {
            return if (tapTransientOnly) SpeechRejectReason.TAP_TRANSIENT else SpeechRejectReason.NO_SPEECH
        }
        if (maxSpeechRms < strict.minStartRms) {
            return SpeechRejectReason.TOO_QUIET
        }
        if (snrDb < strict.minStartSnrDb - 1.5f) {
            return SpeechRejectReason.LOW_SNR
        }
        if (validSpeechMs < strict.minValidSpeechMs) {
            return if (tapTransientOnly && maxConsecutiveSpeechFrames <= 2) {
                SpeechRejectReason.TAP_TRANSIENT
            } else {
                SpeechRejectReason.TOO_SHORT
            }
        }
        if (ratio < strict.minSpeechRatio && validSpeechMs < 700L) {
            return SpeechRejectReason.LOW_VAD_RATIO
        }
        // Reject tiny ultra-low energy spikes even if RMS peaked momentarily
        if (speechRms < strict.minStopRms * 0.95f) {
            return SpeechRejectReason.TOO_QUIET
        }
        return SpeechRejectReason.NONE
    }

    /**
     * Post-ASR hallucination filter — specifically stops 1-word hallucinations like "তাই",
     * "তুমি", "হ্যাঁ", "না", "আচ্ছা" on weak noise while keeping them when genuinely spoken!
     */
    fun evaluatePostAsr(
        transcript: String,
        partialEventCount: Int,
        wordTimings: List<AsrWordTiming>
    ): CommitDecision {
        val preReject = evaluatePreCommit()
        if (preReject != SpeechRejectReason.NONE) {
            return CommitDecision.Reject(preReject, "Pre-commit gate rejected ($preReject)")
        }

        val cleaned = transcript.trim().trimEnd('।', '.', ',', '?', '!')
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) {
            return CommitDecision.Reject(SpeechRejectReason.NO_SPEECH, "Empty transcript")
        }

        val strict = config.strictness
        val speechRms = getMeanSpeechRms()
        val snrDb = getOverallSnrDb()
        val ratio = getSpeechRatio()

        if (words.size == 1) {
            val single = words[0]
            val isSuspiciousShortWord = single in COMMON_SILENCE_HALLUCINATIONS

            // Check word duration if TinyASR provided start/end timing
            val timingDuration = wordTimings.firstOrNull { it.text.trimEnd('।', '.', ',', '?', '!') == single }?.durationSec
            if (timingDuration != null && timingDuration < 0.12f) {
                return CommitDecision.Reject(
                    SpeechRejectReason.WEAK_ONE_WORD_COMMIT,
                    "Word duration too short (${String.format("%.2fs", timingDuration)})"
                )
            }

            // If partials were completely empty and evidence is borderline, reject hallucination
            if (partialEventCount == 0 && (maxSpeechRms < strict.minStartRms * 1.25f || snrDb < strict.minStartSnrDb + 2f)) {
                return CommitDecision.Reject(
                    SpeechRejectReason.WEAK_ONE_WORD_COMMIT,
                    "One-word commit with no partials and weak SNR (${String.format("%.1f", snrDb)} dB)"
                )
            }

            // Suspicious short words require clearly strong evidence (never hard-blocked!)
            if (isSuspiciousShortWord) {
                val strongEnough = validSpeechMs >= strict.minValidSpeechMs &&
                    maxSpeechRms >= strict.minStartRms * 1.15f &&
                    speechRms >= strict.minStopRms * 1.1f &&
                    snrDb >= strict.minStartSnrDb + 1.0f &&
                    maxSpeechVadScore >= strict.minStartVadScore + 0.04f &&
                    ratio >= strict.minSpeechRatio
                if (!strongEnough) {
                    return CommitDecision.Reject(
                        SpeechRejectReason.WEAK_ONE_WORD_COMMIT,
                        "Suspicious word '$single' rejected on weak audio (rms=${String.format("%.3f", maxSpeechRms)}, snr=${String.format("%.1f", snrDb)}dB, speech=${validSpeechMs}ms)"
                    )
                }
            }
        }

        return CommitDecision.Accept
    }

    /**
     * Gentle software noise gate for MIC fallback — attenuates room floor ONLY,
     * never amplifies silence into fake speech.
     */
    fun applyGentleNoiseGate(samples: FloatArray, count: Int) {
        val gateThreshold = max(noiseFloorRms * 1.25f, 0.006f)
        for (i in 0 until count) {
            val s = samples[i]
            val absS = if (s < 0f) -s else s
            if (absS < gateThreshold) {
                samples[i] = s * 0.25f
            }
        }
    }

    private fun updateNoiseFloor(rms: Float, peak: Float) {
        if (rms <= 0f) return
        // Ignore loud sudden bumps while estimating baseline ambient noise
        if (noiseSamplesCount >= 4 && rms > noiseFloorRms * 3.0f) return
        noiseRmsSum += rms
        noiseSamplesCount++
        val avg = (noiseRmsSum / noiseSamplesCount).toFloat()
        // Exponential smoothing keeps rolling floor responsive to fans/AC
        noiseFloorRms = if (noiseSamplesCount <= 6) avg else (noiseFloorRms * 0.85f + rms * 0.15f)
        if (peak > noiseFloorPeak && peak < config.strictness.minStartRms * 1.5f) {
            noiseFloorPeak = noiseFloorPeak * 0.8f + peak * 0.2f
        }
    }

    fun getNoiseFloorRms(): Float = noiseFloorRms
    fun getNoiseFloorDbfs(): Float = rmsToDbfs(noiseFloorRms)
    fun getMeanSpeechRms(): Float = if (speechRmsCount > 0) (speechRmsSum / speechRmsCount).toFloat() else 0f
    fun getMaxSpeechRms(): Float = maxSpeechRms
    fun getSpeechDbfs(): Float = rmsToDbfs(max(getMeanSpeechRms(), maxSpeechRms * 0.7f))
    fun getOverallSnrDb(): Float = computeSnrDb(maxSpeechRms, max(noiseFloorRms, 0.0015f))
    fun getValidSpeechMs(): Long = validSpeechMs
    fun getSpeechRatio(): Float = if (totalPostBlankFrames > 0) speechFrameCount.toFloat() / totalPostBlankFrames else 0f
    fun getMaxConsecutiveSpeechFrames(): Int = maxConsecutiveSpeechFrames

    private fun buildDecision(
        gateOpenedNow: Boolean,
        isSpeech: Boolean,
        shouldStop: Boolean,
        stopReason: SpeechRejectReason?
    ): GateDecision {
        return GateDecision(
            state = state,
            gateOpenedNow = gateOpenedNow,
            isGateOpen = isOpen(),
            isSpeechFrame = isSpeech,
            shouldEndpointStop = shouldStop,
            stopReason = stopReason,
            noiseFloorRms = noiseFloorRms,
            noiseFloorDbfs = rmsToDbfs(noiseFloorRms),
            speechRms = maxSpeechRms,
            speechDbfs = getSpeechDbfs(),
            snrDb = getOverallSnrDb(),
            consecutiveSpeechFrames = consecutiveSpeechFrames,
            validSpeechDurationMs = validSpeechMs,
            speechRatio = getSpeechRatio()
        )
    }

    companion object {
        val COMMON_SILENCE_HALLUCINATIONS = setOf(
            "তাই", "তুমি", "হ্যাঁ", "হ্যা", "না", "আচ্ছা", "হুম", "হু", "ও", "এই", "কি"
        )

        fun rmsToDbfs(rms: Float): Float {
            return if (rms > 1e-6f) (20.0 * log10(rms.toDouble())).toFloat().coerceIn(-96f, 0f) else -96f
        }

        fun computeSnrDb(signalRms: Float, floorRms: Float): Float {
            if (signalRms <= 1e-6f || floorRms <= 1e-6f) return 0f
            return (20.0 * log10((signalRms / floorRms).toDouble())).toFloat().coerceIn(-20f, 60f)
        }
    }
}
