#include <jni.h>

#include <android/log.h>
#include <dlfcn.h>
#include <cstdint>
#include <cmath>
#include <memory>
#include <new>
#include <vector>

namespace {
constexpr char kLogTag[] = "NothingFfmpeg";
constexpr int kAvSampleFmtFlt = 3;  // AV_SAMPLE_FMT_FLT, packed Float32.
constexpr int64_t kMonoLayout = 0x4;
constexpr int64_t kStereoLayout = 0x3;

struct SwrContext;
using SwrAllocSetOpts = SwrContext* (*)(SwrContext*, int64_t, int, int, int64_t, int, int, int, void*);
using SwrInit = int (*)(SwrContext*);
using SwrConvert = int (*)(SwrContext*, uint8_t**, int, const uint8_t**, int);
using SwrFree = void (*)(SwrContext**);

struct FfmpegApi {
    void* library = nullptr;
    SwrAllocSetOpts swr_alloc_set_opts = nullptr;
    SwrInit swr_init = nullptr;
    SwrConvert swr_convert = nullptr;
    SwrFree swr_free = nullptr;

    bool load() {
        // The maintained FFmpegKit AAR ships the unversioned Android soname.
        // Versioned fallbacks make the adapter tolerant of another FFmpeg AAR.
        constexpr const char* names[] = {"libswresample.so", "libswresample.so.6", "libswresample.so.5"};
        for (const char* name : names) {
            library = dlopen(name, RTLD_NOW | RTLD_LOCAL);
            if (library != nullptr) break;
        }
        if (library == nullptr) return false;

        swr_alloc_set_opts = reinterpret_cast<SwrAllocSetOpts>(dlsym(library, "swr_alloc_set_opts"));
        swr_init = reinterpret_cast<SwrInit>(dlsym(library, "swr_init"));
        swr_convert = reinterpret_cast<SwrConvert>(dlsym(library, "swr_convert"));
        swr_free = reinterpret_cast<SwrFree>(dlsym(library, "swr_free"));
        if (swr_alloc_set_opts == nullptr || swr_init == nullptr || swr_convert == nullptr || swr_free == nullptr) {
            dlclose(library);
            library = nullptr;
            return false;
        }
        return true;
    }

