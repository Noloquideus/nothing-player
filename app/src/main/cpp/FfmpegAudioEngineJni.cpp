#include <jni.h>

#ifdef _WIN32
#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#include <cstdarg>
#include <cstring>
#include <cwchar>
#include <cstdio>
static constexpr int RTLD_NOW = 0, RTLD_LOCAL = 0;
static constexpr int ANDROID_LOG_WARN = 5, ANDROID_LOG_ERROR = 6;
static void __android_log_print(int, const char* tag, const char* fmt, ...) {
    std::fprintf(stderr, "%s: ", tag);
    va_list args;
    va_start(args, fmt);
    std::vfprintf(stderr, fmt, args);
    va_end(args);
    std::fprintf(stderr, "\n");
}
static void* dlopen(const char* name, int) {
    const wchar_t* dll = nullptr;
    if (std::strncmp(name, "libavfilter.so", 14) == 0) dll = L"avfilter-11.dll";
    else if (std::strncmp(name, "libavutil.so", 12) == 0) dll = L"avutil-60.dll";
    else if (std::strncmp(name, "libswresample.so", 16) == 0) dll = L"swresample-6.dll";
    if (!dll) return nullptr;
    HMODULE self = nullptr;
    if (!GetModuleHandleExW(GET_MODULE_HANDLE_EX_FLAG_FROM_ADDRESS | GET_MODULE_HANDLE_EX_FLAG_UNCHANGED_REFCOUNT,
        reinterpret_cast<LPCWSTR>(&dlopen), &self)) return nullptr;
    wchar_t path[32768];
    const DWORD n = GetModuleFileNameW(self, path, static_cast<DWORD>(sizeof(path) / sizeof(*path)));
    if (!n || n >= sizeof(path) / sizeof(*path)) return nullptr;
    wchar_t* slash = std::wcsrchr(path, L'\\');
    if (!slash) return nullptr;
    slash[1] = 0;
    if (std::wcslen(path) + std::wcslen(dll) >= sizeof(path) / sizeof(*path)) return nullptr;
    std::wcscat(path, dll);
    return reinterpret_cast<void*>(LoadLibraryExW(path, nullptr, LOAD_LIBRARY_SEARCH_DLL_LOAD_DIR | LOAD_LIBRARY_SEARCH_DEFAULT_DIRS));
}
static void* dlsym(void* lib, const char* name) {
    return reinterpret_cast<void*>(GetProcAddress(reinterpret_cast<HMODULE>(lib), name));
}
static void dlclose(void* lib) { if (lib) FreeLibrary(reinterpret_cast<HMODULE>(lib)); }
#else
#include <android/log.h>
#include <dlfcn.h>
#endif
#include <cstdint>
#include <cmath>
#include <memory>
#include <new>
#include <vector>
#include <deque>
#include <string>
#include <sstream>
#include <algorithm>
#include <cstdio>
#include "libavfilter/avfilter.h"
#include "libavfilter/buffersrc.h"
#include "libavfilter/buffersink.h"
#include "libavutil/frame.h"
#include "libavutil/channel_layout.h"
#include "libavutil/error.h"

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
    static thread_local std::vector<float> output;
    output.resize(static_cast<size_t>(length));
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
            if (sample > 0.8912509f) sample = 0.8912509f;
            if (sample < -0.8912509f) sample = -0.8912509f;
        }
        output[static_cast<size_t>(i)] = sample;
    }
    env->ReleasePrimitiveArrayCritical(input, const_cast<jfloat*>(data), JNI_ABORT);
    jfloatArray result = env->NewFloatArray(length);
    if (result == nullptr) return nullptr;
    env->SetFloatArrayRegion(result, 0, length, output.data());
    return result;
}

