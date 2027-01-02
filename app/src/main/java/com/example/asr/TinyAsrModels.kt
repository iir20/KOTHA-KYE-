package com.example.asr

import android.os.Build

enum class ModelState {
    READY_LOADED,
    BUNDLED_NOT_LOADED,
    MODEL_FILE_MISSING,
    NATIVE_LIBRARY_MISSING,
    MODEL_CORRUPT
}

enum class AudioSourcePreference(val displayBn: String, val displayEn: String) {
    AUTO("স্বয়ংক্রিয়", "Auto (VOICE_REC → MIC)"),
    VOICE_RECOGNITION("ভয়েস রিকগনিশন", "VOICE_RECOGNITION"),
    MIC("মাইক্রোফোন (MIC)", "MIC + noise gate")
}

data class TinyAsrModelInfo(
    val languageCode: String = "bn",
    val expectedModelFileName: String = "bn.tzf.gz",
    val expectedVadFileName: String = "silero_vad.onnx",
    val expectedApproxBytes: Long = 35_830_000L, // ~34.17 MiB official TinyASR bn pack
    val license: String = "Apache 2.0 (Silero VAD: MIT)",
    val trainingDataAttribution: String = "YODAS v3 (ESPnet, CC BY 3.0)",
    val benchmarkFleursWer: String = "14.45% WER / 4.60% CER",
    val benchmarkCv17Wer: String = "9.86% WER / 2.60% CER",
    val sourceRepo: String = "github.com/dkaraush/tinyasr",
    val modelRepo: String = "huggingface.co/TelegramMessenger/TinyASR",
    val state: ModelState = ModelState.NATIVE_LIBRARY_MISSING,
    val modelFilePath: String? = null,
    val vadFilePath: String? = null,
    val actualModelBytes: Long = 0L,
    val actualVadBytes: Long = 0L,
    val nativeLibraryLoaded: Boolean = false,
    val nativeLibraryVersion: String? = null,
    val nativeError: String? = null,
    val supportsPartialStreaming: Boolean = false,
    val isModelLoadedInMemory: Boolean = false,
    val lastLoadTimeMs: Long = 0L
) {
    val sizeDisplayMb: String
        get() {
            val bytes = if (actualModelBytes > 0L) actualModelBytes else expectedApproxBytes
            return String.format("%.2f MiB", bytes / (1024.0 * 1024.0))
        }

    val statusLabelBn: String
        get() = when (state) {
            ModelState.READY_LOADED -> "মডেল লোড আছে ও প্রস্তুত"
            ModelState.BUNDLED_NOT_LOADED -> "মডেল আছে (কথা বলার সময় লোড হবে)"
            ModelState.MODEL_FILE_MISSING -> "বাংলা মডেল ফাইল পাওয়া যায়নি"
            ModelState.NATIVE_LIBRARY_MISSING -> "TinyASR নেটিভ ইঞ্জিন (.so) বিল্ডে নেই"
            ModelState.MODEL_CORRUPT -> "মডেল ফাইল নষ্ট বা অসম্পূর্ণ"
        }

    val statusLabelEn: String
        get() = when (state) {
            ModelState.READY_LOADED -> "Loaded in RAM and ready for offline dictation"
            ModelState.BUNDLED_NOT_LOADED -> "Model pack present (lazy-loaded on mic tap)"
            ModelState.MODEL_FILE_MISSING -> "Model pack missing — import bn.tzf.gz or build via CI"
            ModelState.NATIVE_LIBRARY_MISSING -> "Native TinyASR library missing — build via GitHub Actions"
            ModelState.MODEL_CORRUPT -> "Model file appears corrupted or truncated"
        }
}

sealed class DictationError(val shortBn: String, val detailEn: String) {
    data object MicPermissionDenied : DictationError(
        "মাইক্রোফোন অনুমতি নেই",
        "Microphone permission is required for offline dictation."
    )

