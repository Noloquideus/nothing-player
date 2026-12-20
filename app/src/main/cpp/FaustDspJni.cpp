#include <jni.h>
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <memory>
#include <new>
#include <string>
#include <vector>

#include "faust/dsp.h"
#include "faust/NothingFaustDsp.h"

namespace {
struct Biquad {
    float b0 = 1.f;
    float b1 = 0.f;
    float b2 = 0.f;
    float a1 = 0.f;
    float a2 = 0.f;
    float x1[2] = {0.f, 0.f};
    float x2[2] = {0.f, 0.f};
    float y1[2] = {0.f, 0.f};
    float y2[2] = {0.f, 0.f};

    float process(int channel, float input) {
        const float result = b0 * input + b1 * x1[channel] + b2 * x2[channel] - a1 * y1[channel] - a2 * y2[channel];
        x2[channel] = x1[channel];
        x1[channel] = input;
        y2[channel] = y1[channel];
        y1[channel] = result;
        return result;
    }

    void reset() {
        x1[0] = x1[1] = x2[0] = x2[1] = 0.f;
        y1[0] = y1[1] = y2[0] = y2[1] = 0.f;
    }
};

float omega(float frequency, float sample_rate) {
    const float nyquist = std::max(20.f, sample_rate * .5f - 20.f);
    const float hz = std::clamp(frequency, 20.f, nyquist);
    return std::clamp(2.f * 3.14159265f * hz / sample_rate, .0001f, 3.14159265f - .0001f);
}

Biquad peaking(float frequency, float gain_db, float q, float sample_rate) {
    const float a = std::pow(10.f, gain_db / 40.f);
    const float w = omega(frequency, sample_rate);
    const float alpha = std::sin(w) / (2.f * std::max(.1f, q));
    const float c = std::cos(w);
    const float a0 = 1.f + alpha / a;
    return Biquad{(1.f + alpha * a) / a0, -2.f * c / a0, (1.f - alpha * a) / a0, -2.f * c / a0, (1.f - alpha / a) / a0};
}

Biquad shelf(float frequency, float gain_db, float slope, float sample_rate, bool low) {
    const float a = std::pow(10.f, gain_db / 40.f);
    const float w = omega(frequency, sample_rate);
    const float c = std::cos(w);
    const float s = std::sin(w);
    const float alpha = s / 2.f * std::sqrt((a + 1.f / a) * (1.f / std::max(.1f, slope) - 1.f) + 2.f);
    const float k = 2.f * std::sqrt(a) * alpha;
    float values[6];
    if (low) {
        values[0] = a * ((a + 1.f) - (a - 1.f) * c + k);
        values[1] = 2.f * a * ((a - 1.f) - (a + 1.f) * c);
        values[2] = a * ((a + 1.f) - (a - 1.f) * c - k);
        values[3] = (a + 1.f) + (a - 1.f) * c + k;
        values[4] = -2.f * ((a - 1.f) + (a + 1.f) * c);
        values[5] = (a + 1.f) + (a - 1.f) * c - k;
    } else {
        values[0] = a * ((a + 1.f) + (a - 1.f) * c + k);
        values[1] = -2.f * a * ((a - 1.f) + (a + 1.f) * c);
        values[2] = a * ((a + 1.f) + (a - 1.f) * c - k);
        values[3] = (a + 1.f) - (a - 1.f) * c + k;
        values[4] = 2.f * ((a - 1.f) - (a + 1.f) * c);
        values[5] = (a + 1.f) - (a - 1.f) * c - k;
    }
    return Biquad{values[0] / values[3], values[1] / values[3], values[2] / values[3], values[4] / values[3], values[5] / values[3]};
}

Biquad pass(float frequency, float q, float sample_rate, bool high) {
    const float w = omega(frequency, sample_rate);
    const float c = std::cos(w);
    const float alpha = std::sin(w) / (2.f * std::max(.1f, q));
    const float a0 = 1.f + alpha;
    const float b0 = high ? (1.f + c) / 2.f : (1.f - c) / 2.f;
    const float b1 = high ? -(1.f + c) : 1.f - c;
    return Biquad{b0 / a0, b1 / a0, b0 / a0, -2.f * c / a0, (1.f - alpha) / a0};
}

Biquad notch(float frequency, float q, float sample_rate) {
    const float w = omega(frequency, sample_rate);
    const float c = std::cos(w);
    const float alpha = std::sin(w) / (2.f * std::max(.1f, q));
    const float a0 = 1.f + alpha;
    return Biquad{1.f / a0, -2.f * c / a0, 1.f / a0, -2.f * c / a0, (1.f - alpha) / a0};
}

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
    int sample_rate = 48000;
    std::vector<Biquad> filters;
    float bass_boost_db = 0.f;
    bool loudness = false;
    bool dynamic_bass = false;
    bool clarity = false;
    bool compressor = false;
    float compressor_threshold_db = -18.f;
    float compressor_ratio = 2.f;
    float stereo_width = 1.f;
    float compressor_envelope = 0.f;
    float compressor_gain = 1.f;
    float dynamic_bass_state[2] = {0.f, 0.f};
    float dynamic_bass_envelope = 0.f;
};

