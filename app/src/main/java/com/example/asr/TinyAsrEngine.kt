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
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.GZIPInputStream

/**
 * Honest TinyASR offline engine wrapper.
 * - Verifies real native library (`libtinyasr_jni.so`) and model files (`bn.tzf` / `bn.tzf.gz`, `silero_vad.onnx`).
 * - Lazy-loads the model when dictation begins and supports releasing it when idle.
 * - Supports zero-permission offline file import via Android Storage Access Framework.
 * - NEVER returns fake or simulated transcripts, and NEVER makes network/cloud calls.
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
            isModelLoadedInMemory = modelsHandle != 0L
        )
    }

    private fun findModelFile(): File? {
        val candidates = listOf(
            File(modelsDir, "bn.tzf"),
            File(modelsDir, "bn.tzf.gz")
        )
        candidates.firstOrNull { it.exists() && it.length() > 0L }?.let { return it }

        // Check bundled assets directory (do not extract until needed)
        val assetCandidates = listOf("models/bn.tzf", "models/bn.tzf.gz")
        for (assetPath in assetCandidates) {
            if (assetExists(assetPath)) {
                val target = File(modelsDir, assetPath.substringAfterLast('/'))
                return target // Virtual reference — extracted lazily in ensureModelsLoaded()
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
            // Virtual asset not yet extracted — treat as valid until extraction verifies bytes.
            val name = file.name
            return assetExists("models/$name")
        }
        if (file.length() < 1024L * 1024L) return false // Real TinyASR pack is ~34 MiB
        if (file.name.endsWith(".gz")) {
            return runCatching {
                FileInputStream(file).use { fis ->
                    val b1 = fis.read()
                    val b2 = fis.read()
                    b1 == 0x1F && b2 == 0x8B // GZIP magic bytes
                }
            }.getOrDefault(false)
        }
        return true
    }

    fun hasEnoughMemory(): Boolean {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return true
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        // Require at least 120 MB available before loading ~46 MB quantized model + buffers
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
            } catch (e: OutOfMemoryError) {
                Result.failure(EngineException(DictationError.LowMemory))
            } catch (e: Exception) {
                Result.failure(EngineException(DictationError.ModelCorrupt))
            }
        }
    }

    suspend fun startSession(languageCode: String = "bn"): Result<Unit> = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (modelsHandle == 0L) {
                return@withContext Result.failure(EngineException(DictationError.ModelMissing))
            }
            if (sessionHandle != 0L) {
                TinyAsrNativeBridge.nativeFreeSession(sessionHandle)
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
     * Returns any partial or committed text emitted by TinyASR JSON events.
     */
    fun pushAudioSamples(pcmFloat: FloatArray, sampleCount: Int): Pair<String?, String?> {
        val handle = sessionHandle
        if (handle == 0L || sampleCount <= 0) return null to null
        val json = runCatching {
            TinyAsrNativeBridge.nativePushPcm(handle, pcmFloat, sampleCount)
        }.getOrNull().orEmpty()
        return parseTinyAsrEvents(json)
    }

    suspend fun finishSession(): Result<String> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val handle = sessionHandle
            if (handle == 0L) {
                return@withContext Result.failure(EngineException(DictationError.RecognitionFailed("No active session")))
            }
            return@withContext try {
                val json = TinyAsrNativeBridge.nativeFinishSession(handle)
                val (partial, committed) = parseTinyAsrEvents(json)
                val finalText = committed?.ifBlank { partial } ?: partial.orEmpty()
                Result.success(finalText.trim())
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

    /**
     * Imports a user-selected TinyASR model pack (bn.tzf, bn.tzf.gz, or silero_vad.onnx)
     * into app-private internal storage using zero-permission SAF Uri.
     */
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

    private fun parseTinyAsrEvents(rawJson: String): Pair<String?, String?> {
        if (rawJson.isBlank()) return null to null
        return runCatching {
            val obj = JSONObject(rawJson)
            val partial = obj.optString("partial").takeIf { it.isNotBlank() }
            val text = obj.optString("text").takeIf { it.isNotBlank() }
            val committed = obj.optString("committed").takeIf { it.isNotBlank() } ?: text
            partial to committed
        }.getOrDefault(null to null)
    }

    class EngineException(val error: DictationError) : Exception(error.detailEn)

    companion object {
        const val SAMPLE_RATE_HZ = 16_000
    }
}
