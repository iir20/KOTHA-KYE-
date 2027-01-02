package com.example.asr

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.tanh

enum class SpeechGateState(val labelBn: String) {
    LISTENING("শুনছি…"),
    CALIBRATING("নয়েজ পরিমাপ…"),
    WAITING_FOR_SPEECH("শুনছি…"),
    SPEAKING("কথা পাচ্ছি"),
    FINISHING("শেষ হচ্ছে…")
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

enum class SensitivityProfile(val displayBn: String, val displayEn: String, val snrOffsetDb: Float, val rmsScale: Float, val vadOffset: Float) {
    LOW("কম (কঠোর)", "Low (strict)", +2.5f, 1.25f, +0.06f),
    NORMAL("স্বাভাবিক", "Normal (25–45 cm)", 0f, 1.0f, 0f),
    HIGH("বেশি (মৃদু কণ্ঠ)", "High (quiet/far)", -2.0f, 0.72f, -0.06f)
}

enum class NoiseMode(
    val displayBn: String,
    val displayEn: String,
    val snrThresholdBoostDb: Float,
    val preferHardwareNs: Boolean,
    val floorAttenuationFactor: Float,
    val maxGain: Float
) {
    QUIET_ROOM("শান্ত ঘর", "Quiet room", 0f, false, 0.35f, 6.0f),
    FAN_WIND("ফ্যান / বাতাস", "Fan / wind", +2.5f, true, 0.20f, 4.5f),
    STREET_MARKET("রাস্তা / বাজার", "Street / market", +3.5f, true, 0.18f, 4.0f),
    BUS_VEHICLE("বাস / গাড়ি", "Bus / vehicle", +4.0f, true, 0.15f, 3.8f)
}

data class VoiceCalibrationData(
    val isCalibrated: Boolean = false,
    val noiseFloorRms: Float = 0.005f,
    val normalSpeechRms: Float = 0.025f,
    val recommendedGain: Float = 3.0f,
    val calibratedAtMs: Long = 0L
) {
    val noiseFloorDbfs: Float get() = SpeechGate.rmsToDbfs(noiseFloorRms)
    val normalSpeechDbfs: Float get() = SpeechGate.rmsToDbfs(normalSpeechRms)
    val calibratedSnrDb: Float get() = SpeechGate.computeSnrDb(normalSpeechRms, max(noiseFloorRms, 0.001f))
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
        minStartRms = 0.024f,
        minStopRms = 0.015f,
        minStartSnrDb = 11.5f,
        minStartVadScore = 0.50f,
        minStopVadScore = 0.33f,
        minValidSpeechMs = 380L,
        minSpeechRatio = 0.22f
    ),
    BALANCED(
        displayBn = "স্বাভাবিক (প্রস্তাবিত)",
        minStartRms = 0.012f,   // SNR-aware: allows clear normal voice at 25–45 cm!
        minStopRms = 0.008f,
        minStartSnrDb = 9.5f,
        minStartVadScore = 0.36f,
        minStopVadScore = 0.24f,
        minValidSpeechMs = 300L,
        minSpeechRatio = 0.16f
    ),
    SENSITIVE(
        displayBn = "সংবেদনশীল (মৃদু কণ্ঠ)",
        minStartRms = 0.008f,
        minStopRms = 0.0055f,
        minStartSnrDb = 7.5f,
        minStartVadScore = 0.30f,
        minStopVadScore = 0.20f,
        minValidSpeechMs = 260L,
        minSpeechRatio = 0.14f
    )
}

