#include <jni.h>
#include <chromaprint.h>
#include <string>

extern "C" JNIEXPORT jstring JNICALL
Java_dev_noloquideus_nothingplayer_recognition_NativeChromaprint_fingerprint(
    JNIEnv* env, jobject, jshortArray input, jint sampleRate) {
    if (input == nullptr || sampleRate <= 0) return nullptr;
    auto* context = chromaprint_new(CHROMAPRINT_ALGORITHM_DEFAULT);
    if (context == nullptr) return nullptr;
    const auto length = env->GetArrayLength(input);
    auto* samples = env->GetShortArrayElements(input, nullptr);
    if (samples == nullptr) {
        chromaprint_free(context);
        return nullptr;
    }
    const bool success = chromaprint_start(context, sampleRate, 1) != 0 &&
        chromaprint_feed(context, samples, length) != 0 &&
        chromaprint_finish(context) != 0;
    env->ReleaseShortArrayElements(input, samples, JNI_ABORT);
    char* encoded = nullptr;
    jstring result = nullptr;
    if (success && chromaprint_get_fingerprint(context, &encoded) != 0 && encoded != nullptr) {
        result = env->NewStringUTF(encoded);
    }
    if (encoded != nullptr) chromaprint_dealloc(encoded);
    chromaprint_free(context);
    return result;
}