// FFmpegKit 8.1.9 ships these libraries, but they are resolved at runtime so
// an unavailable/incompatible package fails closed instead of loading a fake DSP.
struct FilterGraph {
    void* filterLib = nullptr;
    void* utilLib = nullptr;
    AVFilterGraph* graph = nullptr;
    AVFilterContext* source = nullptr;
    AVFilterContext* sink = nullptr;
    AVFilterGraph* (*graphAlloc)() = nullptr;
    void (*graphFree)(AVFilterGraph**) = nullptr;
    const AVFilter* (*getFilter)(const char*) = nullptr;
    int (*createFilter)(AVFilterContext**, const AVFilter*, const char*, const char*, void*, AVFilterGraph*) = nullptr;
    int (*link)(AVFilterContext*, unsigned, AVFilterContext*, unsigned) = nullptr;
    int (*configureGraph)(AVFilterGraph*, void*) = nullptr;
    int (*sendCommand)(AVFilterGraph*, const char*, const char*, const char*, char*, int, int) = nullptr;
    int (*addFrame)(AVFilterContext*, AVFrame*) = nullptr;
    int (*getFrame)(AVFilterContext*, AVFrame*) = nullptr;
    AVFrame* (*frameAlloc)() = nullptr;
    void (*frameFree)(AVFrame**) = nullptr;
    void (*frameUnref)(AVFrame*) = nullptr;
    int (*frameGetBuffer)(AVFrame*, int) = nullptr;
    void (*layoutDefault)(AVChannelLayout*, int) = nullptr;
    int sampleRate = 0;
    int channels = 0;
    std::string filterSpec;
    std::vector<std::string> stageNames;
    std::vector<std::string> stageFilters;
    std::deque<float> outputFifo;
    std::vector<float> scratch;
    AVFrame* inFrame = nullptr;
    AVFrame* outFrame = nullptr;
    jint destLength = 0;
    jint lastConsumed = 0;
    jint lastStatus = 0;
    static constexpr size_t kMaxFifoSamples = 384000 * 2;
    static constexpr jint kStatusOk = 0;
    static constexpr jint kStatusNeedOutput = 1;
    static constexpr jint kStatusNeedInput = 2;
    static constexpr jint kStatusErrorBeforeConsume = 3;
    static constexpr jint kStatusErrorAfterConsume = 4;

