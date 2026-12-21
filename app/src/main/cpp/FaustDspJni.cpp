#include <jni.h>
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <memory>
#include <new>
#include <string>
#include <unordered_map>
#include <vector>

#include "faust/dsp.h"
#include "faust/NothingFaustDsp.h"

namespace {
struct ParameterUi final : UI {
    std::unordered_map<std::string, float*> zones;
    void addCheckButton(const char* label, float* zone) override { zones[label] = zone; }
    void addHorizontalSlider(const char* label, float* zone, float, float, float, float) override { zones[label] = zone; }
    void addNumEntry(const char* label, float* zone, float, float, float, float) override { zones[label] = zone; }
    void set(const std::string& label, float value) {
        auto found = zones.find(label);
        if (found != zones.end() && found->second != nullptr) *found->second = value;
    }
};

struct FaustInstance {
    NothingFaustDsp dsp;
    ParameterUi ui;
    int channels = 2;
    int sample_rate = 48000;
    bool limiter_on = false;
    std::vector<float> left;
    std::vector<float> right;
    std::vector<float> output;
};

FaustInstance* instance(jlong handle) { return reinterpret_cast<FaustInstance*>(handle); }

int lookaheadSamples(int sample_rate) { return std::max(1, static_cast<int>(sample_rate * 0.004f)); }
}