    data object ModelMissing : DictationError(
        "বাংলা মডেল পাওয়া যায়নি",
        "TinyASR Bengali model (bn.tzf.gz) is not installed on this device."
    )

    data object NativeLibraryMissing : DictationError(
        "TinyASR ইঞ্জিন নেই",
        "TinyASR native library (libtinyasr_jni.so) is not packaged in this APK build."
    )

    data object ModelCorrupt : DictationError(
        "মডেল ফাইল নষ্ট",
        "The TinyASR model file failed header/integrity verification."
    )

    data object EmptySpeech : DictationError(
        "কোনো কথা শোনা যায়নি",
        "Speech gate did not detect clear speech above room noise."
    )

    data class NoTranscriptWithAudio(val peak: Float, val dbfs: Float) : DictationError(
        "শব্দ শোনা গেছে, কিন্তু টেক্সট আসেনি",
        String.format("Audio captured (peak=%.3f, %.1f dBFS) but TinyASR returned empty text.", peak, dbfs)
    )

    data class RejectedNoise(val reason: SpeechRejectReason, val detail: String) : DictationError(
        "কোনো কথা শোনা যায়নি",
        "Rejected as noise ($reason): $detail"
    )

    data class RecognitionFailed(val reason: String) : DictationError(
        "কথা বোঝা যায়নি, আবার চেষ্টা করুন",
        reason
    )

    data object MicBusy : DictationError(
        "অন্য অ্যাপ মাইক্রোফোন ব্যবহার করছে",
        "AudioRecord could not start with VOICE_RECOGNITION or MIC source."
    )

    data object LowMemory : DictationError(
        "ফোনে মেমোরি কম আছে",
        "Not enough free memory to load the TinyASR Bengali model."
    )

    data object PasswordFieldDisabled : DictationError(
        "পাসওয়ার্ড ঘরে ভয়েস বন্ধ",
        "Voice dictation is disabled in password fields for privacy."
    )
}