    template <typename T> bool symbol(void* lib, const char* name, T& target) {
        target = reinterpret_cast<T>(dlsym(lib, name));
        return target != nullptr;
    }
    bool open(int rate, int count, const std::string& filterSpec) {
        if (rate < 8000 || rate > 384000 || (count != 1 && count != 2) || filterSpec.size() > 16384) return false;
        filterLib = dlopen("libavfilter.so", RTLD_NOW | RTLD_LOCAL);
        utilLib = dlopen("libavutil.so", RTLD_NOW | RTLD_LOCAL);
        if (!filterLib || !utilLib) return false;
        if (!symbol(filterLib, "avfilter_graph_alloc", graphAlloc) ||
            !symbol(filterLib, "avfilter_graph_free", graphFree) ||
            !symbol(filterLib, "avfilter_get_by_name", getFilter) ||
            !symbol(filterLib, "avfilter_graph_create_filter", createFilter) ||
            !symbol(filterLib, "avfilter_link", link) ||
            !symbol(filterLib, "avfilter_graph_config", configureGraph) ||
            !symbol(filterLib, "avfilter_graph_send_command", sendCommand) ||
            !symbol(filterLib, "av_buffersrc_add_frame", addFrame) ||
            !symbol(filterLib, "av_buffersink_get_frame", getFrame) ||
            !symbol(utilLib, "av_frame_alloc", frameAlloc) ||
            !symbol(utilLib, "av_frame_free", frameFree) ||
            !symbol(utilLib, "av_frame_unref", frameUnref) ||
            !symbol(utilLib, "av_frame_get_buffer", frameGetBuffer) ||
            !symbol(utilLib, "av_channel_layout_default", layoutDefault)) return false;
        graph = graphAlloc();
        if (!graph) return false;
        char args[256];
        std::snprintf(args, sizeof(args), "time_base=1/%d:sample_rate=%d:sample_fmt=flt:channel_layout=%s",
                      rate, rate, count == 1 ? "mono" : "stereo");
        if (createFilter(&source, getFilter("abuffer"), "source", args, nullptr, graph) < 0) return false;
        AVFilterContext* previous = source;
        std::stringstream stages(filterSpec);
        std::string stage;
        int stageIndex = 0;
        stageNames.clear();
        stageFilters.clear();
        while (std::getline(stages, stage, ';')) {
            if (stage.empty()) continue;
            const auto openParen = stage.find('(');
            const auto closeParen = stage.rfind(')');
            if (openParen == std::string::npos || closeParen <= openParen) {
                __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Invalid filter stage: %s", stage.c_str());
                return false;
            }
            const std::string filterName = stage.substr(0, openParen);
            const std::string filterArgs = stage.substr(openParen + 1, closeParen - openParen - 1);
            const AVFilter* filter = getFilter(filterName.c_str());
            if (!filter) {
                __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Filter unavailable: %s", filterName.c_str());
                return false;
            }
            AVFilterContext* next = nullptr;
            const std::string instanceName = "stage_" + std::to_string(stageIndex++);
            const int createResult = createFilter(&next, filter, instanceName.c_str(), filterArgs.c_str(), nullptr, graph);
            if (createResult < 0 || link(previous, 0, next, 0) < 0) {
                __android_log_print(ANDROID_LOG_ERROR, kLogTag, "Filter failed: %s args=%s result=%d", filterName.c_str(), filterArgs.c_str(), createResult);
                return false;
            }
            stageNames.push_back(instanceName);
            stageFilters.push_back(filterName);
            previous = next;
        }
        if (createFilter(&sink, getFilter("abuffersink"), "sink", nullptr, nullptr, graph) < 0 ||
            link(previous, 0, sink, 0) < 0 || configureGraph(graph, nullptr) < 0) return false;
        sampleRate = rate;
        channels = count;
        this->filterSpec = filterSpec;
        return true;
    }
    void reset() {
        outputFifo.clear();
        if (graph && graphFree) graphFree(&graph);
        graph = nullptr;
        source = nullptr;
        sink = nullptr;
        if (filterLib) dlclose(filterLib);
        if (utilLib) dlclose(utilLib);
        filterLib = nullptr;
        utilLib = nullptr;
        if (sampleRate > 0 && channels > 0) open(sampleRate, channels, filterSpec);
    }
    ~FilterGraph() {
        if (inFrame && frameFree) frameFree(&inFrame);
        if (outFrame && frameFree) frameFree(&outFrame);
        if (graph && graphFree) graphFree(&graph);
        if (filterLib) dlclose(filterLib);
        if (utilLib) dlclose(utilLib);
    }
    jfloatArray run(JNIEnv* env, jfloatArray input, jfloatArray dest = nullptr) {
        destLength = dest != nullptr ? -1 : 0;
        lastConsumed = 0;
        lastStatus = kStatusErrorBeforeConsume;
        if (!input || !graph) return nullptr;
        const jsize length = env->GetArrayLength(input);
        if (length <= 0 || length % channels != 0) return nullptr;
        if (!inFrame) inFrame = frameAlloc();
        if (!outFrame) outFrame = frameAlloc();
        AVFrame* in = inFrame;
        AVFrame* out = outFrame;
        if (!in || !out) return nullptr;
        in->format = AV_SAMPLE_FMT_FLT;
        in->sample_rate = sampleRate;
        in->nb_samples = length / channels;
        const int expectedFrames = in->nb_samples;
        layoutDefault(&in->ch_layout, channels);
        jfloatArray result = nullptr;
        if (frameGetBuffer(in, 0) >= 0) {
            env->GetFloatArrayRegion(input, 0, length, reinterpret_cast<jfloat*>(in->data[0]));
            const int addResult = addFrame(source, in);
            int getResult = addResult >= 0 ? 0 : -1;
            bool pullFailed = false;
            if (addResult >= 0) lastConsumed = expectedFrames * channels;
            while (addResult >= 0 && getResult >= 0) {
                getResult = getFrame(sink, out);
                if (getResult == AVERROR(EAGAIN) || getResult == AVERROR_EOF) break;
                if (getResult < 0) {
                    pullFailed = true;
                    break;
                }
                if (out->format != AV_SAMPLE_FMT_FLT || out->sample_rate != sampleRate ||
                    out->ch_layout.nb_channels != channels || !out->data[0]) {
                    frameUnref(out);
                    pullFailed = true;
                    break;
                }
                const auto* samples = reinterpret_cast<const float*>(out->data[0]);
                for (int i = 0; i < out->nb_samples * channels; ++i) outputFifo.push_back(samples[i]);
                frameUnref(out);
            }
            if (!env->ExceptionCheck() && addResult >= 0) {
                const bool overflow = outputFifo.size() > kMaxFifoSamples;
                if (overflow) {
                    __android_log_print(ANDROID_LOG_ERROR, kLogTag, "graph output FIFO overflow: %zu", outputFifo.size());
                }
                const size_t count = outputFifo.size();
                scratch.resize(count);
                for (size_t i = 0; i < count; ++i) {
                    scratch[i] = outputFifo.front();
                    outputFifo.pop_front();
                }
                if (dest != nullptr) {
                    const jsize capacity = env->GetArrayLength(dest);
                    const jsize alignedCapacity = capacity - (capacity % channels);
                    const jsize written = std::min(alignedCapacity, static_cast<jsize>(count));
                    if (written > 0) env->SetFloatArrayRegion(dest, 0, written, scratch.data());
                    for (size_t i = static_cast<size_t>(written); i < count; ++i) outputFifo.push_back(scratch[i]);
                    destLength = written;
                    if (overflow || pullFailed) lastStatus = kStatusErrorAfterConsume;
                    else if (!outputFifo.empty()) lastStatus = kStatusNeedOutput;
                    else if (written == 0) lastStatus = kStatusNeedInput;
                    else lastStatus = kStatusOk;
                } else {
                    result = env->NewFloatArray(static_cast<jsize>(count));
                    if (result && count > 0) env->SetFloatArrayRegion(result, 0, static_cast<jsize>(count), scratch.data());
                    lastStatus = (overflow || pullFailed) ? kStatusErrorAfterConsume : kStatusOk;
                }
            } else {
                lastStatus = addResult >= 0 ? kStatusErrorAfterConsume : kStatusErrorBeforeConsume;
                __android_log_print(ANDROID_LOG_ERROR, kLogTag, "graph output failed add=%d get=%d frames=%d expected=%d", addResult, getResult, out->nb_samples, expectedFrames);
            }
        }
        frameUnref(in);
        frameUnref(out);
        if (dest != nullptr) return destLength >= 0 ? dest : nullptr;
        return result;
    }