FaustInstance* instance(jlong handle) { return reinterpret_cast<FaustInstance*>(handle); }

void rebuildFilters(FaustInstance* value, const float* bands, int band_count) {
    value->filters.clear();
    const float rate = static_cast<float>(value->sample_rate);
    for (int index = 0; index < band_count; ++index) {
        const float* band = bands + index * 5;
        if (band[4] < .5f) {
            value->filters.push_back(Biquad{});
            continue;
        }
        const float frequency = band[0];
        const float gain = std::clamp(band[1], -12.f, 12.f);
        const float q = std::clamp(band[2], .1f, 10.f);
        switch (static_cast<int>(band[3])) {
            case 1: value->filters.push_back(shelf(frequency, gain, std::min(q, 2.f), rate, true)); break;
            case 2: value->filters.push_back(shelf(frequency, gain, std::min(q, 2.f), rate, false)); break;
            case 3: value->filters.push_back(pass(frequency, q, rate, false)); break;
            case 4: value->filters.push_back(pass(frequency, q, rate, true)); break;
            case 5: value->filters.push_back(notch(frequency, q, rate)); break;
            default: value->filters.push_back(peaking(frequency, gain, q, rate)); break;
        }
    }
    if (value->bass_boost_db > .001f) value->filters.push_back(shelf(100.f, std::clamp(value->bass_boost_db, 0.f, 12.f), .7f, rate, true));
    if (value->loudness) {
        value->filters.push_back(shelf(90.f, 2.5f, .7f, rate, true));
        value->filters.push_back(shelf(std::min(9000.f, rate * .5f - 20.f), 2.f, .7f, rate, false));
    }
    if (value->clarity) value->filters.push_back(peaking(std::min(3500.f, rate * .5f - 20.f), 2.5f, 1.f, rate));
}

