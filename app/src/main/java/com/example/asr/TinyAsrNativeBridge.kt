package com.example.asr

/**
 * Direct JNI bridge to TinyASR's official C API (include/tinyasr.h) compiled via
 * app/src/main/cpp/tinyasr_jni.cpp + CMakeLists.txt when built with -PwithTinyAsrNative=true.
 *
 * This wrapper NEVER fakes recognition. If libtinyasr_jni.so is not packaged in the APK,
 * [isNativeLoaded] is false and [loadError] explains the exact reason.
 */
object TinyAsrNativeBridge {
    val isNativeLoaded: Boolean
    val loadError: String?

    init {
        var loaded = false
        var error: String? = null
        try {
            System.loadLibrary("tinyasr_jni")
            loaded = true
        } catch (t: UnsatisfiedLinkError) {
            error = t.message ?: "libtinyasr_jni.so not packaged in this build"
        } catch (t: Throwable) {
            error = t.message ?: "Native TinyASR load error"
        }
        isNativeLoaded = loaded
        loadError = error
    }

    external fun nativeGetVersion(): String
    external fun nativeSupportsPartialResults(): Boolean
    external fun nativeLoadModels(modelPath: String, vadPath: String): Long
    external fun nativeFreeModels(modelsHandle: Long)
    external fun nativeCreateSession(modelsHandle: Long, languageCode: String): Long
    external fun nativePushPcm(sessionHandle: Long, pcmFloat: FloatArray, sampleCount: Int): String
    external fun nativeFinishSession(sessionHandle: Long): String
    external fun nativeFreeSession(sessionHandle: Long)
}