    jint drainInto(JNIEnv* env, jfloatArray dest) {
        if (!dest) return 0;
        const jsize capacity = env->GetArrayLength(dest);
        const jsize alignedCapacity = channels > 0 ? capacity - (capacity % channels) : capacity;
        const jsize written = std::min(alignedCapacity, static_cast<jsize>(outputFifo.size()));
        if (written <= 0) return 0;
        scratch.resize(static_cast<size_t>(written));
        for (jsize i = 0; i < written; ++i) {
            scratch[static_cast<size_t>(i)] = outputFifo.front();
            outputFifo.pop_front();
        }
        env->SetFloatArrayRegion(dest, 0, written, scratch.data());
        destLength = written;
        lastConsumed = 0;
        lastStatus = outputFifo.empty() ? kStatusOk : kStatusNeedOutput;
        return written;
    }


    jfloatArray drain(JNIEnv* env) {
        if (!graph || !source || !sink) return nullptr;
        const int endResult = addFrame(source, nullptr);
        if (endResult < 0) return nullptr;
        AVFrame* out = frameAlloc();
        if (!out) return nullptr;
        while (true) {
            const int getResult = getFrame(sink, out);
            if (getResult == AVERROR(EAGAIN) || getResult == AVERROR_EOF) break;
            if (getResult < 0) break;
            if (out->format == AV_SAMPLE_FMT_FLT && out->sample_rate == sampleRate &&
                out->ch_layout.nb_channels == channels && out->data[0]) {
                const auto* samples = reinterpret_cast<const float*>(out->data[0]);
                for (int i = 0; i < out->nb_samples * channels; ++i) outputFifo.push_back(samples[i]);
            }
            frameUnref(out);
        }
        frameFree(&out);
        if (outputFifo.empty()) return env->NewFloatArray(0);
        if (outputFifo.size() > kMaxFifoSamples) return nullptr;
        const size_t count = outputFifo.size();
        scratch.resize(count);
        for (size_t i = 0; i < count; ++i) { scratch[i] = outputFifo.front(); outputFifo.pop_front(); }
        jfloatArray result = env->NewFloatArray(static_cast<jsize>(count));
        if (result) env->SetFloatArrayRegion(result, 0, static_cast<jsize>(count), scratch.data());
        return result;
    }