data class SpeechGateConfig(
    val strictness: VadStrictness = VadStrictness.BALANCED,
    val sensitivity: SensitivityProfile = SensitivityProfile.NORMAL,
    val noiseMode: NoiseMode = NoiseMode.QUIET_ROOM,
    val calibration: VoiceCalibrationData = VoiceCalibrationData(),
    val tapBlankingMs: Long = 160L,
    val calibrationMs: Long = 300L,
    val consecutiveFramesToOpen: Int = 3, // ~150ms at 50ms chunks
    val endpointSilenceMs: Long = 1050L,  // natural Bangla pauses won't cut mid-sentence
    val noSpeechTimeoutMs: Long = 6000L,
    val maxPreRollMs: Long = 600L,        // captures first syllable cleanly
    val sampleRateHz: Int = 16_000
) {
    /**
     * Effective SNR-aware thresholds combining strictness, sensitivity, noise mode,
     * and optional per-device calibration. Quiet clear speech with good SNR passes!
     */
    fun effectiveMinStartRms(): Float {
        val base = strictness.minStartRms * sensitivity.rmsScale
        return if (calibration.isCalibrated) {
            val calStart = (calibration.noiseFloorRms * 2.4f)
                .coerceAtMost(calibration.normalSpeechRms * 0.55f)
                .coerceAtLeast(0.006f)
            min(base * 1.15f, calStart).coerceIn(0.006f, 0.040f)
        } else {
            base.coerceIn(0.006f, 0.040f)
        }
    }

    fun effectiveMinStopRms(): Float = (effectiveMinStartRms() * 0.65f).coerceAtLeast(0.0045f)

    fun effectiveMinStartSnrDb(): Float {
        return (strictness.minStartSnrDb + sensitivity.snrOffsetDb + noiseMode.snrThresholdBoostDb)
            .coerceIn(6.5f, 16.0f)
    }

    fun effectiveMinStartVadScore(): Float {
        return (strictness.minStartVadScore + sensitivity.vadOffset).coerceIn(0.26f, 0.68f)
    }

    fun effectiveMinStopVadScore(): Float {
        return (strictness.minStopVadScore + sensitivity.vadOffset * 0.7f).coerceIn(0.18f, 0.48f)
    }

    /** Hard floor below which nothing is treated as normal voice even in dead quiet rooms. */
    fun hardNoiseFloorCeilingRms(): Float = 0.0045f
}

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
    val appliedGain: Float,
    val distanceHintBn: String,
    val consecutiveSpeechFrames: Int,
    val validSpeechDurationMs: Long,
    val speechRatio: Float
)

sealed class CommitDecision {
    data object Accept : CommitDecision()
    data class Reject(val reason: SpeechRejectReason, val detail: String) : CommitDecision()
}

/**
 * Adaptive Microphone Gain / AGC + Soft-Knee Limiter.
 *
 * - Normalizes quiet, clear speech (high SNR) at 25–45 cm to a healthy TinyASR level (~0.14 RMS).
 * - Soft-limits loud close speech via tanh so it never clips or garbles.
 * - NEVER amplifies silence or steady noise floor into fake speech!
 */
class AdaptiveGainProcessor(
    private val targetSpeechRms: Float = 0.14f,
    private val maxGain: Float = 6.0f,
    private val minGain: Float = 0.65f,
    private val floorAttenuation: Float = 0.30f
) {
    @Volatile
    var currentGain: Float = 1.0f
        private set

    fun reset(initialGain: Float = 1.0f) {
        currentGain = initialGain.coerceIn(minGain, maxGain)
    }

    /**
     * Applies gain to [samples] (in-place) only when [isSpeechLike] is true.
     * On non-speech / floor frames, attenuates room floor instead of boosting noise.
     */
    fun process(
        samples: FloatArray,
        count: Int,
        frameRms: Float,
        noiseFloorRms: Float,
        isSpeechLike: Boolean,
        snrDb: Float,
        calibratedGainHint: Float? = null
    ): Float {
        if (count <= 0) return currentGain

        val hasGoodSnr = isSpeechLike && snrDb >= 6.5f && frameRms > max(noiseFloorRms * 1.8f, 0.005f)
        if (!hasGoodSnr) {
            // Smoothly decay gain toward unity/gentle attenuation; NEVER boost silence!
            currentGain = (currentGain * 0.90f + 1.0f * 0.10f).coerceIn(minGain, maxGain)
            val gateThr = max(noiseFloorRms * 1.35f, 0.005f)
            for (i in 0 until count) {
                val s = samples[i]
                if (abs(s) < gateThr) {
                    samples[i] = s * floorAttenuation
                }
            }
            return currentGain
        }

        val desiredGain = if (frameRms > 0.001f) {
            (targetSpeechRms / frameRms).coerceIn(minGain, maxGain)
        } else {
            calibratedGainHint?.coerceIn(minGain, maxGain) ?: 1.0f
        }
        // Smooth AGC attack/release so syllables don't pump
        val alpha = if (desiredGain < currentGain) 0.35f else 0.14f
        currentGain = (currentGain * (1f - alpha) + desiredGain * alpha).coerceIn(minGain, maxGain)

        val g = currentGain
        for (i in 0 until count) {
            val boosted = samples[i] * g
            // Soft-knee limiter above 0.72 full-scale to eliminate clipping on loud close voice
            samples[i] = if (abs(boosted) <= 0.72f) {
                boosted
            } else {
                val sign = if (boosted >= 0f) 1f else -1f
                val excess = abs(boosted) - 0.72f
                (sign * (0.72f + 0.27f * tanh((excess / 0.27f).toDouble()).toFloat())).coerceIn(-0.99f, 0.99f)
            }
        }
        return currentGain
    }
}

