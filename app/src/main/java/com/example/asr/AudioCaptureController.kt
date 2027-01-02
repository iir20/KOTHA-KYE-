package com.example.asr

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

data class DictationUiState(
    val isRecording: Boolean = false,
    val isLoadingModel: Boolean = false,
    val isProcessing: Boolean = false,
    val showSuccessFlash: Boolean = false,
    val elapsedMs: Long = 0L,
    val level: Float = 0f,
    val currentRms: Float = 0f,
    val currentPeak: Float = 0f,
    val currentDbfs: Float = -96f,
    val currentVadScore: Float = 0f,
    val noiseFloorRms: Float = 0f,
    val noiseFloorDbfs: Float = -96f,
    val currentSnrDb: Float = 0f,
    val currentGain: Float = 1.0f,
    val distanceHintBn: String = "",
    val gateState: SpeechGateState = SpeechGateState.LISTENING,
    val consecutiveSpeechFrames: Int = 0,
    val validSpeechDurationMs: Long = 0L,
    val speechFrames: Int = 0,
    val totalFrames: Int = 0,
    val audioSourceName: String = "—",
    val partialEventCount: Int = 0,
    val commitEventCount: Int = 0,
    val waveformBars: List<Float> = List(20) { 0.08f },
    val partialText: String = "",
    val statusTextBn: String = "",
    val lastError: DictationError? = null,
    val lastMetrics: DictationMetrics = DictationMetrics()
)

/**
 * Shared offline dictation pipeline used identically by BOTH Test Screen and KothaKeyImeService.
 *
 * Phase 1 silence-fix guarantees:
 * - Adaptive ambient noise floor calibration & SNR measurement (never amplifies silence!).
 * - Ignores initial tap transient (160ms) after pressing mic button.
 * - Buffers audio in a 500ms pre-roll ring buffer; NEVER starts/pushes silence to TinyASR
 *   until the strict SpeechGate actually opens.
 * - Auto-endpoints after 850ms silence following speech, or 5.5s no-speech timeout.
 * - Post-ASR filter rejects weak one-word commits (e.g. "তাই।" / "তুমি" from room noise)
 *   using RMS, SNR, valid speech duration, speech ratio, partials, and word start/end timings.
 * - Atomic double-commit guard ensures an utterance is emitted at most once.
 */
