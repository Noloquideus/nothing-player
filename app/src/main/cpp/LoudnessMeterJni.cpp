#include <jni.h>
#include <cmath>
#include <cstdint>
#include <limits>
#include "ebur128.h"

namespace {
ebur128_state* stateFrom(jlong handle) {
    return reinterpret_cast<ebur128_state*>(static_cast<intptr_t>(handle));
}

void throwState(JNIEnv* env, const char* message) {
    jclass exception = env->FindClass("java/lang/IllegalStateException");
    if (exception != nullptr) env->ThrowNew(exception, message);
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_dev_noloquideus_nothingplayer_dna_NativeLoudnessMeter_createNative(
    JNIEnv* env, jobject, jint sampleRate, jint channels) {
    if (sampleRate <= 0 || channels < 1 || channels > 2) {
        throwState(env, "Loudness meter supports mono and stereo PCM only");
        return 0;
    }
    const int mode = EBUR128_MODE_I | EBUR128_MODE_LRA | EBUR128_MODE_TRUE_PEAK;
    ebur128_state* state = ebur128_init(static_cast<unsigned int>(channels),
                                       static_cast<unsigned long>(sampleRate), mode);
    if (state == nullptr) {
        throwState(env, "Loudness meter could not initialize");
        return 0;
    }
    return static_cast<jlong>(reinterpret_cast<intptr_t>(state));
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_dna_NativeLoudnessMeter_addNative(
    JNIEnv* env, jobject, jlong handle, jfloatArray samples, jint frames) {
    ebur128_state* state = stateFrom(handle);
    if (state == nullptr || frames < 0 || samples == nullptr ||
        env->GetArrayLength(samples) < static_cast<jsize>(frames * state->channels)) {
        throwState(env, "Invalid loudness PCM block");
        return;
    }
    jfloat* data = env->GetFloatArrayElements(samples, nullptr);
    if (data == nullptr) return;
    const int result = ebur128_add_frames_float(state, data, static_cast<size_t>(frames));
    env->ReleaseFloatArrayElements(samples, data, JNI_ABORT);
    if (result != EBUR128_SUCCESS) throwState(env, "Loudness PCM block failed");
}

extern "C" JNIEXPORT jdoubleArray JNICALL
Java_dev_noloquideus_nothingplayer_dna_NativeLoudnessMeter_finishNative(
    JNIEnv* env, jobject, jlong handle) {
    ebur128_state* state = stateFrom(handle);
    if (state == nullptr) {
        throwState(env, "Loudness meter is closed");
        return nullptr;
    }
    const double unavailable = std::numeric_limits<double>::quiet_NaN();
    jdouble values[3] = {unavailable, unavailable, unavailable};
    if (ebur128_loudness_global(state, &values[0]) != EBUR128_SUCCESS) values[0] = unavailable;
    double peak = 0.0;
    for (unsigned int channel = 0; channel < state->channels; ++channel) {
        double value = 0.0;
        if (ebur128_true_peak(state, channel, &value) == EBUR128_SUCCESS && value > peak) peak = value;
    }
    if (peak > 0.0) values[1] = 20.0 * std::log10(peak);
    if (ebur128_loudness_range(state, &values[2]) != EBUR128_SUCCESS) values[2] = unavailable;
    jdoubleArray result = env->NewDoubleArray(3);
    if (result != nullptr) env->SetDoubleArrayRegion(result, 0, 3, values);
    return result;
}

extern "C" JNIEXPORT jdoubleArray JNICALL
Java_dev_noloquideus_nothingplayer_dna_NativeLoudnessMeter_snapshotNative(
    JNIEnv* env, jobject, jlong handle) {
    ebur128_state* state = stateFrom(handle);
    if (state == nullptr) {
        throwState(env, "Loudness meter is closed");
        return nullptr;
    }
    const double unavailable = std::numeric_limits<double>::quiet_NaN();
    jdouble values[4] = {unavailable, unavailable, unavailable, unavailable};
    if (ebur128_loudness_momentary(state, &values[0]) != EBUR128_SUCCESS) values[0] = unavailable;
    if (ebur128_loudness_shortterm(state, &values[1]) != EBUR128_SUCCESS) values[1] = unavailable;
    if (ebur128_loudness_global(state, &values[2]) != EBUR128_SUCCESS) values[2] = unavailable;
    double peak = 0.0;
    for (unsigned int channel = 0; channel < state->channels; ++channel) {
        double value = 0.0;
        if (ebur128_true_peak(state, channel, &value) == EBUR128_SUCCESS && value > peak) peak = value;
    }
    if (peak > 0.0) values[3] = 20.0 * std::log10(peak);
    jdoubleArray result = env->NewDoubleArray(4);
    if (result != nullptr) env->SetDoubleArrayRegion(result, 0, 4, values);
    return result;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_dna_NativeLoudnessMeter_closeNative(
    JNIEnv*, jobject, jlong handle) {
    ebur128_state* state = stateFrom(handle);
    if (state != nullptr) ebur128_destroy(&state);
}
