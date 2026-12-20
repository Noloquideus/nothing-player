#include <jni.h>
#include <algorithm>
#include <cstdint>
#include <memory>
#include <new>
#include <string>
#include <vector>

#include "faust/dsp.h"
#include "faust/NothingFaustDsp.h"

namespace {
struct ParameterUi final : UI {
    float* limiter = nullptr;
    float* preamp = nullptr;
    void addCheckButton(const char* label, float* zone) override {
        if (std::string(label) == "limiter") limiter = zone;
    }
    void addHorizontalSlider(const char* label, float* zone, float, float, float, float) override {
        if (std::string(label) == "preamp") preamp = zone;
    }
};

struct FaustInstance {
    NothingFaustDsp dsp;
    ParameterUi ui;
    int channels = 2;
};

FaustInstance* instance(jlong handle) { return reinterpret_cast<FaustInstance*>(handle); }
}

extern "C" JNIEXPORT jlong JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeCreate(JNIEnv*, jclass, jint sample_rate) {
    if (sample_rate <= 0) return 0;
    auto* value = new (std::nothrow) FaustInstance();
    if (value == nullptr) return 0;
    value->dsp.init(sample_rate);
    value->dsp.buildUserInterface(&value->ui);
    if (value->ui.limiter == nullptr || value->ui.preamp == nullptr) {
        delete value;
        return 0;
    }
    return reinterpret_cast<jlong>(value);
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeSetParameters(
    JNIEnv*, jclass, jlong handle, jfloat preamp_db, jboolean limiter) {
    auto* value = instance(handle);
    if (value == nullptr) return;
    *value->ui.preamp = preamp_db;
    *value->ui.limiter = limiter ? 1.f : 0.f;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeProcess(
    JNIEnv* env, jclass, jlong handle, jfloatArray input, jint channels) {
    auto* value = instance(handle);
    if (value == nullptr || input == nullptr || (channels != 1 && channels != 2)) return nullptr;
    const jsize length = env->GetArrayLength(input);
    if (length <= 0 || length % channels != 0) return nullptr;
    const jfloat* source = static_cast<const jfloat*>(env->GetPrimitiveArrayCritical(input, nullptr));
    if (source == nullptr) return nullptr;
    const int frames = length / channels;
    std::vector<float> left(static_cast<size_t>(frames));
    std::vector<float> right(static_cast<size_t>(frames));
    std::vector<float> output(static_cast<size_t>(length));
    for (int i = 0; i < frames; ++i) {
        left[static_cast<size_t>(i)] = source[i * channels];
        right[static_cast<size_t>(i)] = channels == 2 ? source[i * channels + 1] : left[static_cast<size_t>(i)];
    }
    env->ReleasePrimitiveArrayCritical(input, const_cast<jfloat*>(source), JNI_ABORT);
    float* inputs[] = { left.data(), right.data() };
    float* outputs[] = { left.data(), right.data() };
    value->dsp.compute(frames, inputs, outputs);
    for (int i = 0; i < frames; ++i) {
        output[static_cast<size_t>(i * channels)] = left[static_cast<size_t>(i)];
        if (channels == 2) output[static_cast<size_t>(i * channels + 1)] = right[static_cast<size_t>(i)];
    }
    jfloatArray result = env->NewFloatArray(length);
    if (result != nullptr) env->SetFloatArrayRegion(result, 0, length, output.data());
    return result;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeReset(JNIEnv*, jclass, jlong handle) {
    auto* value = instance(handle);
    if (value == nullptr) return;
    value->dsp.instanceClear();
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeRelease(JNIEnv*, jclass, jlong handle) {
    delete instance(handle);
}
