package com.example.asr

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream

/**
 * Honest TinyASR offline engine wrapper.
 * - Uses TinyAsrEventParser for official JSON array events (commit/replace/partial/eou).
 * - Lazy-loads model on first dictation and tracks real load timing.
 * - Never emits fake transcripts and never makes network calls.
 */
class TinyAsrEngine(private val context: Context) {
    private val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
    private val mutex = Mutex()

    @Volatile
    private var modelsHandle: Long = 0L

    @Volatile
    private var sessionHandle: Long = 0L

    @Volatile
    private var lastModelLoadTimeMs: Long = 0L

    private val _modelInfo = MutableStateFlow(inspectModelState())
    val modelInfo: StateFlow<TinyAsrModelInfo> = _modelInfo.asStateFlow()

    fun refreshModelInfo(): TinyAsrModelInfo {
        val info = inspectModelState()
        _modelInfo.value = info
        return info
    }

    private fun inspectModelState(): TinyAsrModelInfo {
        val nativeLoaded = TinyAsrNativeBridge.isNativeLoaded
        val nativeVersion = if (nativeLoaded) {
            runCatching { TinyAsrNativeBridge.nativeGetVersion() }.getOrNull()
        } else null
        val supportsPartial = if (nativeLoaded) {
            runCatching { TinyAsrNativeBridge.nativeSupportsPartialResults() }.getOrDefault(false)
        } else false

        val modelFile = findModelFile()
        val vadFile = findVadFile()

        val state = when {
            modelsHandle != 0L -> ModelState.READY_LOADED
            !nativeLoaded -> ModelState.NATIVE_LIBRARY_MISSING
            modelFile == null -> ModelState.MODEL_FILE_MISSING
            !isLikelyValidModelFile(modelFile) -> ModelState.MODEL_CORRUPT
            else -> ModelState.BUNDLED_NOT_LOADED
        }

        return TinyAsrModelInfo(
            state = state,
            modelFilePath = modelFile?.absolutePath,
            vadFilePath = vadFile?.absolutePath,
            actualModelBytes = modelFile?.length() ?: 0L,
            actualVadBytes = vadFile?.length() ?: 0L,
            nativeLibraryLoaded = nativeLoaded,
            nativeLibraryVersion = nativeVersion,
            nativeError = TinyAsrNativeBridge.loadError,
            supportsPartialStreaming = supportsPartial,
            isModelLoadedInMemory = modelsHandle != 0L,
            lastLoadTimeMs = lastModelLoadTimeMs
        )
    }

    private fun findModelFile(): File? {
        val candidates = listOf(
            File(modelsDir, "bn.tzf"),
            File(modelsDir, "bn.tzf.gz")
        )
        candidates.firstOrNull { it.exists() && it.length() > 0L }?.let { return it }

        val assetCandidates = listOf("models/bn.tzf", "models/bn.tzf.gz")
        for (assetPath in assetCandidates) {
            if (assetExists(assetPath)) {
                return File(modelsDir, assetPath.substringAfterLast('/'))
            }
        }
        return null
    }

    private fun findVadFile(): File? {
        val local = File(modelsDir, "silero_vad.onnx")
        if (local.exists() && local.length() > 0L) return local
        if (assetExists("models/silero_vad.onnx")) return local
        return null
    }

    private fun assetExists(path: String): Boolean = runCatching {
        context.assets.open(path).use { true }
    }.getOrDefault(false)

    private fun isLikelyValidModelFile(file: File): Boolean {
        if (!file.exists()) {
            return assetExists("models/${file.name}")
        }
        if (file.length() < 1024L * 1024L) return false
        if (file.name.endsWith(".gz")) {
            return runCatching {
                FileInputStream(file).use { fis ->
                    val b1 = fis.read()
                    val b2 = fis.read()
                    b1 == 0x1F && b2 == 0x8B
                }
            }.getOrDefault(false)
        }
        return true
    }

