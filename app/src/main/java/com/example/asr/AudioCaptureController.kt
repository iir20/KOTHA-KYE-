package com.example.asr

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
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
 * Key reliability fixes:
 * - Tries VOICE_RECOGNITION first, automatically falls back to MIC if init/start fails
 *   OR if the first ~600ms of reads are dead zero samples (common on some Snapdragon HALs).
 * - Uses official TinyASR JSON array event parsing (commit/replace/partial/eou).
 * - NEVER hard-discards audio if local VAD misses speech — always finishes TinyASR session.
 * - Always records real metrics (duration, load ms, rec ms, memory, RMS, peak, dBFS, events).
 */
class AudioCaptureController(
    private val context: Context,
    private val engine: TinyAsrEngine,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(DictationUiState())
    val state: StateFlow<DictationUiState> = _state.asStateFlow()

    private val vad = LocalVadDetector()
    private var captureJob: Job? = null
    private var timerJob: Job? = null

    @Volatile
    private var stopRequested = false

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
    fun startDictation(onFinalTranscript: (String, DictationMetrics) -> Unit) {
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
        vad.reset()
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
            var modelLoadTimeMs = engine.modelInfo.value.lastLoadTimeMs
            var audioSourceUsed = "VOICE_RECOGNITION"
            var fellBackToMic = false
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

            try {
                // 1. Ensure model is loaded & session started BEFORE opening AudioRecord
                val loadResult = engine.ensureModelsLoaded()
                if (loadResult.isFailure) {
                    val err = (loadResult.exceptionOrNull() as? TinyAsrEngine.EngineException)?.error
                        ?: DictationError.ModelCorrupt
                    failWithMetrics(err, buildMetrics(0L, "", 0L, modelLoadTimeMs, memBefore, audioSourceUsed, fellBackToMic, bufferSizeBytes, totalSamplesRead, totalNonZeroSamples, readErrors, lastReadErr, partialEvents, commitEvents, replaceEvents, eouEvents, lastRawSnippet, finishRawSnippet))
                    return@launch
                }
                modelLoadTimeMs = loadResult.getOrDefault(modelLoadTimeMs)

                val sessionResult = engine.startSession("bn")
                if (sessionResult.isFailure) {
                    val err = (sessionResult.exceptionOrNull() as? TinyAsrEngine.EngineException)?.error
                        ?: DictationError.RecognitionFailed("Session start failed")
                    failWithMetrics(err, buildMetrics(0L, "", 0L, modelLoadTimeMs, memBefore, audioSourceUsed, fellBackToMic, bufferSizeBytes, totalSamplesRead, totalNonZeroSamples, readErrors, lastReadErr, partialEvents, commitEvents, replaceEvents, eouEvents, lastRawSnippet, finishRawSnippet))
                    return@launch
                }

                // 2. Initialize AudioRecord: try VOICE_RECOGNITION first, fallback to MIC
                val minBuffer = AudioRecord.getMinBufferSize(
                    TinyAsrEngine.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuffer <= 0) {
                    engine.finishSession()
                    failWithMetrics(DictationError.MicBusy, buildMetrics(0L, "", 0L, modelLoadTimeMs, memBefore, "FAILED", false, minBuffer, 0L, 0L, 1, minBuffer, 0, 0, 0, 0, "", ""))
                    return@launch
                }
                bufferSizeBytes = (minBuffer * 4).coerceAtLeast(6400)

                val opened = openBestAudioRecord(bufferSizeBytes)
                if (opened == null) {
                    engine.finishSession()
                    failWithMetrics(DictationError.MicBusy, buildMetrics(0L, "", 0L, modelLoadTimeMs, memBefore, "UNAVAILABLE", true, bufferSizeBytes, 0L, 0L, 1, AudioRecord.ERROR_INVALID_OPERATION, 0, 0, 0, 0, "", ""))
                    return@launch
                }
                recorder = opened.first
                audioSourceUsed = opened.second
                fellBackToMic = opened.third

                startWallMs = System.currentTimeMillis()
                _state.update {
                    it.copy(
                        isLoadingModel = false,
                        isRecording = true,
                        audioSourceName = audioSourceUsed,
                        statusTextBn = "শুনছি..."
                    )
                }

                timerJob?.cancel()
                timerJob = scope.launch(Dispatchers.Default) {
                    while (isActive && _state.value.isRecording) {
                        delay(100L)
                        _state.update { it.copy(elapsedMs = System.currentTimeMillis() - startWallMs) }
                    }
                }

                val shortBuf = ShortArray(1600) // 100ms chunks at 16 kHz mono
                val floatBuf = FloatArray(1600)
                val committedBuilder = StringBuilder()
                val usedPartialStreaming = engine.modelInfo.value.supportsPartialStreaming
                var deadZeroChunks = 0
                var triedMidStreamFallback = fellBackToMic

                while (isActive && !stopRequested) {
                    val readCount = recorder?.read(shortBuf, 0, shortBuf.size, AudioRecord.READ_BLOCKING) ?: -1
                    if (readCount > 0) {
                        val nonZero = vad.pcm16ToFloat(shortBuf, floatBuf, readCount)
                        totalSamplesRead += readCount
                        totalNonZeroSamples += nonZero

                        // Detect dead-zero VOICE_RECOGNITION HAL bug and seamlessly swap to MIC
                        if (!triedMidStreamFallback && nonZero == 0) {
                            deadZeroChunks++
                            if (deadZeroChunks >= 6) {
                                triedMidStreamFallback = true
                                val fallback = tryOpenAndStart(MediaRecorder.AudioSource.MIC, bufferSizeBytes)
                                if (fallback != null) {
                                    runCatching { recorder?.stop() }
                                    runCatching { recorder?.release() }
                                    recorder = fallback
                                    audioSourceUsed = "MIC"
                                    fellBackToMic = true
                                    _state.update { it.copy(audioSourceName = "MIC") }
                                    continue
                                }
                            }
                        } else if (nonZero > 0) {
                            deadZeroChunks = 0
                        }

                        val stats = vad.analyzeFrame(floatBuf, readCount)
                        val events = engine.pushAudioSamples(floatBuf, readCount)
                        partialEvents += events.partialEventCount
                        commitEvents += events.commitEventCount
                        replaceEvents += events.replaceEventCount
                        eouEvents += events.eouEventCount
                        if (events.rawSnippet.isNotBlank()) lastRawSnippet = events.rawSnippet

                        if (!events.replacementText.isNullOrBlank()) {
                            committedBuilder.clear()
                            committedBuilder.append(events.replacementText)
                        } else if (!events.committedWordsText.isNullOrBlank()) {
                            if (committedBuilder.isNotEmpty()) committedBuilder.append(' ')
                            committedBuilder.append(events.committedWordsText)
                        }

                        val displayPartial = when {
                            !events.partialText.isNullOrBlank() ->
                                listOf(committedBuilder.toString().trim(), events.partialText)
                                    .filter { it.isNotEmpty() }.joinToString(" ")
                            committedBuilder.isNotEmpty() -> committedBuilder.toString().trim()
                            else -> ""
                        }

                        _state.update { current ->
                            val nextBars = current.waveformBars.drop(1) + stats.level.coerceAtLeast(0.08f)
                            current.copy(
                                level = stats.level,
                                currentRms = stats.rms,
                                currentPeak = stats.peak,
                                currentDbfs = stats.dbfs,
                                currentVadScore = stats.vadScore,
                                speechFrames = vad.getSpeechFrameCount(),
                                totalFrames = vad.getTotalFrameCount(),
                                partialEventCount = partialEvents,
                                commitEventCount = commitEvents,
                                waveformBars = nextBars,
                                partialText = if (usedPartialStreaming) displayPartial else ""
                            )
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
                _state.update {
                    it.copy(
                        isRecording = false,
                        isProcessing = true,
                        elapsedMs = recordingDurationMs,
                        statusTextBn = "প্রক্রিয়াকরণ হচ্ছে..."
                    )
                }

                // 3. ALWAYS finish TinyASR session — NEVER hard-discard based on local VAD!
                val recStartNs = System.nanoTime()
                val finishResult = engine.finishSession()
                recognitionTimeMs = ((System.nanoTime() - recStartNs) / 1_000_000L).coerceAtLeast(1L)

                if (finishResult.isFailure) {
                    val err = (finishResult.exceptionOrNull() as? TinyAsrEngine.EngineException)?.error
                        ?: DictationError.RecognitionFailed("Decode failed")
                    val m = buildMetrics(recordingDurationMs, "", recognitionTimeMs, modelLoadTimeMs, memBefore, audioSourceUsed, fellBackToMic, bufferSizeBytes, totalSamplesRead, totalNonZeroSamples, readErrors, lastReadErr, partialEvents, commitEvents, replaceEvents, eouEvents, lastRawSnippet, finishRawSnippet)
                    failWithMetrics(err, m)
                    return@launch
                }

                val finishEvents = finishResult.getOrDefault(ParsedAsrEvents())
                partialEvents += finishEvents.partialEventCount
                commitEvents += finishEvents.commitEventCount
                replaceEvents += finishEvents.replaceEventCount
                eouEvents += finishEvents.eouEventCount
                if (finishEvents.rawSnippet.isNotBlank()) finishRawSnippet = finishEvents.rawSnippet

                val finalTranscript = when {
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

                val metrics = buildMetrics(
                    recordingDurationMs = recordingDurationMs,
                    finalTranscript = finalTranscript,
                    recognitionTimeMs = recognitionTimeMs,
                    modelLoadTimeMs = modelLoadTimeMs,
                    memBefore = memBefore,
                    audioSourceUsed = audioSourceUsed,
                    fellBackToMic = fellBackToMic,
                    bufferSizeBytes = bufferSizeBytes,
                    totalSamplesRead = totalSamplesRead,
                    totalNonZeroSamples = totalNonZeroSamples,
                    readErrors = readErrors,
                    lastReadErr = lastReadErr,
                    partialEvents = partialEvents,
                    commitEvents = commitEvents,
                    replaceEvents = replaceEvents,
                    eouEvents = eouEvents,
                    lastRawSnippet = lastRawSnippet,
                    finishRawSnippet = finishRawSnippet
                )

                if (finalTranscript.isBlank()) {
                    val err = if (totalSamplesRead == 0L || !vad.hasMeaningfulSignal()) {
                        DictationError.EmptySpeech
                    } else {
                        DictationError.NoTranscriptWithAudio(vad.getPeak(), vad.getLastDbfs())
                    }
                    failWithMetrics(err, metrics)
                    return@launch
                }

                _state.update {
                    it.copy(
                        isRecording = false,
                        isLoadingModel = false,
                        isProcessing = false,
                        showSuccessFlash = true,
                        elapsedMs = recordingDurationMs,
                        level = 0f,
                        partialText = "",
                        statusTextBn = "সম্পন্ন",
                        lastError = null,
                        lastMetrics = metrics
                    )
                }
                onFinalTranscript(finalTranscript, metrics)

                // Briefly show green success feedback, then return cleanly to idle
                scope.launch(Dispatchers.Default) {
                    delay(1200L)
                    _state.update { s -> if (!s.isRecording && !s.isProcessing) s.copy(showSuccessFlash = false, statusTextBn = "") else s }
                }
            } catch (_: CancellationException) {
                // Clean cancellation
            } catch (_: SecurityException) {
                failWithMetrics(DictationError.MicPermissionDenied, buildMetrics(recordingDurationMs, "", recognitionTimeMs, modelLoadTimeMs, memBefore, audioSourceUsed, fellBackToMic, bufferSizeBytes, totalSamplesRead, totalNonZeroSamples, readErrors, lastReadErr, partialEvents, commitEvents, replaceEvents, eouEvents, lastRawSnippet, finishRawSnippet))
            } catch (_: OutOfMemoryError) {
                failWithMetrics(DictationError.LowMemory, buildMetrics(recordingDurationMs, "", recognitionTimeMs, modelLoadTimeMs, memBefore, audioSourceUsed, fellBackToMic, bufferSizeBytes, totalSamplesRead, totalNonZeroSamples, readErrors, lastReadErr, partialEvents, commitEvents, replaceEvents, eouEvents, lastRawSnippet, finishRawSnippet))
            } catch (t: Throwable) {
                failWithMetrics(
                    DictationError.RecognitionFailed(t.message ?: "Unknown capture error"),
                    buildMetrics(recordingDurationMs, "", recognitionTimeMs, modelLoadTimeMs, memBefore, audioSourceUsed, fellBackToMic, bufferSizeBytes, totalSamplesRead, totalNonZeroSamples, readErrors, lastReadErr, partialEvents, commitEvents, replaceEvents, eouEvents, lastRawSnippet, finishRawSnippet)
                )
            } finally {
                timerJob?.cancel()
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openBestAudioRecord(bufferSizeBytes: Int): Triple<AudioRecord, String, Boolean>? {
        val voiceRec = tryOpenAndStart(MediaRecorder.AudioSource.VOICE_RECOGNITION, bufferSizeBytes)
        if (voiceRec != null) return Triple(voiceRec, "VOICE_RECOGNITION", false)
        val mic = tryOpenAndStart(MediaRecorder.AudioSource.MIC, bufferSizeBytes)
        if (mic != null) return Triple(mic, "MIC", true)
        return null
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

    private fun buildMetrics(
        recordingDurationMs: Long,
        finalTranscript: String,
        recognitionTimeMs: Long,
        modelLoadTimeMs: Long,
        memBefore: Float,
        audioSourceUsed: String,
        fellBackToMic: Boolean,
        bufferSizeBytes: Int,
        totalSamplesRead: Long,
        totalNonZeroSamples: Long,
        readErrors: Int,
        lastReadErr: Int,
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