    ~FfmpegApi() {
        if (library != nullptr) dlclose(library);
    }
};

FfmpegApi& api() {
    static FfmpegApi value;
    static const bool loaded = value.load();
    (void)loaded;
    return value;
}

int64_t channelLayout(jint channels) {
    return channels == 1 ? kMonoLayout : kStereoLayout;
}

jfloatArray resample(JNIEnv* env, jfloatArray input, jint input_rate, jint output_rate, jint channels,
                     jint output_capacity) {
    if (input == nullptr || (channels != 1 && channels != 2) || input_rate <= 0 || output_rate <= 0 ||
        output_capacity <= 0) {
        return nullptr;
    }
    const jsize input_length = env->GetArrayLength(input);
    if (input_length <= 0 || input_length % channels != 0) return nullptr;

    FfmpegApi& ffmpeg = api();
    if (ffmpeg.library == nullptr) return nullptr;

    const jfloat* input_data = static_cast<const jfloat*>(env->GetPrimitiveArrayCritical(input, nullptr));
    if (input_data == nullptr) return nullptr;

    SwrContext* context = ffmpeg.swr_alloc_set_opts(
        nullptr,
        channelLayout(channels), kAvSampleFmtFlt, output_rate,
        channelLayout(channels), kAvSampleFmtFlt, input_rate,
        0, nullptr);
    if (context == nullptr || ffmpeg.swr_init(context) < 0) {
        if (context != nullptr) ffmpeg.swr_free(&context);
        env->ReleasePrimitiveArrayCritical(input, const_cast<jfloat*>(input_data), JNI_ABORT);
        return nullptr;
    }

    try {
        const int input_frames = input_length / channels;
        std::vector<float> output(static_cast<size_t>(output_capacity) * static_cast<size_t>(channels));
        auto* output_bytes = reinterpret_cast<uint8_t*>(output.data());
        const auto* input_bytes = reinterpret_cast<const uint8_t*>(input_data);
        uint8_t* output_planes[] = {output_bytes};
        const uint8_t* input_planes[] = {input_bytes};
        int produced = ffmpeg.swr_convert(context, &output_planes[0], output_capacity, &input_planes[0], input_frames);
        if (produced > 0 && produced < output_capacity) {
            uint8_t* flush_bytes = output_bytes + static_cast<size_t>(produced) * static_cast<size_t>(channels) * sizeof(float);
            uint8_t* flush_planes[] = {flush_bytes};
            const int flushed = ffmpeg.swr_convert(context, &flush_planes[0], output_capacity - produced, nullptr, 0);
            if (flushed > 0) produced += flushed;
        }
        env->ReleasePrimitiveArrayCritical(input, const_cast<jfloat*>(input_data), JNI_ABORT);
        ffmpeg.swr_free(&context);
        if (produced <= 0 || produced > output_capacity) return nullptr;

        const jsize result_length = static_cast<jsize>(produced * channels);
        jfloatArray result = env->NewFloatArray(result_length);
        if (result == nullptr) return nullptr;
        env->SetFloatArrayRegion(result, 0, result_length, output.data());
        return result;
    } catch (const std::bad_alloc&) {
        __android_log_print(ANDROID_LOG_WARN, kLogTag, "bounded resampler allocation failed");
    } catch (...) {
        __android_log_print(ANDROID_LOG_WARN, kLogTag, "native resampler failed");
    }

    env->ReleasePrimitiveArrayCritical(input, const_cast<jfloat*>(input_data), JNI_ABORT);
    ffmpeg.swr_free(&context);
    return nullptr;
}

jfloatArray process(JNIEnv* env, jfloatArray input, jint channels, jfloat preamp_db, jboolean limiter_enabled) {
    if (input == nullptr || (channels != 1 && channels != 2)) return nullptr;
    const jsize length = env->GetArrayLength(input);
    if (length <= 0 || length % channels != 0) return nullptr;
    // Realtime gain/limiting is intentionally independent from the optional
    // libswresample runtime.  FFmpeg may be unavailable for resampling while
    // this DSP path is still fully usable; returning null here used to drop
    // preamp and limiter in that situation.
    const jfloat* data = static_cast<const jfloat*>(env->GetPrimitiveArrayCritical(input, nullptr));
    if (data == nullptr) return nullptr;
    std::vector<float> output(static_cast<size_t>(length));
    const float gain = std::pow(10.0f, preamp_db / 20.0f);
    for (jsize i = 0; i < length; ++i) {
        float sample = data[i] * gain;
        if (limiter_enabled) {
            const float magnitude = std::fabs(sample);
            if (magnitude > 0.8912509f) {
                const float sign = sample < 0.f ? -1.f : 1.f;
                const float over = magnitude - 0.8912509f;
                sample = sign * (0.8912509f + over / (1.f + over * 8.f));
            }
        }
        output[static_cast<size_t>(i)] = sample;
    }
    env->ReleasePrimitiveArrayCritical(input, const_cast<jfloat*>(data), JNI_ABORT);
    jfloatArray result = env->NewFloatArray(length);
    if (result == nullptr) return nullptr;
    env->SetFloatArrayRegion(result, 0, length, output.data());
    return result;
}
}  // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeIsAvailable(JNIEnv*, jclass) {
    return api().library != nullptr ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeResample(
    JNIEnv* env, jclass, jfloatArray input, jint input_rate, jint output_rate, jint channels, jint output_capacity) {
    return resample(env, input, input_rate, output_rate, channels, output_capacity);
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeProcess(
    JNIEnv* env, jclass, jfloatArray input, jint channels, jfloat preamp_db, jboolean limiter_enabled) {
    return process(env, input, channels, preamp_db, limiter_enabled);
}