data class DictationMetrics(
    val recordingDurationMs: Long = 0L,
    val finalTranscript: String = "",
    val recognitionTimeMs: Long = 0L,
    val modelLoadTimeMs: Long = 0L,
    val approxMemoryMb: Float = 0f,
    val usedPartialStreaming: Boolean = false,
    val audioSourceUsed: String = "—",
    val fellBackToMicSource: Boolean = false,
    val sampleRateHz: Int = 16_000,
    val bufferSizeBytes: Int = 0,
    val totalSamplesRead: Long = 0L,
    val nonZeroSamples: Long = 0L,
    val readErrorCount: Int = 0,
    val lastReadErrorCode: Int = 0,
    val maxRms: Float = 0f,
    val peakAmplitude: Float = 0f,
    val lastDbfs: Float = -96f,
    val vadScore: Float = 0f,
    val speechFrames: Int = 0,
    val totalFrames: Int = 0,
    val noiseFloorRms: Float = 0f,
    val noiseFloorDbfs: Float = -96f,
    val speechRms: Float = 0f,
    val speechDbfs: Float = -96f,
    val snrDb: Float = 0f,
    val appliedGain: Float = 1.0f,
    val noiseMode: NoiseMode = NoiseMode.QUIET_ROOM,
    val sensitivityProfile: SensitivityProfile = SensitivityProfile.NORMAL,
    val isCalibrated: Boolean = false,
    val distanceHintBn: String = "",
    val gateState: SpeechGateState = SpeechGateState.LISTENING,
    val vadThreshold: Float = 0.36f,
    val consecutiveSpeechFrames: Int = 0,
    val validSpeechDurationMs: Long = 0L,
    val speechRatio: Float = 0f,
    val rejectReason: SpeechRejectReason = SpeechRejectReason.NONE,
    val rejectedCandidateText: String = "",
    val audioEffectsInfo: String = "none",
    val partialEventCount: Int = 0,
    val commitEventCount: Int = 0,
    val replaceEventCount: Int = 0,
    val eouEventCount: Int = 0,
    val lastRawEventSnippet: String = "",
    val finishRawEventSnippet: String = "",
    val keyCommitLatencyUs: Long = 0L,
    val suggestionLatencyMs: Long = 0L
) {
    /**
     * Generates a privacy-safe copyable diagnostic report with ZERO raw audio data.
     */
    fun toDiagnosticReport(modelInfo: TinyAsrModelInfo, lastError: DictationError?): String = buildString {
        appendLine("KothaKey Voice Diagnostics (NO raw audio)")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
        appendLine("Model State: ${modelInfo.state} | Loaded: ${modelInfo.isModelLoadedInMemory}")
        appendLine("Native Lib: ${modelInfo.nativeLibraryLoaded} | Version: ${modelInfo.nativeLibraryVersion ?: "none"}")
        if (!modelInfo.nativeError.isNullOrBlank()) appendLine("Native Error: ${modelInfo.nativeError}")
        appendLine("Model File: ${modelInfo.modelFilePath ?: "missing"} (${modelInfo.actualModelBytes} B)")
        appendLine("VAD File: ${modelInfo.vadFilePath ?: "none"} (${modelInfo.actualVadBytes} B)")
        appendLine("Audio Source: $audioSourceUsed (fallbackToMic=$fellBackToMicSource, effects=$audioEffectsInfo)")
        appendLine("Voice Profile: sensitivity=$sensitivityProfile noiseMode=$noiseMode calibrated=$isCalibrated")
        appendLine("Format: ${sampleRateHz} Hz, MONO, PCM_16BIT, buffer=${bufferSizeBytes} B")
        appendLine("Samples Read: $totalSamplesRead (nonZero=$nonZeroSamples, readErrors=$readErrorCount, lastErr=$lastReadErrorCode)")
        appendLine(String.format("Signal: maxRMS=%.4f peak=%.4f lastDb=%.1f dBFS vadScore=%.2f (thresh=%.2f) gain=%.2fx", maxRms, peakAmplitude, lastDbfs, vadScore, vadThreshold, appliedGain))
        appendLine(String.format("Noise Floor: %.4f RMS (%.1f dBFS) | Speech: %.4f RMS (%.1f dBFS) | SNR: %.1f dB", noiseFloorRms, noiseFloorDbfs, speechRms, speechDbfs, snrDb))
        appendLine(String.format("Speech Gate: state=%s valid=%dms ratio=%.2f consec=%d frames=%d/%d", gateState, validSpeechDurationMs, speechRatio, consecutiveSpeechFrames, speechFrames, totalFrames))
        appendLine("Reject Reason: $rejectReason" + if (rejectedCandidateText.isNotBlank()) " (discarded len=${rejectedCandidateText.length})" else "")
        appendLine("Timings: duration=${recordingDurationMs}ms load=${modelLoadTimeMs}ms rec=${recognitionTimeMs}ms mem=${String.format("%.1f", approxMemoryMb)}MB")
        appendLine("Typing Latency: keyCommit=${keyCommitLatencyUs}us suggestion=${suggestionLatencyMs}ms")
        appendLine("TinyASR Events: partial=$partialEventCount commit=$commitEventCount replace=$replaceEventCount eou=$eouEventCount")
        if (lastRawEventSnippet.isNotBlank()) appendLine("Last Push JSON: $lastRawEventSnippet")
        if (finishRawEventSnippet.isNotBlank()) appendLine("Finish JSON: $finishRawEventSnippet")
        if (finalTranscript.isNotBlank()) appendLine("Transcript Len: ${finalTranscript.length} chars")
        if (lastError != null) appendLine("Last Error: ${lastError::class.simpleName} - ${lastError.detailEn}")
    }
}

sealed class ModelImportResult {
    data class Success(val fileName: String, val bytesCopied: Long) : ModelImportResult()
    data class Error(val messageBn: String, val detailEn: String) : ModelImportResult()
}
