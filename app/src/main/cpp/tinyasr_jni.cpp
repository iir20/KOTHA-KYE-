#include <jni.h>
#include <android/log.h>
#include <cstddef>
#include <cstdint>
#include <string>
#include <cstring>
#include "tinyasr.h"

#define LOG_TAG "KothaKeyTinyASR"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {

std::string jstringToUtf8(JNIEnv* env, jstring jstr) {
    if (!jstr) return "";
    const char* chars = env->GetStringUTFChars(jstr, nullptr);
    if (!chars) return "";
    std::string out(chars);
    env->ReleaseStringUTFChars(jstr, chars);
    return out;
}

jstring utf8ToJstring(JNIEnv* env, const char* utf8) {
    return env->NewStringUTF(utf8 ? utf8 : "");
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_example_asr_TinyAsrNativeBridge_nativeGetVersion(JNIEnv* env, jobject /* thiz */) {
    const uint32_t ver = tinyasr_version();
    std::string s = "TinyASR C API v" + std::to_string(ver);
    return utf8ToJstring(env, s.c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_example_asr_TinyAsrNativeBridge_nativeSupportsPartialResults(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    // Official TinyASR C API emits real-time partial & commit JSON events on tinyasr_session_push.
    return JNI_TRUE;
}

JNIEXPORT jlong JNICALL
Java_com_example_asr_TinyAsrNativeBridge_nativeLoadModels(
    JNIEnv* env,
    jobject /* thiz */,
    jstring modelPathJ,
    jstring vadPathJ
) {
    const std::string modelPath = jstringToUtf8(env, modelPathJ);
    const std::string vadPath = jstringToUtf8(env, vadPathJ);
    char err[512] = {0};

    const char* vadPtr = vadPath.empty() ? nullptr : vadPath.c_str();
    tinyasr_models* models = tinyasr_load_file(modelPath.c_str(), vadPtr, err, sizeof(err));
    if (!models) {
        LOGE("tinyasr_load_file failed: %s", err[0] ? err : "unknown error");
        return 0L;
    }
    LOGI("Loaded TinyASR model from %s", modelPath.c_str());
    return reinterpret_cast<jlong>(models);
}

JNIEXPORT void JNICALL
Java_com_example_asr_TinyAsrNativeBridge_nativeFreeModels(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jlong modelsHandle
) {
    if (modelsHandle != 0L) {
        tinyasr_free(reinterpret_cast<tinyasr_models*>(modelsHandle));
    }
}

JNIEXPORT jlong JNICALL
Java_com_example_asr_TinyAsrNativeBridge_nativeCreateSession(
    JNIEnv* env,
    jobject /* thiz */,
    jlong modelsHandle,
    jstring languageCodeJ
) {
    if (modelsHandle == 0L) return 0L;
    const std::string lang = jstringToUtf8(env, languageCodeJ);
    char err[512] = {0};

    auto* models = reinterpret_cast<tinyasr_models*>(modelsHandle);
    tinyasr_session* session = tinyasr_session_new(models, lang.c_str(), nullptr, 0, 0, err, sizeof(err));
    if (!session) {
        LOGE("tinyasr_session_new('%s') failed: %s", lang.c_str(), err[0] ? err : "unknown error");
        return 0L;
    }
    return reinterpret_cast<jlong>(session);
}

JNIEXPORT jstring JNICALL
Java_com_example_asr_TinyAsrNativeBridge_nativePushPcm(
    JNIEnv* env,
    jobject /* thiz */,
    jlong sessionHandle,
    jfloatArray pcmFloatArray,
    jint sampleCount
) {
    if (sessionHandle == 0L || !pcmFloatArray || sampleCount <= 0) {
        return utf8ToJstring(env, "");
    }
    jfloat* pcm = env->GetFloatArrayElements(pcmFloatArray, nullptr);
    if (!pcm) return utf8ToJstring(env, "");

    auto* session = reinterpret_cast<tinyasr_session*>(sessionHandle);
    const char* json = tinyasr_session_push(session, pcm, static_cast<size_t>(sampleCount));
    jstring result = utf8ToJstring(env, json);

    env->ReleaseFloatArrayElements(pcmFloatArray, pcm, JNI_ABORT);
    return result;
}

JNIEXPORT jstring JNICALL
Java_com_example_asr_TinyAsrNativeBridge_nativeFinishSession(
    JNIEnv* env,
    jobject /* thiz */,
    jlong sessionHandle
) {
    if (sessionHandle == 0L) return utf8ToJstring(env, "");
    auto* session = reinterpret_cast<tinyasr_session*>(sessionHandle);
    const char* json = tinyasr_session_finish(session);
    return utf8ToJstring(env, json);
}

JNIEXPORT void JNICALL
Java_com_example_asr_TinyAsrNativeBridge_nativeFreeSession(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jlong sessionHandle
) {
    if (sessionHandle != 0L) {
        tinyasr_session_free(reinterpret_cast<tinyasr_session*>(sessionHandle));
    }
}

} // extern "C"