    bool applySpec(const std::string& spec) {
        std::vector<std::string> nextStages;
        std::stringstream stages(spec);
        std::string stage;
        while (std::getline(stages, stage, ';')) if (!stage.empty()) nextStages.push_back(stage);
        if (nextStages.size() != stageFilters.size()) return false;
        for (size_t i = 0; i < nextStages.size(); ++i) {
            const auto openParen = nextStages[i].find('(');
            const auto closeParen = nextStages[i].rfind(')');
            if (openParen == std::string::npos || closeParen <= openParen) return false;
            const std::string filterName = nextStages[i].substr(0, openParen);
            const std::string filterArgs = nextStages[i].substr(openParen + 1, closeParen - openParen - 1);
            if (filterName != stageFilters[i]) return false;
            if (!applyStage(stageNames[i], filterName, filterArgs)) return false;
        }
        return true;
    }

    int updateStatus(const std::string& nextSpec) {
        if (!graph || !sendCommand) return 0;
        const std::string previous = filterSpec;
        if (applySpec(nextSpec)) {
            filterSpec = nextSpec;
            return 2;
        }
        if (applySpec(previous)) return 1;
        if (graph && graphFree) graphFree(&graph);
        graph = nullptr;
        source = nullptr;
        sink = nullptr;
        return 0;
    }

    bool update(const std::string& nextSpec) {
        return updateStatus(nextSpec) == 2;
    }

    bool applyStage(const std::string& target, const std::string& filterName, const std::string& args) {
        auto send = [&](const char* cmd, const std::string& arg) {
            return sendCommand(graph, target.c_str(), cmd, arg.c_str(), nullptr, 0, 0) >= 0;
        };
        auto valueAfter = [&](const std::string& key) -> std::string {
            const auto pos = args.find(key);
            if (pos == std::string::npos) return {};
            const auto start = pos + key.size();
            const auto end = args.find(':', start);
            return args.substr(start, end == std::string::npos ? std::string::npos : end - start);
        };
        if (filterName == "volume") return send("volume", valueAfter("volume="));
        if (filterName == "equalizer") return send("g", valueAfter("g=")) && send("f", valueAfter("f=")) && send("width", valueAfter("width="));
        if (filterName == "bass" || filterName == "treble") {
            const std::string width = valueAfter("w=");
            return send("g", valueAfter("g=")) && send("f", valueAfter("f=")) && (width.empty() || send("w", width));
        }
        if (filterName == "lowpass" || filterName == "highpass") return send("f", valueAfter("f=")) && send("width", valueAfter("width="));
        if (filterName == "bandreject") return send("f", valueAfter("f=")) && send("w", valueAfter("w="));
        if (filterName == "acompressor") return send("threshold", valueAfter("threshold=")) && send("ratio", valueAfter("ratio="));
        if (filterName == "extrastereo") return send("m", valueAfter("m="));
        if (filterName == "alimiter" || filterName == "aformat" || filterName == "adynamicequalizer") return true;
        return send("g", valueAfter("g="));
    }
};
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

