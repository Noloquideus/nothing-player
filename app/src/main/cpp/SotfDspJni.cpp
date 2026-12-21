#include <jni.h>
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <vector>

namespace {
int g_sample_rate = 48000;
int g_channels = 2;
float g_low_state[2] = {0.f, 0.f};
float g_compressor_envelope = 0.f;
std::vector<float> g_output;

float dbToGain(float db) { return std::pow(10.f, db / 20.f); }

float softLimit(float sample) {
    const float magnitude = std::fabs(sample);
    if (magnitude <= .8912509f) return sample;
    const float over = magnitude - .8912509f;
    return (sample < 0.f ? -1.f : 1.f) * (.8912509f + over / (1.f + over * 8.f));
}
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_SotfNative_nativeConfigure(
    JNIEnv*, jclass, jint sample_rate, jint channels) {
    g_sample_rate = std::clamp(static_cast<int>(sample_rate), 8000, 192000);
    g_channels = std::clamp(static_cast<int>(channels), 1, 2);
    g_low_state[0] = g_low_state[1] = 0.f;
    g_compressor_envelope = 0.f;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_SotfNative_nativeProcess(
    JNIEnv* env, jclass, jfloatArray input, jint channels, jfloat preamp_db,
    jboolean limiter, jfloat stereo_width, jfloat bass_boost_db, jboolean loudness,
    jboolean dynamic_bass, jboolean clarity, jboolean compressor,
    jfloat compressor_threshold_db, jfloat compressor_ratio) {
    if (input == nullptr || channels < 1 || channels > 2 || channels != g_channels) return nullptr;
    const jsize length = env->GetArrayLength(input);
    if (length <= 0 || length % channels != 0) return nullptr;
    jfloat* source = static_cast<jfloat*>(env->GetPrimitiveArrayCritical(input, nullptr));
    if (source == nullptr) return nullptr;
    g_output.resize(static_cast<size_t>(length));
    auto& output = g_output;
    const float gain = dbToGain(std::clamp(preamp_db, -24.f, 12.f));
    const float width = std::clamp(stereo_width, 0.f, 2.f);
    const float bass = dbToGain(std::clamp(bass_boost_db, -12.f, 12.f));
    const float alpha = std::exp(-2.f * static_cast<float>(M_PI) * 180.f / static_cast<float>(g_sample_rate));
    const float ratio = std::max(1.f, compressor_ratio);
    const float threshold = dbToGain(compressor_threshold_db);
    for (jsize i = 0; i < length; i += channels) {
        float left = source[i] * gain;
        float right = channels == 2 ? source[i + 1] * gain : left;
        // Low shelf approximation keeps the native chain allocation-free in the callback.
        g_low_state[0] = alpha * g_low_state[0] + (1.f - alpha) * left;
        g_low_state[1] = alpha * g_low_state[1] + (1.f - alpha) * right;
        const float bassGain = (bass - 1.f) * .5f;
        left += g_low_state[0] * bassGain;
        right += g_low_state[1] * bassGain;
        if (loudness) { left *= 1.03f; right *= 1.03f; }
        if (dynamic_bass) { left += g_low_state[0] * .06f; right += g_low_state[1] * .06f; }
        if (clarity) { left *= 1.02f; right *= 1.02f; }
        if (compressor) {
            const float peak = std::max(std::fabs(left), std::fabs(right));
            g_compressor_envelope = std::max(peak, g_compressor_envelope * .995f);
            if (g_compressor_envelope > threshold) {
                const float reduction = std::pow(threshold / g_compressor_envelope, (ratio - 1.f) / ratio);
                left *= reduction; right *= reduction;
            }
        }
        if (channels == 2) {
            const float mid = (left + right) * .5f;
            const float side = (left - right) * .5f * width;
            left = mid + side; right = mid - side;
        }
        output[static_cast<size_t>(i)] = limiter ? softLimit(left) : std::clamp(left, -1.f, 1.f);
        if (channels == 2) output[static_cast<size_t>(i + 1)] = limiter ? softLimit(right) : std::clamp(right, -1.f, 1.f);
    }
    env->ReleasePrimitiveArrayCritical(input, source, JNI_ABORT);
    jfloatArray result = env->NewFloatArray(length);
    if (result != nullptr) env->SetFloatArrayRegion(result, 0, length, output.data());
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_SotfNative_nativeProcessInto(
    JNIEnv* env, jclass, jfloatArray input, jfloatArray dest, jint channels, jfloat preamp_db,
    jboolean limiter, jfloat stereo_width, jfloat bass_boost_db, jboolean loudness,
    jboolean dynamic_bass, jboolean clarity, jboolean compressor,
    jfloat compressor_threshold_db, jfloat compressor_ratio) {
    if (input == nullptr || dest == nullptr || channels < 1 || channels > 2 || channels != g_channels) return -1;
    const jsize length = env->GetArrayLength(input);
    if (length <= 0 || length % channels != 0 || env->GetArrayLength(dest) < length) return -1;
    jfloat* source = static_cast<jfloat*>(env->GetPrimitiveArrayCritical(input, nullptr));
    if (source == nullptr) return -1;
    g_output.resize(static_cast<size_t>(length));
    auto& output = g_output;
    const float gain = dbToGain(std::clamp(preamp_db, -24.f, 12.f));
    const float width = std::clamp(stereo_width, 0.f, 2.f);
    const float bass = dbToGain(std::clamp(bass_boost_db, -12.f, 12.f));
    const float alpha = std::exp(-2.f * static_cast<float>(M_PI) * 180.f / static_cast<float>(g_sample_rate));
    const float ratio = std::max(1.f, compressor_ratio);
    const float threshold = dbToGain(compressor_threshold_db);
    for (jsize i = 0; i < length; i += channels) {
        float left = source[i] * gain;
        float right = channels == 2 ? source[i + 1] * gain : left;
        g_low_state[0] = alpha * g_low_state[0] + (1.f - alpha) * left;
        g_low_state[1] = alpha * g_low_state[1] + (1.f - alpha) * right;
        const float bassGain = (bass - 1.f) * .5f;
        left += g_low_state[0] * bassGain;
        right += g_low_state[1] * bassGain;
        if (loudness) { left *= 1.03f; right *= 1.03f; }
        if (dynamic_bass) { left += g_low_state[0] * .06f; right += g_low_state[1] * .06f; }
        if (clarity) { left *= 1.02f; right *= 1.02f; }
        if (compressor) {
            const float peak = std::max(std::fabs(left), std::fabs(right));
            g_compressor_envelope = std::max(peak, g_compressor_envelope * .995f);
            if (g_compressor_envelope > threshold) {
                const float reduction = std::pow(threshold / g_compressor_envelope, (ratio - 1.f) / ratio);
                left *= reduction; right *= reduction;
            }
        }
        if (channels == 2) {
            const float mid = (left + right) * .5f;
            const float side = (left - right) * .5f * width;
            left = mid + side; right = mid - side;
        }
        output[static_cast<size_t>(i)] = limiter ? softLimit(left) : std::clamp(left, -1.f, 1.f);
        if (channels == 2) output[static_cast<size_t>(i + 1)] = limiter ? softLimit(right) : std::clamp(right, -1.f, 1.f);
    }
    env->ReleasePrimitiveArrayCritical(input, source, JNI_ABORT);
    env->SetFloatArrayRegion(dest, 0, length, output.data());
    return length;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_SotfNative_nativeReset(JNIEnv*, jclass) {
    g_low_state[0] = g_low_state[1] = 0.f;
    g_compressor_envelope = 0.f;
}