extern "C" JNIEXPORT jlong JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeCreate(JNIEnv*, jclass, jint sample_rate) {
    if (sample_rate <= 0) return 0;
    auto* value = new (std::nothrow) FaustInstance();
    if (value == nullptr) return 0;
    value->sample_rate = sample_rate;
    value->dsp.init(sample_rate);
    value->dsp.buildUserInterface(&value->ui);
    if (value->ui.zones.find("preamp") == value->ui.zones.end() || value->ui.zones.find("limiter") == value->ui.zones.end()) {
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
    value->ui.set("preamp", preamp_db);
    value->ui.set("limiter", limiter ? 1.f : 0.f);
    value->limiter_on = limiter == JNI_TRUE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeSetChain(
    JNIEnv* env, jclass, jlong handle, jfloatArray bands, jfloat bass_boost_db, jboolean loudness,
    jboolean dynamic_bass, jboolean clarity, jboolean compressor, jfloat compressor_threshold_db,
    jfloat compressor_ratio, jfloat stereo_width) {
    auto* value = instance(handle);
    if (value == nullptr) return JNI_FALSE;
    value->ui.set("bass", bass_boost_db);
    value->ui.set("loudness", loudness ? 1.f : 0.f);
    value->ui.set("dynamic_bass", dynamic_bass ? 1.f : 0.f);
    value->ui.set("clarity", clarity ? 1.f : 0.f);
    value->ui.set("compressor", compressor ? 1.f : 0.f);
    value->ui.set("compressor_threshold", compressor_threshold_db);
    value->ui.set("compressor_ratio", compressor_ratio);
    value->ui.set("stereo_width", stereo_width);
    int band_count = 0;
    std::vector<float> values;
    if (bands != nullptr) {
        const jsize length = env->GetArrayLength(bands);
        if (length > 0 && length % 5 == 0) {
            values.resize(static_cast<size_t>(length));
            env->GetFloatArrayRegion(bands, 0, length, values.data());
            band_count = length / 5;
        }
    }
    if (band_count > 32) return JNI_FALSE;
    for (int index = 0; index < 32; ++index) {
        char freq[16];
        char gain[16];
        char q[16];
        char type[16];
        char enabled[16];
        std::snprintf(freq, sizeof(freq), "freq_%d", index);
        std::snprintf(gain, sizeof(gain), "gain_%d", index);
        std::snprintf(q, sizeof(q), "q_%d", index);
        std::snprintf(type, sizeof(type), "type_%d", index);
        std::snprintf(enabled, sizeof(enabled), "band_%d", index);
        if (index < band_count) {
            const float* band = values.data() + index * 5;
            value->ui.set(freq, band[0]);
            value->ui.set(gain, band[1]);
            value->ui.set(q, band[2]);
            value->ui.set(type, band[3]);
            value->ui.set(enabled, band[4] >= .5f ? 1.f : 0.f);
        } else {
            value->ui.set(enabled, 0.f);
        }
    }
    return JNI_TRUE;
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
    value->left.resize(static_cast<size_t>(frames));
    value->right.resize(static_cast<size_t>(frames));
    value->output.resize(static_cast<size_t>(length));
    for (int i = 0; i < frames; ++i) {
        value->left[static_cast<size_t>(i)] = source[i * channels];
        value->right[static_cast<size_t>(i)] = channels == 2 ? source[i * channels + 1] : value->left[static_cast<size_t>(i)];
    }
    env->ReleasePrimitiveArrayCritical(input, const_cast<jfloat*>(source), JNI_ABORT);
    value->channels = channels;
    float* inputs[] = { value->left.data(), value->right.data() };
    float* outputs[] = { value->left.data(), value->right.data() };
    value->dsp.compute(frames, inputs, outputs);
    for (int i = 0; i < frames; ++i) {
        value->output[static_cast<size_t>(i * channels)] = value->left[static_cast<size_t>(i)];
        if (channels == 2) value->output[static_cast<size_t>(i * channels + 1)] = value->right[static_cast<size_t>(i)];
    }
    jfloatArray result = env->NewFloatArray(length);
    if (result != nullptr) env->SetFloatArrayRegion(result, 0, length, value->output.data());
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeProcessInto(
    JNIEnv* env, jclass, jlong handle, jfloatArray input, jfloatArray output, jint channels) {
    auto* value = instance(handle);
    if (value == nullptr || input == nullptr || output == nullptr || (channels != 1 && channels != 2)) return -1;
    const jsize length = env->GetArrayLength(input);
    if (length <= 0 || length % channels != 0 || env->GetArrayLength(output) < length) return -1;
    const jfloat* source = static_cast<const jfloat*>(env->GetPrimitiveArrayCritical(input, nullptr));
    if (source == nullptr) return -1;
    const int frames = length / channels;
    value->left.resize(static_cast<size_t>(frames));
    value->right.resize(static_cast<size_t>(frames));
    value->output.resize(static_cast<size_t>(length));
    for (int i = 0; i < frames; ++i) {
        value->left[static_cast<size_t>(i)] = source[i * channels];
        value->right[static_cast<size_t>(i)] = channels == 2 ? source[i * channels + 1] : value->left[static_cast<size_t>(i)];
    }
    env->ReleasePrimitiveArrayCritical(input, const_cast<jfloat*>(source), JNI_ABORT);
    value->channels = channels;
    float* inputs[] = { value->left.data(), value->right.data() };
    float* outputs[] = { value->left.data(), value->right.data() };
    value->dsp.compute(frames, inputs, outputs);
    for (int i = 0; i < frames; ++i) {
        value->output[static_cast<size_t>(i * channels)] = value->left[static_cast<size_t>(i)];
        if (channels == 2) value->output[static_cast<size_t>(i * channels + 1)] = value->right[static_cast<size_t>(i)];
    }
    env->SetFloatArrayRegion(output, 0, length, value->output.data());
    return length;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeDrain(
    JNIEnv* env, jclass, jlong handle, jint channels) {
    auto* value = instance(handle);
    if (value == nullptr || (channels != 1 && channels != 2)) return nullptr;
    if (!value->limiter_on) {
        jfloatArray empty = env->NewFloatArray(0);
        return empty;
    }
    const int frames = lookaheadSamples(value->sample_rate);
    std::vector<float> left(static_cast<size_t>(frames), 0.f);
    std::vector<float> right(static_cast<size_t>(frames), 0.f);
    float* inputs[] = { left.data(), right.data() };
    float* outputs[] = { left.data(), right.data() };
    value->dsp.compute(frames, inputs, outputs);
    const int length = frames * channels;
    std::vector<float> output(static_cast<size_t>(length));
    for (int i = 0; i < frames; ++i) {
        output[static_cast<size_t>(i * channels)] = left[static_cast<size_t>(i)];
        if (channels == 2) output[static_cast<size_t>(i * channels + 1)] = right[static_cast<size_t>(i)];
    }
    jfloatArray result = env->NewFloatArray(length);
    if (result != nullptr) env->SetFloatArrayRegion(result, 0, length, output.data());
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeLatencySamples(
    JNIEnv*, jclass, jlong handle) {
    auto* value = instance(handle);
    if (value == nullptr || !value->limiter_on) return 0;
    return lookaheadSamples(value->sample_rate);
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