    fun hasEnoughMemory(): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return true
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return !info.lowMemory && info.availMem >= 120L * 1024L * 1024L
    }

    fun getCurrentApproxMemoryMb(): Float {
        val runtime = Runtime.getRuntime()
        val usedBytes = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        return usedBytes / (1024f * 1024f)
    }

    suspend fun ensureModelsLoaded(): Result<Long> = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!TinyAsrNativeBridge.isNativeLoaded) {
                refreshModelInfo()
                return@withContext Result.failure(EngineException(DictationError.NativeLibraryMissing))
            }
            if (modelsHandle != 0L) {
                return@withContext Result.success(lastModelLoadTimeMs)
            }
            if (!hasEnoughMemory()) {
                return@withContext Result.failure(EngineException(DictationError.LowMemory))
            }

            val startNs = System.nanoTime()
            try {
                extractAssetIfNeeded("models/bn.tzf.gz", File(modelsDir, "bn.tzf.gz"))
                extractAssetIfNeeded("models/bn.tzf", File(modelsDir, "bn.tzf"))
                extractAssetIfNeeded("models/silero_vad.onnx", File(modelsDir, "silero_vad.onnx"))

                val rawModel = File(modelsDir, "bn.tzf")
                val gzModel = File(modelsDir, "bn.tzf.gz")
                val modelToLoad = when {
                    rawModel.exists() && rawModel.length() > 1024L * 1024L -> rawModel
                    gzModel.exists() && isLikelyValidModelFile(gzModel) -> decompressGzip(gzModel, rawModel)
                    else -> {
                        refreshModelInfo()
                        return@withContext Result.failure(EngineException(DictationError.ModelMissing))
                    }
                }

                val vadFile = File(modelsDir, "silero_vad.onnx")
                val vadPath = if (vadFile.exists() && vadFile.length() > 0L) vadFile.absolutePath else ""

                val handle = TinyAsrNativeBridge.nativeLoadModels(modelToLoad.absolutePath, vadPath)
                if (handle == 0L) {
                    refreshModelInfo()
                    return@withContext Result.failure(EngineException(DictationError.ModelCorrupt))
                }
                modelsHandle = handle
                lastModelLoadTimeMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                refreshModelInfo()
                Result.success(lastModelLoadTimeMs)
            } catch (_: OutOfMemoryError) {
                Result.failure(EngineException(DictationError.LowMemory))
            } catch (e: Exception) {
                Result.failure(EngineException(DictationError.RecognitionFailed(e.message ?: "Model load error")))
            }
        }
    }

    suspend fun startSession(languageCode: String = "bn"): Result<Unit> = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (modelsHandle == 0L) {
                return@withContext Result.failure(EngineException(DictationError.ModelMissing))
            }
            if (sessionHandle != 0L) {
                runCatching { TinyAsrNativeBridge.nativeFreeSession(sessionHandle) }
                sessionHandle = 0L
            }
            val handle = TinyAsrNativeBridge.nativeCreateSession(modelsHandle, languageCode)
            if (handle == 0L) {
                return@withContext Result.failure(
                    EngineException(DictationError.RecognitionFailed("Could not initialize TinyASR session for '$languageCode'"))
                )
            }
            sessionHandle = handle
            Result.success(Unit)
        }
    }

    /**
     * Pushes mono 16 kHz float PCM in [-1f, 1f] to the native TinyASR session.
     * Parses official JSON event arrays via [TinyAsrEventParser].
     */
    fun pushAudioSamples(pcmFloat: FloatArray, sampleCount: Int): ParsedAsrEvents {
        val handle = sessionHandle
        if (handle == 0L || sampleCount <= 0) return ParsedAsrEvents()
        val json = runCatching {
            TinyAsrNativeBridge.nativePushPcm(handle, pcmFloat, sampleCount)
        }.getOrNull().orEmpty()
        return TinyAsrEventParser.parse(json)
    }

    suspend fun finishSession(): Result<ParsedAsrEvents> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val handle = sessionHandle
            if (handle == 0L) {
                return@withContext Result.failure(EngineException(DictationError.RecognitionFailed("No active session")))
            }
            return@withContext try {
                val json = TinyAsrNativeBridge.nativeFinishSession(handle)
                Result.success(TinyAsrEventParser.parse(json))
            } catch (t: Throwable) {
                Result.failure(EngineException(DictationError.RecognitionFailed(t.message ?: "Finish failed")))
            } finally {
                runCatching { TinyAsrNativeBridge.nativeFreeSession(handle) }
                sessionHandle = 0L
            }
        }
    }

    suspend fun unloadModels() = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (sessionHandle != 0L) {
                runCatching { TinyAsrNativeBridge.nativeFreeSession(sessionHandle) }
                sessionHandle = 0L
            }
            if (modelsHandle != 0L) {
                runCatching { TinyAsrNativeBridge.nativeFreeModels(modelsHandle) }
                modelsHandle = 0L
            }
            refreshModelInfo()
        }
    }

    suspend fun importLocalModel(uri: Uri): ModelImportResult = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(uri) ?: "bn.tzf.gz"
            val targetName = when {
                displayName.contains("silero", ignoreCase = true) || displayName.endsWith(".onnx") -> "silero_vad.onnx"
                displayName.endsWith(".tzf.gz") -> "bn.tzf.gz"
                displayName.endsWith(".tzf") -> "bn.tzf"
                else -> return@withContext ModelImportResult.Error(
                    messageBn = "সঠিক ফাইল বেছে নিন (bn.tzf.gz বা silero_vad.onnx)",
                    detailEn = "Unsupported file: $displayName"
                )
            }
            val destFile = File(modelsDir, targetName)
            var totalBytes = 0L
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        totalBytes += read
                    }
                }
            } ?: return@withContext ModelImportResult.Error(
                messageBn = "ফাইল পড়া যায়নি",
                detailEn = "Could not open selected URI"
            )

            if (targetName == "bn.tzf.gz" && !isLikelyValidModelFile(destFile)) {
                destFile.delete()
                return@withContext ModelImportResult.Error(
                    messageBn = "মডেল ফাইল নষ্ট বা অসম্পূর্ণ",
                    detailEn = "Selected file failed GZIP/size verification."
                )
            }

            refreshModelInfo()
            ModelImportResult.Success(targetName, totalBytes)
        } catch (e: Exception) {
            ModelImportResult.Error(
                messageBn = "মডেল ইমপোর্ট ব্যর্থ হয়েছে",
                detailEn = e.message ?: "Import error"
            )
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }

    private fun extractAssetIfNeeded(assetPath: String, dest: File) {
        if (dest.exists() && dest.length() > 0L) return
        if (!assetExists(assetPath)) return
        context.assets.open(assetPath).use { input ->
            FileOutputStream(dest).use { output -> input.copyTo(output) }
        }
    }

    private fun decompressGzip(gzFile: File, outFile: File): File {
        GZIPInputStream(FileInputStream(gzFile)).use { input ->
            FileOutputStream(outFile).use { output -> input.copyTo(output) }
        }
        return outFile
    }

    class EngineException(val error: DictationError) : Exception(error.detailEn)

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
    }
}
