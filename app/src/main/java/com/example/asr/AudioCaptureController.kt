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
    val isProcessing: Boolean = false,
    val elapsedMs: Long = 0L,
    val level: Float = 0f,
    val waveformBars: List<Float> = List(20) { 0.08f },
    val partialText: String = "",
    val statusTextBn: String = "",
    val lastError: DictationError? = null,
    val lastMetrics: DictationMetrics = DictationMetrics()
)

/**
 * Captures real microphone audio via Android AudioRecord at 16 kHz, mono, PCM 16-bit,
 * converts it to normalized float samples [-1.0, 1.0] as required by TinyASR,
 * and drives real-time local VAD waveform meters.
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
        _state.update { it.copy(lastError = null) }
    }

    fun setPasswordDisabledError() {
        _state.update {
            it.copy(
                isRecording = false,
                isProcessing = false,
                lastError = DictationError.PasswordFieldDisabled
            )
        }
    }

    /**
     * Starts real AudioRecord capture and streams frames to TinyAsrEngine when native
     * library & model are installed. If missing, honestly reports the exact missing error
     * without ever generating fake transcripts.
     */
    @SuppressLint("MissingPermission")
    fun startDictation(onFinalTranscript: (String, DictationMetrics) -> Unit) {
        if (_state.value.isRecording || _state.value.isProcessing) return

        if (!hasMicPermission()) {
            _state.update { it.copy(lastError = DictationError.MicPermissionDenied) }
            return
        }

        // Refresh model/native state honestly before capturing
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
        val startWallMs = System.currentTimeMillis()

        _state.update {
            it.copy(
                isRecording = true,
                isProcessing = false,
                elapsedMs = 0L,
                level = 0f,
                waveformBars = List(20) { 0.08f },
                partialText = "",
                statusTextBn = "শুনছি...",
                lastError = null
            )
        }

        timerJob = scope.launch(Dispatchers.Default) {
            while (isActive && _state.value.isRecording) {
                delay(100L)
                _state.update { it.copy(elapsedMs = System.currentTimeMillis() - startWallMs) }
            }
        }

        captureJob = scope.launch(Dispatchers.IO) {
            var recorder: AudioRecord? = null
            var modelLoadTimeMs = 0L
            try {
                // Lazy-load TinyASR Bengali model
                val loadResult = engine.ensureModelsLoaded()
                if (loadResult.isFailure) {
                    val err = (loadResult.exceptionOrNull() as? TinyAsrEngine.EngineException)?.error
                        ?: DictationError.ModelCorrupt
                    failWithError(err)
                    return@launch
                }
                modelLoadTimeMs = loadResult.getOrDefault(0L)

                val sessionResult = engine.startSession("bn")
                if (sessionResult.isFailure) {
                    val err = (sessionResult.exceptionOrNull() as? TinyAsrEngine.EngineException)?.error
                        ?: DictationError.RecognitionFailed("Session start failed")
                    failWithError(err)
                    return@launch
                }

                val minBuffer = AudioRecord.getMinBufferSize(
                    TinyAsrEngine.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuffer <= 0) {
                    failWithError(DictationError.MicBusy)
                    return@launch
                }

                val bufferSizeBytes = (minBuffer * 2).coerceAtLeast(3200)
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    TinyAsrEngine.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSizeBytes
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    failWithError(DictationError.MicBusy)
                    return@launch
                }

                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    failWithError(DictationError.MicBusy)
                    return@launch
                }

                val shortBuf = ShortArray(1600) // 100ms chunks at 16kHz mono
                val floatBuf = FloatArray(1600)
                val committedBuilder = StringBuilder()
                val usedPartialStreaming = engine.modelInfo.value.supportsPartialStreaming

                while (isActive && !stopRequested) {
                    val readCount = recorder.read(shortBuf, 0, shortBuf.size)
                    if (readCount > 0) {
                        for (i in 0 until readCount) {
                            floatBuf[i] = shortBuf[i] / 32768.0f
                        }
                        val level = vad.processFrame(floatBuf, readCount)
                        val (partial, committed) = engine.pushAudioSamples(floatBuf, readCount)
                        if (!committed.isNullOrBlank()) {
                            if (committedBuilder.isNotEmpty()) committedBuilder.append(' ')
                            committedBuilder.append(committed.trim())
                        }
                        val displayPartial = when {
                            usedPartialStreaming && !partial.isNullOrBlank() ->
                                (committedBuilder.toString() + " " + partial).trim()
                            usedPartialStreaming && committedBuilder.isNotEmpty() ->
                                committedBuilder.toString()
                            else -> ""
                        }
                        _state.update { current ->
                            val nextBars = current.waveformBars.drop(1) + level.coerceAtLeast(0.08f)
                            current.copy(
                                level = level,
                                waveformBars = nextBars,
                                partialText = displayPartial
                            )
                        }
                    } else if (readCount == AudioRecord.ERROR_INVALID_OPERATION ||
                        readCount == AudioRecord.ERROR_BAD_VALUE
                    ) {
                        failWithError(DictationError.MicBusy)
                        return@launch
                    }
                }

                val durationMs = (System.currentTimeMillis() - startWallMs).coerceAtLeast(0L)
                _state.update { it.copy(isRecording = false, isProcessing = true, statusTextBn = "প্রক্রিয়াকরণ হচ্ছে...") }

                if (!vad.hasDetectedSpeech()) {
                    engine.finishSession()
                    failWithError(DictationError.EmptySpeech)
                    return@launch
                }

                val recStartNs = System.nanoTime()
                val finishResult = engine.finishSession()
                val recTimeMs = ((System.nanoTime() - recStartNs) / 1_000_000L).coerceAtLeast(1L)
                val memAfter = engine.getCurrentApproxMemoryMb()

                if (finishResult.isFailure) {
                    val err = (finishResult.exceptionOrNull() as? TinyAsrEngine.EngineException)?.error
                        ?: DictationError.RecognitionFailed("Decode failed")
                    failWithError(err)
                    return@launch
                }

                val tail = finishResult.getOrDefault("").trim()
                val finalTranscript = buildString {
                    append(committedBuilder.toString().trim())
                    if (tail.isNotEmpty()) {
                        if (isNotEmpty()) append(' ')
                        append(tail)
                    }
                }.trim()

                if (finalTranscript.isEmpty()) {
                    failWithError(DictationError.EmptySpeech)
                    return@launch
                }

                val metrics = DictationMetrics(
                    recordingDurationMs = durationMs,
                    finalTranscript = finalTranscript,
                    recognitionTimeMs = recTimeMs,
                    modelLoadTimeMs = modelLoadTimeMs,
                    approxMemoryMb = (memAfter - memBefore).coerceAtLeast(memAfter),
                    usedPartialStreaming = usedPartialStreaming
                )
                _state.update {
                    it.copy(
                        isRecording = false,
                        isProcessing = false,
                        elapsedMs = durationMs,
                        level = 0f,
                        partialText = "",
                        statusTextBn = "",
                        lastError = null,
                        lastMetrics = metrics
                    )
                }
                onFinalTranscript(finalTranscript, metrics)
            } catch (_: CancellationException) {
                // Clean cancellation
            } catch (_: SecurityException) {
                failWithError(DictationError.MicPermissionDenied)
            } catch (_: OutOfMemoryError) {
                failWithError(DictationError.LowMemory)
            } catch (t: Throwable) {
                failWithError(DictationError.RecognitionFailed(t.message ?: "Unknown capture error"))
            } finally {
                timerJob?.cancel()
                runCatching {
                    recorder?.stop()
                }
                runCatching {
                    recorder?.release()
                }
            }
        }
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
                isProcessing = false,
                level = 0f,
                partialText = "",
                statusTextBn = ""
            )
        }
    }

    private fun failWithError(error: DictationError) {
        timerJob?.cancel()
        _state.update {
            it.copy(
                isRecording = false,
                isProcessing = false,
                level = 0f,
                partialText = "",
                statusTextBn = error.shortBn,
                lastError = error
            )
        }
    }
}
