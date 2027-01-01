package com.example.asr

enum class ModelState {
    READY_LOADED,
    BUNDLED_NOT_LOADED,
    MODEL_FILE_MISSING,
    NATIVE_LIBRARY_MISSING,
    MODEL_CORRUPT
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
    val isModelLoadedInMemory: Boolean = false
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
        "বাংলা মডেল পাওয়া যায়নি",
        "TinyASR native library (libtinyasr_jni.so) is not packaged in this APK build. Build with GitHub Actions (-PwithTinyAsrNative=true) to enable real offline recognition."
    )

    data object ModelCorrupt : DictationError(
        "মডেল ফাইল নষ্ট",
        "The TinyASR model file failed header/integrity verification."
    )

    data object EmptySpeech : DictationError(
        "কোনো কথা শোনা যায়নি",
        "No voice activity detected in the recording."
    )

    data class RecognitionFailed(val reason: String) : DictationError(
        "কথা বোঝা যায়নি, আবার চেষ্টা করুন",
        reason
    )

    data object MicBusy : DictationError(
        "অন্য অ্যাপ মাইক্রোফোন ব্যবহার করছে",
        "AudioRecord could not start because another app may be using the microphone."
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
    val usedPartialStreaming: Boolean = false
)

sealed class ModelImportResult {
    data class Success(val fileName: String, val bytesCopied: Long) : ModelImportResult()
    data class Error(val messageBn: String, val detailEn: String) : ModelImportResult()
}