/**
 * Pure Kotlin adaptive speech gate + pre-roll buffer + endpointing + post-ASR hallucination filter.
 *
 * Upgraded for normal phone-holding distance (25–45 cm):
 * - Uses VAD + SNR together (quiet clear speech well above room floor passes!)
 * - Rejects silence, fan hum, breath, and tap transients with zero commits.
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
    private var quietAttemptFrames = 0

    // Adaptive ambient noise floor stats
    private var noiseFloorRms: Float = if (config.calibration.isCalibrated) {
        config.calibration.noiseFloorRms.coerceIn(0.0015f, 0.03f)
    } else 0.006f
    private var noiseFloorPeak: Float = noiseFloorRms * 1.8f
    private var noiseSamplesCount = if (config.calibration.isCalibrated) 4 else 0
    private var noiseRmsSum = if (config.calibration.isCalibrated) noiseFloorRms.toDouble() * 4 else 0.0

    // Active speech energy stats
    private var speechRmsSum = 0.0
    private var speechRmsCount = 0
    private var maxSpeechRms = 0f
    private var maxSpeechPeak = 0f
    private var maxSpeechVadScore = 0f
    private var lastSnrDb = 0f

    // Adaptive AGC processor
    val agc = AdaptiveGainProcessor(
        targetSpeechRms = 0.14f,
        maxGain = config.noiseMode.maxGain,
        floorAttenuation = config.noiseMode.floorAttenuationFactor
    )

    // Pre-roll ring buffer (stores raw float chunks before gate opens)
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
        quietAttemptFrames = 0

        noiseFloorRms = if (config.calibration.isCalibrated) {
            config.calibration.noiseFloorRms.coerceIn(0.0015f, 0.03f)
        } else 0.006f
        noiseFloorPeak = noiseFloorRms * 1.8f
        noiseSamplesCount = if (config.calibration.isCalibrated) 4 else 0
        noiseRmsSum = if (config.calibration.isCalibrated) noiseFloorRms.toDouble() * 4 else 0.0

        speechRmsSum = 0.0
        speechRmsCount = 0
        maxSpeechRms = 0f
        maxSpeechPeak = 0f
        maxSpeechVadScore = 0f
        lastSnrDb = 0f

        agc.reset(if (config.calibration.isCalibrated) config.calibration.recommendedGain else 1.0f)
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

        val minStartRms = config.effectiveMinStartRms()
        val minStopRms = config.effectiveMinStopRms()
        val minStartSnr = config.effectiveMinStartSnrDb()
        val minStartVad = config.effectiveMinStartVadScore()
        val minStopVad = config.effectiveMinStopVadScore()

        // 1. Ignore initial tap/click transient after pressing mic button
        if (elapsedAudioMs <= config.tapBlankingMs) {
            state = SpeechGateState.LISTENING
            if (stats.rms >= minStartRms * 1.4f || stats.peak >= 0.08f) {
                tapTransientOnly = true
            }
            return buildDecision(gateOpenedNow = false, isSpeech = false, shouldStop = false, stopReason = null)
        }

        totalPostBlankMs += frameDurationMs
        totalPostBlankFrames++

        val snrDb = computeSnrDb(stats.rms, max(noiseFloorRms, 0.0012f))
        lastSnrDb = snrDb

        // SNR-aware start condition:
        // (a) Standard speech meeting effective RMS + VAD + SNR, OR
        // (b) Quiet clear speech (25–45 cm) well above a very low room noise floor with strong VAD
        val standardStart = stats.rms >= minStartRms &&
            stats.vadScore >= minStartVad &&
            snrDb >= minStartSnr &&
            stats.peak >= minStartRms * 1.25f

        val quietHighSnrStart = stats.rms >= (minStartRms * 0.72f).coerceAtLeast(0.006f) &&
            stats.vadScore >= (minStartVad + 0.08f) &&
            snrDb >= (minStartSnr + 3.0f) &&
            stats.peak >= stats.rms * 1.30f

        val isStrongStart = standardStart || quietHighSnrStart

        val isSustainSpeech = stats.rms >= minStopRms &&
            stats.vadScore >= minStopVad &&
            snrDb >= (minStartSnr - 3.5f).coerceAtLeast(4.0f)

        // Track if user sounds slightly too quiet/far (to show helpful Bangla distance hint)
        if (!isOpen() && stats.vadScore >= minStartVad * 0.85f && !isStrongStart && stats.rms > noiseFloorRms * 1.4f) {
            quietAttemptFrames++
        }

        // 2. Short calibration window (still allows immediate loud/clear speech to open gate)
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
        val minStartRms = config.effectiveMinStartRms()
        val minStopRms = config.effectiveMinStopRms()
        val minStartSnr = config.effectiveMinStartSnrDb()
        val speechRms = getMeanSpeechRms()
        val snrDb = getOverallSnrDb()
        val ratio = getSpeechRatio()

        if (maxConsecutiveSpeechFrames == 0 && speechFrameCount == 0) {
            return if (tapTransientOnly) SpeechRejectReason.TAP_TRANSIENT else SpeechRejectReason.NO_SPEECH
        }
        // Reject only if BOTH below absolute quiet floor AND below high-SNR quiet pass
        val passedQuietHighSnr = maxSpeechRms >= (minStartRms * 0.72f).coerceAtLeast(0.006f) && snrDb >= (minStartSnr + 3.0f)
        if (maxSpeechRms < minStartRms && !passedQuietHighSnr) {
            return SpeechRejectReason.TOO_QUIET
        }
        if (snrDb < minStartSnr - 1.5f) {
            return SpeechRejectReason.LOW_SNR
        }
        if (validSpeechMs < strict.minValidSpeechMs) {
            return if (tapTransientOnly && maxConsecutiveSpeechFrames <= 2) {
                SpeechRejectReason.TAP_TRANSIENT
            } else {
                SpeechRejectReason.TOO_SHORT
            }
        }
        if (ratio < strict.minSpeechRatio && validSpeechMs < 650L) {
            return SpeechRejectReason.LOW_VAD_RATIO
        }
        if (speechRms < minStopRms * 0.85f && !passedQuietHighSnr) {
            return SpeechRejectReason.TOO_QUIET
        }
        return SpeechRejectReason.NONE
    }

    /**
     * Post-ASR hallucination filter — blocks weak 1-word commits ("তাই", "তুমি", etc.) on noise
     * while accepting genuinely spoken single words with strong SNR/VAD evidence.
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

        val minStartRms = config.effectiveMinStartRms()
        val minStopRms = config.effectiveMinStopRms()
        val minStartSnr = config.effectiveMinStartSnrDb()
        val minStartVad = config.effectiveMinStartVadScore()
        val speechRms = getMeanSpeechRms()
        val snrDb = getOverallSnrDb()
        val ratio = getSpeechRatio()

        if (words.size == 1) {
            val single = words[0]
            val isSuspiciousShortWord = single in COMMON_SILENCE_HALLUCINATIONS

            val timingDuration = wordTimings.firstOrNull {
                it.text.trimEnd('।', '.', ',', '?', '!') == single
            }?.durationSec
            if (timingDuration != null && timingDuration < 0.12f) {
                return CommitDecision.Reject(
                    SpeechRejectReason.WEAK_ONE_WORD_COMMIT,
                    "Word duration too short (${String.format("%.2fs", timingDuration)})"
                )
            }

            if (partialEventCount == 0 && (maxSpeechRms < minStartRms * 1.15f || snrDb < minStartSnr + 3.0f)) {
                return CommitDecision.Reject(
                    SpeechRejectReason.WEAK_ONE_WORD_COMMIT,
                    "One-word commit with no partials and weak SNR (${String.format("%.1f", snrDb)} dB)"
                )
            }

            if (isSuspiciousShortWord) {
                val strongEnough = validSpeechMs >= config.strictness.minValidSpeechMs &&
                    (maxSpeechRms >= minStartRms * 1.05f || snrDb >= minStartSnr + 3.5f) &&
                    speechRms >= minStopRms * 0.95f &&
                    snrDb >= minStartSnr + 1.0f &&
                    maxSpeechVadScore >= minStartVad + 0.05f &&
                    ratio >= config.strictness.minSpeechRatio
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
     * Gentle software noise gate for MIC fallback — attenuates floor only, never amplifies silence.
     */
    fun applyGentleNoiseGate(samples: FloatArray, count: Int) {
        val gateThreshold = max(noiseFloorRms * 1.25f, 0.005f)
        val factor = config.noiseMode.floorAttenuationFactor
        for (i in 0 until count) {
            val s = samples[i]
            if (abs(s) < gateThreshold) {
                samples[i] = s * factor
            }
        }
    }

    private fun computeDistanceHintBn(): String {
        return when {
            state == SpeechGateState.SPEAKING -> "কথা পাচ্ছি"
            quietAttemptFrames >= 4 -> "আরেকটু কাছে/জোরে বলুন"
            state == SpeechGateState.FINISHING && maxConsecutiveSpeechFrames == 0 -> "কোনো কথা শোনা যায়নি"
            else -> "শুনছি…"
        }
    }

    private fun updateNoiseFloor(rms: Float, peak: Float) {
        if (rms <= 0f) return
        if (noiseSamplesCount >= 4 && rms > noiseFloorRms * 2.8f) return
        noiseRmsSum += rms
        noiseSamplesCount++
        val avg = (noiseRmsSum / noiseSamplesCount).toFloat()
        noiseFloorRms = if (noiseSamplesCount <= 6) avg else (noiseFloorRms * 0.85f + rms * 0.15f)
        if (peak > noiseFloorPeak && peak < config.effectiveMinStartRms() * 1.4f) {
            noiseFloorPeak = noiseFloorPeak * 0.8f + peak * 0.2f
        }
    }

    fun getNoiseFloorRms(): Float = noiseFloorRms
    fun getNoiseFloorDbfs(): Float = rmsToDbfs(noiseFloorRms)
    fun getMeanSpeechRms(): Float = if (speechRmsCount > 0) (speechRmsSum / speechRmsCount).toFloat() else 0f
    fun getMaxSpeechRms(): Float = maxSpeechRms
    fun getSpeechDbfs(): Float = rmsToDbfs(max(getMeanSpeechRms(), maxSpeechRms * 0.7f))
    fun getOverallSnrDb(): Float = computeSnrDb(maxSpeechRms, max(noiseFloorRms, 0.0012f))
    fun getValidSpeechMs(): Long = validSpeechMs
    fun getSpeechRatio(): Float = if (totalPostBlankFrames > 0) speechFrameCount.toFloat() / totalPostBlankFrames else 0f
    fun getMaxConsecutiveSpeechFrames(): Int = maxConsecutiveSpeechFrames
    fun getAppliedGain(): Float = agc.currentGain
    fun getDistanceHintBn(): String = computeDistanceHintBn()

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
            snrDb = lastSnrDb,
            appliedGain = agc.currentGain,
            distanceHintBn = computeDistanceHintBn(),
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

        /** Computes recommended calibration data from silence RMS & normal-voice RMS samples. */
        fun buildCalibration(noiseFloorRms: Float, normalSpeechRms: Float): VoiceCalibrationData {
            val safeFloor = noiseFloorRms.coerceIn(0.001f, 0.04f)
            val safeSpeech = normalSpeechRms.coerceAtLeast(safeFloor * 2.0f).coerceIn(0.008f, 0.45f)
            val gain = (0.14f / safeSpeech).coerceIn(0.75f, 6.0f)
            return VoiceCalibrationData(
                isCalibrated = true,
                noiseFloorRms = safeFloor,
                normalSpeechRms = safeSpeech,
                recommendedGain = gain,
                calibratedAtMs = System.currentTimeMillis()
            )
        }
    }
}