class AudioCaptureController(
    private val context: Context,
    private val engine: TinyAsrEngine,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(DictationUiState())
    val state: StateFlow<DictationUiState> = _state.asStateFlow()

    private val vad = LocalVadDetector(speechRmsThreshold = 0.008f, minSpeechFrames = 3)
    private var captureJob: Job? = null
    private var timerJob: Job? = null
    private var activeNoiseSuppressor: NoiseSuppressor? = null
    private var activeEchoCanceler: AcousticEchoCanceler? = null

    @Volatile
    private var stopRequested = false

    private val commitEmitted = AtomicBoolean(false)

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun clearError() {
        _state.update { it.copy(lastError = null, showSuccessFlash = false) }
    }

    fun setPasswordDisabledError() {
        _state.update {
            it.copy(
                isRecording = false,
                isLoadingModel = false,
                isProcessing = false,
                lastError = DictationError.PasswordFieldDisabled
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startDictation(
        sourcePreference: AudioSourcePreference = AudioSourcePreference.AUTO,
        vadStrictness: VadStrictness = VadStrictness.BALANCED,
        sensitivity: SensitivityProfile = SensitivityProfile.NORMAL,
        noiseMode: NoiseMode = NoiseMode.QUIET_ROOM,
        calibration: VoiceCalibrationData = VoiceCalibrationData(),
        onFinalTranscript: (String, DictationMetrics) -> Unit
    ) {
        if (_state.value.isRecording || _state.value.isProcessing || _state.value.isLoadingModel) return

        if (!hasMicPermission()) {
            _state.update { it.copy(lastError = DictationError.MicPermissionDenied) }
            return
        }

        val info = engine.refreshModelInfo()
        val preflightError: DictationError? = when (info.state) {
            ModelState.NATIVE_LIBRARY_MISSING -> DictationError.NativeLibraryMissing
            ModelState.MODEL_FILE_MISSING -> DictationError.ModelMissing
            ModelState.MODEL_CORRUPT -> DictationError.ModelCorrupt
            ModelState.READY_LOADED, ModelState.BUNDLED_NOT_LOADED -> null
        }

        if (preflightError != null) {
            _state.update {
                it.copy(
                    isRecording = false,
                    isLoadingModel = false,
                    isProcessing = false,
                    statusTextBn = preflightError.shortBn,
                    lastError = preflightError
                )
            }
            return
        }

        stopRequested = false
        commitEmitted.set(false)
        vad.reset()
        val gateConfig = SpeechGateConfig(
            strictness = vadStrictness,
            sensitivity = sensitivity,
            noiseMode = noiseMode,
            calibration = calibration
        )
        val gate = SpeechGate(gateConfig)
        if (calibration.isCalibrated) {
            gate.agc.reset(calibration.recommendedGain)
        }
        val memBefore = engine.getCurrentApproxMemoryMb()

        _state.update {
            it.copy(
                isLoadingModel = !info.isModelLoadedInMemory,
                isRecording = false,
                isProcessing = false,
                showSuccessFlash = false,
                elapsedMs = 0L,
                level = 0f,
                currentRms = 0f,
                currentPeak = 0f,
                currentDbfs = -96f,
                currentVadScore = 0f,
                noiseFloorRms = if (calibration.isCalibrated) calibration.noiseFloorRms else 0f,
                noiseFloorDbfs = if (calibration.isCalibrated) calibration.noiseFloorDbfs else -96f,
                currentSnrDb = 0f,
                currentGain = if (calibration.isCalibrated) calibration.recommendedGain else 1.0f,
                distanceHintBn = "শুনছি…",
                gateState = SpeechGateState.LISTENING,
                consecutiveSpeechFrames = 0,
                validSpeechDurationMs = 0L,
                speechFrames = 0,
                totalFrames = 0,
                audioSourceName = "—",
                partialEventCount = 0,
                commitEventCount = 0,
                waveformBars = List(20) { 0.08f },
                partialText = "",
                statusTextBn = if (info.isModelLoadedInMemory) "শুনছি..." else "মডেল লোড হচ্ছে...",
                lastError = null
            )
        }

        captureJob = scope.launch(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            var sessionStarted = false
            var modelLoadTimeMs = engine.modelInfo.value.lastLoadTimeMs
            var audioSourceUsed = "VOICE_RECOGNITION"
            var fellBackToMic = false
            var audioEffectsInfo = "none"
            var bufferSizeBytes = 0
            var totalSamplesRead = 0L
            var totalNonZeroSamples = 0L
            var readErrors = 0
            var lastReadErr = 0
            var partialEvents = 0
            var commitEvents = 0
            var replaceEvents = 0
            var eouEvents = 0
            var lastRawSnippet = ""
            var finishRawSnippet = ""
            var startWallMs = System.currentTimeMillis()
            var recordingDurationMs = 0L
            var recognitionTimeMs = 0L
            var endpointRejectReason: SpeechRejectReason? = null

            fun makeMetrics(
                finalTranscript: String = "",
                rejectReason: SpeechRejectReason = SpeechRejectReason.NONE,
                rejectedCandidate: String = ""
            ) = buildMetrics(
                recordingDurationMs = recordingDurationMs,
                finalTranscript = finalTranscript,
                recognitionTimeMs = recognitionTimeMs,
                modelLoadTimeMs = modelLoadTimeMs,
                memBefore = memBefore,
                audioSourceUsed = audioSourceUsed,
                fellBackToMic = fellBackToMic,
                audioEffectsInfo = audioEffectsInfo,
                bufferSizeBytes = bufferSizeBytes,
                totalSamplesRead = totalSamplesRead,
                totalNonZeroSamples = totalNonZeroSamples,
                readErrors = readErrors,
                lastReadErr = lastReadErr,
                gate = gate,
                strictness = vadStrictness,
                sensitivity = sensitivity,
                noiseMode = noiseMode,
                isCalibrated = calibration.isCalibrated,
                rejectReason = rejectReason,
                rejectedCandidate = rejectedCandidate,
                partialEvents = partialEvents,
                commitEvents = commitEvents,
                replaceEvents = replaceEvents,
                eouEvents = eouEvents,
                lastRawSnippet = lastRawSnippet,
                finishRawSnippet = finishRawSnippet
            )

            try {
                // 1. Ensure model is loaded in RAM (session is created lazily ONLY after speech gate opens!)
                val loadResult = engine.ensureModelsLoaded()
                if (loadResult.isFailure) {
                    val err = (loadResult.exceptionOrNull() as? TinyAsrEngine.EngineException)?.error
                        ?: DictationError.ModelCorrupt
                    failWithMetrics(err, makeMetrics(rejectReason = SpeechRejectReason.NO_SPEECH))
                    return@launch
                }
                modelLoadTimeMs = loadResult.getOrDefault(modelLoadTimeMs)

                // 2. Initialize AudioRecord according to preference
                val minBuffer = AudioRecord.getMinBufferSize(
                    TinyAsrEngine.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuffer <= 0) {
                    failWithMetrics(DictationError.MicBusy, makeMetrics(rejectReason = SpeechRejectReason.NO_SPEECH))
                    return@launch
                }
                bufferSizeBytes = (minBuffer * 4).coerceAtLeast(6400)

                val opened = openBestAudioRecord(sourcePreference, bufferSizeBytes)
                if (opened == null) {
                    failWithMetrics(DictationError.MicBusy, makeMetrics(rejectReason = SpeechRejectReason.NO_SPEECH))
                    return@launch
                }
                recorder = opened.first
                audioSourceUsed = opened.second
                fellBackToMic = opened.third
                audioEffectsInfo = configureAudioEffects(recorder.audioSessionId, noiseMode)

                startWallMs = System.currentTimeMillis()
                _state.update {
                    it.copy(
                        isLoadingModel = false,
                        isRecording = true,
                        audioSourceName = audioSourceUsed,
                        gateState = SpeechGateState.LISTENING,
                        distanceHintBn = "শুনছি…",
                        statusTextBn = "শুনছি…"
                    )
                }

                timerJob?.cancel()
                timerJob = scope.launch(Dispatchers.Default) {
                    while (isActive && _state.value.isRecording) {
                        delay(100L)
                        _state.update { it.copy(elapsedMs = System.currentTimeMillis() - startWallMs) }
                    }
                }

                val chunkSamples = 800 // 50ms chunks at 16 kHz mono for responsive gating & endpointing
                val shortBuf = ShortArray(chunkSamples)
                val floatBuf = FloatArray(chunkSamples)
                val committedBuilder = StringBuilder()
                val committedTimings = mutableListOf<AsrWordTiming>()
                val usedPartialStreaming = engine.modelInfo.value.supportsPartialStreaming
                var deadZeroChunks = 0
                var triedMidStreamFallback = fellBackToMic || sourcePreference == AudioSourcePreference.VOICE_RECOGNITION

                while (isActive && !stopRequested) {
                    val readCount = recorder?.read(shortBuf, 0, shortBuf.size, AudioRecord.READ_BLOCKING) ?: -1
                    if (readCount > 0) {
                        val nonZero = vad.pcm16ToFloat(shortBuf, floatBuf, readCount)
                        totalSamplesRead += readCount
                        totalNonZeroSamples += nonZero

                        // Detect dead-zero VOICE_RECOGNITION HAL bug and seamlessly swap to MIC
                        if (!triedMidStreamFallback && nonZero == 0) {
                            deadZeroChunks++
                            if (deadZeroChunks >= 10) { // ~500ms of pure zeros
                                triedMidStreamFallback = true
                                val fallback = tryOpenAndStart(MediaRecorder.AudioSource.MIC, bufferSizeBytes)
                                if (fallback != null) {
                                    runCatching { recorder?.stop() }
                                    runCatching { recorder?.release() }
                                    recorder = fallback
                                    audioSourceUsed = "MIC"
                                    fellBackToMic = true
                                    audioEffectsInfo = configureAudioEffects(fallback.audioSessionId, noiseMode)
                                    _state.update { it.copy(audioSourceName = "MIC") }
                                    continue
                                }
                            }
                        } else if (nonZero > 0) {
                            deadZeroChunks = 0
                        }

                        val stats = vad.analyzeFrame(floatBuf, readCount)
                        val frameDurationMs = (readCount * 1000L) / TinyAsrEngine.SAMPLE_RATE_HZ
                        val gateDecision = gate.processFrame(stats, frameDurationMs)

                        // Do NOT push pure silence into TinyASR before speech gate opens!
                        if (!gateDecision.isGateOpen) {
                            gate.pushPreRoll(floatBuf, readCount)
                        } else {
                            if (gateDecision.gateOpenedNow && !sessionStarted) {
                                val sr = engine.startSession("bn")
                                if (sr.isSuccess) {
                                    sessionStarted = true
                                    // Flush pre-roll chunks with AGC so the first syllable is clear & unclipped
                                    val preRoll = gate.drainPreRoll()
                                    for (chunk in preRoll) {
                                        val chunkStats = vad.analyzeFrame(chunk, chunk.size)
                                        val chunkSnr = SpeechGate.computeSnrDb(chunkStats.rms, gate.getNoiseFloorRms().coerceAtLeast(0.0012f))
                                        gate.agc.process(
                                            samples = chunk,
                                            count = chunk.size,
                                            frameRms = chunkStats.rms,
                                            noiseFloorRms = gate.getNoiseFloorRms(),
                                            isSpeechLike = chunkStats.vadScore >= gateConfig.effectiveMinStopVadScore(),
                                            snrDb = chunkSnr,
                                            calibratedGainHint = if (calibration.isCalibrated) calibration.recommendedGain else null
                                        )
                                        val ev = engine.pushAudioSamples(chunk, chunk.size)
                                        partialEvents += ev.partialEventCount
                                        commitEvents += ev.commitEventCount
                                        replaceEvents += ev.replaceEventCount
                                        eouEvents += ev.eouEventCount
                                        if (ev.rawSnippet.isNotBlank()) lastRawSnippet = ev.rawSnippet
                                        if (!ev.replacementText.isNullOrBlank()) {
                                            committedBuilder.clear()
                                            committedBuilder.append(ev.replacementText)
                                            committedTimings.clear()
                                            committedTimings.addAll(ev.replacedWords)
                                        } else if (!ev.committedWordsText.isNullOrBlank()) {
                                            if (committedBuilder.isNotEmpty()) committedBuilder.append(' ')
                                            committedBuilder.append(ev.committedWordsText)
                                            committedTimings.addAll(ev.committedWords)
                                        }
                                    }
                                }
                            }

                            if (sessionStarted) {
                                val sendBuf = floatBuf.copyOf(readCount)
                                val appliedGain = gate.agc.process(
                                    samples = sendBuf,
                                    count = readCount,
                                    frameRms = stats.rms,
                                    noiseFloorRms = gateDecision.noiseFloorRms,
                                    isSpeechLike = gateDecision.isSpeechFrame,
                                    snrDb = gateDecision.snrDb,
                                    calibratedGainHint = if (calibration.isCalibrated) calibration.recommendedGain else null
                                )
                                val events = engine.pushAudioSamples(sendBuf, readCount)
                                partialEvents += events.partialEventCount
                                commitEvents += events.commitEventCount
                                replaceEvents += events.replaceEventCount
                                eouEvents += events.eouEventCount
                                if (events.rawSnippet.isNotBlank()) lastRawSnippet = events.rawSnippet

                                if (!events.replacementText.isNullOrBlank()) {
                                    committedBuilder.clear()
                                    committedBuilder.append(events.replacementText)
                                    committedTimings.clear()
                                    committedTimings.addAll(events.replacedWords)
                                } else if (!events.committedWordsText.isNullOrBlank()) {
                                    if (committedBuilder.isNotEmpty()) committedBuilder.append(' ')
                                    committedBuilder.append(events.committedWordsText)
                                    committedTimings.addAll(events.committedWords)
                                }

                                val displayPartial = when {
                                    !events.partialText.isNullOrBlank() ->
                                        listOf(committedBuilder.toString().trim(), events.partialText)
                                            .filter { it.isNotEmpty() }.joinToString(" ")
                                    committedBuilder.isNotEmpty() -> committedBuilder.toString().trim()
                                    else -> ""
                                }

                                _state.update { current ->
                                    val visualLevel = (stats.level * 1.35f).coerceIn(0.08f, 1f)
                                    val nextBars = current.waveformBars.drop(1) + visualLevel
                                    current.copy(
                                        level = visualLevel,
                                        currentRms = stats.rms,
                                        currentPeak = stats.peak,
                                        currentDbfs = stats.dbfs,
                                        currentVadScore = stats.vadScore,
                                        noiseFloorRms = gateDecision.noiseFloorRms,
                                        noiseFloorDbfs = gateDecision.noiseFloorDbfs,
                                        currentSnrDb = gateDecision.snrDb,
                                        currentGain = appliedGain,
                                        distanceHintBn = gateDecision.distanceHintBn,
                                        gateState = gateDecision.state,
                                        consecutiveSpeechFrames = gateDecision.consecutiveSpeechFrames,
                                        validSpeechDurationMs = gateDecision.validSpeechDurationMs,
                                        speechFrames = vad.getSpeechFrameCount(),
                                        totalFrames = vad.getTotalFrameCount(),
                                        partialEventCount = partialEvents,
                                        commitEventCount = commitEvents,
                                        waveformBars = nextBars,
                                        statusTextBn = if (gateDecision.isSpeechFrame) "কথা পাচ্ছি" else "শুনছি…",
                                        partialText = if (usedPartialStreaming) displayPartial else ""
                                    )
                                }
                            }
                        }

                        if (!gateDecision.isGateOpen) {
                            _state.update { current ->
                                val visualLevel = (stats.level * 1.35f).coerceIn(0.08f, 1f)
                                val nextBars = current.waveformBars.drop(1) + visualLevel
                                current.copy(
                                    level = visualLevel,
                                    currentRms = stats.rms,
                                    currentPeak = stats.peak,
                                    currentDbfs = stats.dbfs,
                                    currentVadScore = stats.vadScore,
                                    noiseFloorRms = gateDecision.noiseFloorRms,
                                    noiseFloorDbfs = gateDecision.noiseFloorDbfs,
                                    currentSnrDb = gateDecision.snrDb,
                                    currentGain = gateDecision.appliedGain,
                                    distanceHintBn = gateDecision.distanceHintBn,
                                    gateState = gateDecision.state,
                                    consecutiveSpeechFrames = gateDecision.consecutiveSpeechFrames,
                                    validSpeechDurationMs = gateDecision.validSpeechDurationMs,
                                    speechFrames = vad.getSpeechFrameCount(),
                                    totalFrames = vad.getTotalFrameCount(),
                                    waveformBars = nextBars,
                                    statusTextBn = gateDecision.distanceHintBn
                                )
                            }
                        }

                        if (gateDecision.shouldEndpointStop) {
                            endpointRejectReason = gateDecision.stopReason
                            break
                        }
                    } else if (readCount < 0) {
                        readErrors++
                        lastReadErr = readCount
                        if (readCount == AudioRecord.ERROR_INVALID_OPERATION ||
                            readCount == AudioRecord.ERROR_BAD_VALUE ||
                            readCount == AudioRecord.ERROR_DEAD_OBJECT
                        ) {
                            break
                        }
                    }
                }

                recordingDurationMs = (System.currentTimeMillis() - startWallMs).coerceAtLeast(1L)

                // 3. If speech gate NEVER opened, DO NOT call TinyASR finish — commit nothing!
                if (!sessionStarted) {
                    val reason = endpointRejectReason ?: gate.evaluatePreCommit().takeIf { it != SpeechRejectReason.NONE }
                        ?: SpeechRejectReason.NO_SPEECH
                    failWithMetrics(
                        DictationError.RejectedNoise(reason, "Speech gate never opened (valid=${gate.getValidSpeechMs()}ms, snr=${String.format("%.1f", gate.getOverallSnrDb())}dB)"),
                        makeMetrics(rejectReason = reason)
                    )
                    return@launch
                }

                _state.update {
                    it.copy(
                        isRecording = false,
                        isProcessing = true,
                        gateState = SpeechGateState.FINISHING,
                        elapsedMs = recordingDurationMs,
                        statusTextBn = "প্রক্রিয়াকরণ হচ্ছে..."
                    )
                }

                // 4. Finish TinyASR session and ALWAYS free it cleanly
                val recStartNs = System.nanoTime()
                val finishResult = engine.finishSession()
                recognitionTimeMs = ((System.nanoTime() - recStartNs) / 1_000_000L).coerceAtLeast(1L)

                if (finishResult.isFailure) {
                    val err = (finishResult.exceptionOrNull() as? TinyAsrEngine.EngineException)?.error
                        ?: DictationError.RecognitionFailed("Decode failed")
                    failWithMetrics(err, makeMetrics(rejectReason = SpeechRejectReason.NO_SPEECH))
                    return@launch
                }

                val finishEvents = finishResult.getOrDefault(ParsedAsrEvents())
                partialEvents += finishEvents.partialEventCount
                commitEvents += finishEvents.commitEventCount
                replaceEvents += finishEvents.replaceEventCount
                eouEvents += finishEvents.eouEventCount
                if (finishEvents.rawSnippet.isNotBlank()) finishRawSnippet = finishEvents.rawSnippet

                val allTimings = when {
                    finishEvents.replacedWords.isNotEmpty() -> finishEvents.replacedWords
                    else -> committedTimings + finishEvents.committedWords
                }

                val candidateTranscript = when {
                    !finishEvents.replacementText.isNullOrBlank() -> finishEvents.replacementText
                    else -> buildString {
                        append(committedBuilder.toString().trim())
                        val tail = finishEvents.committedWordsText.orEmpty().ifBlank { finishEvents.partialText.orEmpty() }
                        if (tail.isNotBlank()) {
                            if (isNotEmpty()) append(' ')
                            append(tail.trim())
                        }
                    }.trim()
                }

                if (candidateTranscript.isBlank()) {
                    val preReason = gate.evaluatePreCommit()
                    val err = if (preReason != SpeechRejectReason.NONE) {
                        DictationError.RejectedNoise(preReason, "Empty transcript from weak audio")
                    } else {
                        DictationError.NoTranscriptWithAudio(vad.getPeak(), vad.getLastDbfs())
                    }
                    failWithMetrics(err, makeMetrics(rejectReason = preReason))
                    return@launch
                }

                // 5. Post-ASR hallucination filter — stops "তাই।" / "তুমি" from noise/short bursts!
                when (val decision = gate.evaluatePostAsr(candidateTranscript, partialEvents, allTimings)) {
                    is CommitDecision.Reject -> {
                        failWithMetrics(
                            DictationError.RejectedNoise(decision.reason, decision.detail),
                            makeMetrics(
                                rejectReason = decision.reason,
                                rejectedCandidate = candidateTranscript
                            )
                        )
                        return@launch
                    }

                    CommitDecision.Accept -> {
                        if (!commitEmitted.compareAndSet(false, true)) return@launch
                        val metrics = makeMetrics(finalTranscript = candidateTranscript, rejectReason = SpeechRejectReason.NONE)
                        _state.update {
                            it.copy(
                                isRecording = false,
                                isLoadingModel = false,
                                isProcessing = false,
                                showSuccessFlash = true,
                                gateState = SpeechGateState.FINISHING,
                                elapsedMs = recordingDurationMs,
                                level = 0f,
                                partialText = "",
                                statusTextBn = "সম্পন্ন",
                                lastError = null,
                                lastMetrics = metrics
                            )
                        }
                        onFinalTranscript(candidateTranscript, metrics)

                        scope.launch(Dispatchers.Default) {
                            delay(1200L)
                            _state.update { s ->
                                if (!s.isRecording && !s.isProcessing) s.copy(showSuccessFlash = false, statusTextBn = "") else s
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
                if (sessionStarted) {
                    runCatching { engine.finishSession() }
                }
            } catch (_: SecurityException) {
                failWithMetrics(DictationError.MicPermissionDenied, makeMetrics(rejectReason = SpeechRejectReason.NO_SPEECH))
            } catch (_: OutOfMemoryError) {
                failWithMetrics(DictationError.LowMemory, makeMetrics(rejectReason = SpeechRejectReason.NO_SPEECH))
            } catch (t: Throwable) {
                failWithMetrics(
                    DictationError.RecognitionFailed(t.message ?: "Unknown capture error"),
                    makeMetrics(rejectReason = SpeechRejectReason.NO_SPEECH)
                )
            } finally {
                timerJob?.cancel()
                releaseAudioEffects()
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openBestAudioRecord(
        preference: AudioSourcePreference,
        bufferSizeBytes: Int
    ): Triple<AudioRecord, String, Boolean>? {
        return when (preference) {
            AudioSourcePreference.MIC -> {
                tryOpenAndStart(MediaRecorder.AudioSource.MIC, bufferSizeBytes)
                    ?.let { Triple(it, "MIC", false) }
            }
            AudioSourcePreference.VOICE_RECOGNITION -> {
                tryOpenAndStart(MediaRecorder.AudioSource.VOICE_RECOGNITION, bufferSizeBytes)
                    ?.let { Triple(it, "VOICE_RECOGNITION", false) }
            }
            AudioSourcePreference.AUTO -> {
                tryOpenAndStart(MediaRecorder.AudioSource.VOICE_RECOGNITION, bufferSizeBytes)
                    ?.let { return Triple(it, "VOICE_RECOGNITION", false) }
                tryOpenAndStart(MediaRecorder.AudioSource.MIC, bufferSizeBytes)
                    ?.let { Triple(it, "MIC", true) }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun tryOpenAndStart(source: Int, bufferSizeBytes: Int): AudioRecord? {
        return runCatching {
            val rec = AudioRecord(
                source,
                TinyAsrEngine.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSizeBytes
            )
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                return null
            }
            rec.startRecording()
            if (rec.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                rec.release()
                return null
            }
            rec
        }.getOrNull()
    }

    private fun releaseAudioEffects() {
        runCatching { activeNoiseSuppressor?.release() }
        activeNoiseSuppressor = null
        runCatching { activeEchoCanceler?.release() }
        activeEchoCanceler = null
    }

    private fun configureAudioEffects(audioSessionId: Int, noiseMode: NoiseMode): String {
        releaseAudioEffects()
        val parts = mutableListOf<String>()
        runCatching {
            if (NoiseSuppressor.isAvailable()) {
                val ns = NoiseSuppressor.create(audioSessionId)
                if (ns != null) {
                    ns.enabled = noiseMode.preferHardwareNs
                    activeNoiseSuppressor = ns
                    parts.add(if (ns.enabled) "NS=ON" else "NS=OFF")
                } else {
                    parts.add("NS-avail")
                }
            }
        }
        runCatching {
            if (AcousticEchoCanceler.isAvailable()) {
                val aec = AcousticEchoCanceler.create(audioSessionId)
                if (aec != null) {
                    aec.enabled = noiseMode != NoiseMode.QUIET_ROOM
                    activeEchoCanceler = aec
                    parts.add(if (aec.enabled) "AEC=ON" else "AEC=OFF")
                } else {
                    parts.add("AEC-avail")
                }
            }
        }
        return if (parts.isEmpty()) "none(session=$audioSessionId)" else parts.joinToString(",")
    }

    /**
     * Samples live mic RMS for per-device calibration (silence or normal voice at 30–40 cm).
     * Does NOT invoke TinyASR or save any raw audio!
     */
    @SuppressLint("MissingPermission")
    fun sampleCalibrationRms(
        durationMs: Long,
        sourcePreference: AudioSourcePreference,
        onComplete: (meanRms: Float, peakRms: Float) -> Unit
    ) {
        if (!hasMicPermission()) {
            onComplete(0f, 0f)
            return
        }
        scope.launch(Dispatchers.IO) {
            val minBuffer = AudioRecord.getMinBufferSize(
                TinyAsrEngine.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) {
                onComplete(0f, 0f)
                return@launch
            }
            val bufBytes = (minBuffer * 4).coerceAtLeast(6400)
            val opened = openBestAudioRecord(sourcePreference, bufBytes)
            if (opened == null) {
                onComplete(0f, 0f)
                return@launch
            }
            val rec = opened.first
            val localVad = LocalVadDetector(speechRmsThreshold = 0.008f)
            val shortBuf = ShortArray(800)
            val floatBuf = FloatArray(800)
            val rmsSamples = mutableListOf<Float>()
            var peakRms = 0f
            val endAt = System.currentTimeMillis() + durationMs
            try {
                while (isActive && System.currentTimeMillis() < endAt) {
                    val n = rec.read(shortBuf, 0, shortBuf.size, AudioRecord.READ_BLOCKING)
                    if (n > 0) {
                        localVad.pcm16ToFloat(shortBuf, floatBuf, n)
                        val stats = localVad.analyzeFrame(floatBuf, n)
                        rmsSamples.add(stats.rms)
                        if (stats.rms > peakRms) peakRms = stats.rms
                    }
                }
            } finally {
                runCatching { rec.stop() }
                runCatching { rec.release() }
            }
            val sorted = rmsSamples.sorted()
            val meanRms = if (sorted.isNotEmpty()) {
                // Use 50th percentile for noise stability or 75th percentile for speech
                sorted[(sorted.size * 0.6).toInt().coerceAtMost(sorted.lastIndex)]
            } else 0f
            onComplete(meanRms, peakRms)
        }
    }

    private fun buildMetrics(
        recordingDurationMs: Long,
        finalTranscript: String,
        recognitionTimeMs: Long,
        modelLoadTimeMs: Long,
        memBefore: Float,
        audioSourceUsed: String,
        fellBackToMic: Boolean,
        audioEffectsInfo: String,
        bufferSizeBytes: Int,
        totalSamplesRead: Long,
        totalNonZeroSamples: Long,
        readErrors: Int,
        lastReadErr: Int,
        gate: SpeechGate,
        strictness: VadStrictness,
        sensitivity: SensitivityProfile,
        noiseMode: NoiseMode,
        isCalibrated: Boolean,
        rejectReason: SpeechRejectReason,
        rejectedCandidate: String,
        partialEvents: Int,
        commitEvents: Int,
        replaceEvents: Int,
        eouEvents: Int,
        lastRawSnippet: String,
        finishRawSnippet: String
    ): DictationMetrics {
        val memAfter = engine.getCurrentApproxMemoryMb()
        return DictationMetrics(
            recordingDurationMs = recordingDurationMs,
            finalTranscript = finalTranscript,
            recognitionTimeMs = recognitionTimeMs,
            modelLoadTimeMs = modelLoadTimeMs,
            approxMemoryMb = memAfter.coerceAtLeast(memBefore),
            usedPartialStreaming = engine.modelInfo.value.supportsPartialStreaming,
            audioSourceUsed = audioSourceUsed,
            fellBackToMicSource = fellBackToMic,
            sampleRateHz = TinyAsrEngine.SAMPLE_RATE_HZ,
            bufferSizeBytes = bufferSizeBytes,
            totalSamplesRead = totalSamplesRead,
            nonZeroSamples = totalNonZeroSamples,
            readErrorCount = readErrors,
            lastReadErrorCode = lastReadErr,
            maxRms = vad.getPeakRms(),
            peakAmplitude = vad.getPeak(),
            lastDbfs = vad.getLastDbfs(),
            vadScore = vad.getLastVadScore(),
            speechFrames = vad.getSpeechFrameCount(),
            totalFrames = vad.getTotalFrameCount(),
            noiseFloorRms = gate.getNoiseFloorRms(),
            noiseFloorDbfs = gate.getNoiseFloorDbfs(),
            speechRms = gate.getMeanSpeechRms(),
            speechDbfs = gate.getSpeechDbfs(),
            snrDb = gate.getOverallSnrDb(),
            appliedGain = gate.getAppliedGain(),
            noiseMode = noiseMode,
            sensitivityProfile = sensitivity,
            isCalibrated = isCalibrated,
            distanceHintBn = gate.getDistanceHintBn(),
            gateState = gate.state,
            vadThreshold = strictness.minStartVadScore,
            consecutiveSpeechFrames = gate.getMaxConsecutiveSpeechFrames(),
            validSpeechDurationMs = gate.getValidSpeechMs(),
            speechRatio = gate.getSpeechRatio(),
            rejectReason = rejectReason,
            rejectedCandidateText = rejectedCandidate,
            audioEffectsInfo = audioEffectsInfo,
            partialEventCount = partialEvents,
            commitEventCount = commitEvents,
            replaceEventCount = replaceEvents,
            eouEventCount = eouEvents,
            lastRawEventSnippet = lastRawSnippet,
            finishRawEventSnippet = finishRawSnippet
        )
    }

    fun stopDictation() {
        stopRequested = true
    }

    fun cancelDictation() {
        stopRequested = true
        timerJob?.cancel()
        captureJob?.cancel()
        _state.update {
            it.copy(
                isRecording = false,
                isLoadingModel = false,
                isProcessing = false,
                level = 0f,
                partialText = "",
                statusTextBn = ""
            )
        }
    }

    private fun failWithMetrics(error: DictationError, metrics: DictationMetrics) {
        timerJob?.cancel()
        _state.update {
            it.copy(
                isRecording = false,
                isLoadingModel = false,
                isProcessing = false,
                showSuccessFlash = false,
                elapsedMs = metrics.recordingDurationMs,
                level = 0f,
                partialText = "",
                statusTextBn = error.shortBn,
                lastError = error,
                lastMetrics = metrics
            )
        }
    }
}