void applyOwnedEffects(FaustInstance* value, float* left, float* right, int frames, int channels) {
    const float width = std::clamp(value->stereo_width, 0.f, 2.f);
    const float attack = std::clamp(1.f - std::exp(-1.f / (static_cast<float>(value->sample_rate) * .020f)), .001f, 1.f);
    const float release = std::clamp(1.f - std::exp(-1.f / (static_cast<float>(value->sample_rate) * .150f)), .0001f, 1.f);
    const float threshold = value->compressor_threshold_db;
    const float ratio = std::max(1.f, value->compressor_ratio);
    for (int i = 0; i < frames; ++i) {
        float frame_left = left[i];
        float frame_right = channels == 2 ? right[i] : frame_left;
        if (channels == 2 && width != 1.f) {
            const float mid = (frame_left + frame_right) * .5f;
            const float side = (frame_left - frame_right) * .5f * width;
            frame_left = mid + side;
            frame_right = mid - side;
        }
        for (auto& filter : value->filters) {
            frame_left = filter.process(0, frame_left);
            if (channels == 2) frame_right = filter.process(1, frame_right);
        }
        if (value->dynamic_bass) {
            value->dynamic_bass_state[0] += (frame_left - value->dynamic_bass_state[0]) * .035f;
            value->dynamic_bass_state[1] += (frame_right - value->dynamic_bass_state[1]) * .035f;
            const float low = std::max(std::fabs(value->dynamic_bass_state[0]), std::fabs(value->dynamic_bass_state[1]));
            value->dynamic_bass_envelope += (low - value->dynamic_bass_envelope) * (low > value->dynamic_bass_envelope ? .02f : .004f);
            const float boost_db = std::clamp((.18f - value->dynamic_bass_envelope) * 24.f, 0.f, 3.5f);
            const float multiplier = std::pow(10.f, boost_db / 20.f) - 1.f;
            frame_left += value->dynamic_bass_state[0] * multiplier;
            frame_right += value->dynamic_bass_state[1] * multiplier;
        }
        if (value->compressor) {
            const float linked = std::max(std::fabs(frame_left), std::fabs(frame_right));
            value->compressor_envelope += (linked - value->compressor_envelope) * (linked > value->compressor_envelope ? attack : release);
            const float envelope_db = 20.f * std::log10(std::max(value->compressor_envelope, .00001f));
            const float knee = 6.f;
            float reduction_db = 0.f;
            if (envelope_db > threshold + knee / 2.f) reduction_db = threshold + (envelope_db - threshold) / ratio - envelope_db;
            else if (envelope_db >= threshold - knee / 2.f) {
                const float x = envelope_db - threshold + knee / 2.f;
                reduction_db = (1.f / ratio - 1.f) * x * x / (2.f * knee);
            }
            const float makeup_db = std::clamp((-threshold) * (1.f - 1.f / ratio) * .12f, 0.f, 3.f);
            const float target = std::pow(10.f, (reduction_db + makeup_db) / 20.f);
            value->compressor_gain += (target - value->compressor_gain) * (target < value->compressor_gain ? attack : release);
            frame_left *= value->compressor_gain;
            frame_right *= value->compressor_gain;
        }
        left[i] = frame_left;
        right[i] = frame_right;
    }
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeCreate(JNIEnv*, jclass, jint sample_rate) {
    if (sample_rate <= 0) return 0;
    auto* value = new (std::nothrow) FaustInstance();
    if (value == nullptr) return 0;
    value->sample_rate = sample_rate;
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

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeSetChain(
    JNIEnv* env, jclass, jlong handle, jfloatArray bands, jfloat bass_boost_db, jboolean loudness,
    jboolean dynamic_bass, jboolean clarity, jboolean compressor, jfloat compressor_threshold_db,
    jfloat compressor_ratio, jfloat stereo_width) {
    auto* value = instance(handle);
    if (value == nullptr) return;
    value->bass_boost_db = bass_boost_db;
    value->loudness = loudness;
    value->dynamic_bass = dynamic_bass;
    value->clarity = clarity;
    value->compressor = compressor;
    value->compressor_threshold_db = compressor_threshold_db;
    value->compressor_ratio = compressor_ratio;
    value->stereo_width = stereo_width;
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
    rebuildFilters(value, values.data(), band_count);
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
    value->channels = channels;
    applyOwnedEffects(value, left.data(), right.data(), frames, channels);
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
    for (auto& filter : value->filters) filter.reset();
    value->compressor_envelope = 0.f;
    value->compressor_gain = 1.f;
    value->dynamic_bass_state[0] = value->dynamic_bass_state[1] = 0.f;
    value->dynamic_bass_envelope = 0.f;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_faust_FaustNative_nativeRelease(JNIEnv*, jclass, jlong handle) {
    delete instance(handle);
}