extern "C" JNIEXPORT jlong JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeCreateFilterGraph(
    JNIEnv* env, jclass, jint sample_rate, jint channels, jstring filter_spec) {
    if (filter_spec == nullptr) return 0;
    const char* chars = env->GetStringUTFChars(filter_spec, nullptr);
    if (chars == nullptr) return 0;
    const std::string spec(chars);
    env->ReleaseStringUTFChars(filter_spec, chars);
    auto graph = std::make_unique<FilterGraph>();
    if (!graph->open(sample_rate, channels, spec)) return 0;
    return reinterpret_cast<jlong>(graph.release());
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeProcessFilterGraph(
    JNIEnv* env, jclass, jlong handle, jfloatArray input) {
    if (!handle) return nullptr;
    return reinterpret_cast<FilterGraph*>(handle)->run(env, input);
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeProcessFilterGraphInto(
    JNIEnv* env, jclass, jlong handle, jfloatArray input, jfloatArray output) {
    if (!handle || output == nullptr) return -1;
    auto* graph = reinterpret_cast<FilterGraph*>(handle);
    if (graph->run(env, input, output) == nullptr) return -1;
    return graph->destLength;
}

extern "C" JNIEXPORT jintArray JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeProcessFilterGraphStatus(
    JNIEnv* env, jclass, jlong handle, jfloatArray input, jfloatArray output) {
    jint values[3] = {0, 0, 3};
    if (handle && output != nullptr) {
        auto* graph = reinterpret_cast<FilterGraph*>(handle);
        graph->run(env, input, output);
        values[0] = graph->destLength < 0 ? 0 : graph->destLength;
        values[1] = graph->lastConsumed;
        values[2] = graph->lastStatus;
    }
    jintArray result = env->NewIntArray(3);
    if (result) env->SetIntArrayRegion(result, 0, 3, values);
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeDrainFilterGraphInto(
    JNIEnv* env, jclass, jlong handle, jfloatArray output) {
    if (!handle || output == nullptr) return 0;
    return reinterpret_cast<FilterGraph*>(handle)->drainInto(env, output);
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeDrainFilterGraph(
    JNIEnv* env, jclass, jlong handle) {
    if (!handle) return nullptr;
    return reinterpret_cast<FilterGraph*>(handle)->drain(env);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeUpdateFilterGraph(
    JNIEnv* env, jclass, jlong handle, jstring filter_spec) {
    if (!handle || filter_spec == nullptr) return JNI_FALSE;
    const char* chars = env->GetStringUTFChars(filter_spec, nullptr);
    if (chars == nullptr) return JNI_FALSE;
    const std::string spec(chars);
    env->ReleaseStringUTFChars(filter_spec, chars);
    return reinterpret_cast<FilterGraph*>(handle)->update(spec) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeUpdateFilterGraphStatus(
    JNIEnv* env, jclass, jlong handle, jstring filter_spec) {
    if (!handle || filter_spec == nullptr) return 0;
    const char* chars = env->GetStringUTFChars(filter_spec, nullptr);
    if (chars == nullptr) return 0;
    const std::string spec(chars);
    env->ReleaseStringUTFChars(filter_spec, chars);
    return reinterpret_cast<FilterGraph*>(handle)->updateStatus(spec);
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeReleaseFilterGraph(
    JNIEnv*, jclass, jlong handle) {
    delete reinterpret_cast<FilterGraph*>(handle);
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_equalizer_ffmpeg_FfmpegNative_nativeResetFilterGraph(
    JNIEnv*, jclass, jlong handle) {
    if (handle) reinterpret_cast<FilterGraph*>(handle)->reset();
}
