#include <jni.h>
#include <algorithm>
#include <cstdint>
#include "lame.h"

namespace {
lame_t fromHandle(jlong handle) {
    return reinterpret_cast<lame_t>(static_cast<intptr_t>(handle));
}

void throwIllegalState(JNIEnv* env, const char* message) {
    jclass type = env->FindClass("java/lang/IllegalStateException");
    if (type != nullptr) env->ThrowNew(type, message);
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_dev_noloquideus_nothingplayer_download_LameEncoder_nativeInit(
        JNIEnv* env, jobject, jint sampleRate, jint channels, jint quality) {
    if (sampleRate <= 0 || (channels != 1 && channels != 2)) {
        throwIllegalState(env, "Unsupported PCM format");
        return 0;
    }
    lame_t lame = lame_init();
    if (lame == nullptr) {
        throwIllegalState(env, "Unable to initialize LAME");
        return 0;
    }
    lame_set_in_samplerate(lame, sampleRate);
    lame_set_num_channels(lame, channels);
    lame_set_mode(lame, channels == 1 ? MONO : JOINT_STEREO);
    lame_set_VBR(lame, vbr_default);
    lame_set_VBR_q(lame, std::clamp(static_cast<int>(quality), 0, 9));
    lame_set_bWriteVbrTag(lame, 0);
    if (lame_init_params(lame) < 0) {
        lame_close(lame);
        throwIllegalState(env, "Unsupported LAME parameters");
        return 0;
    }
    return static_cast<jlong>(reinterpret_cast<intptr_t>(lame));
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_noloquideus_nothingplayer_download_LameEncoder_nativeEncode(
        JNIEnv* env, jobject, jlong handle, jshortArray pcmArray,
        jint samplesPerChannel, jbyteArray outputArray) {
    lame_t lame = fromHandle(handle);
    if (lame == nullptr || samplesPerChannel < 0) {
        throwIllegalState(env, "LAME encoder is closed");
        return 0;
    }
    const jsize pcmLength = env->GetArrayLength(pcmArray);
    const jsize outputLength = env->GetArrayLength(outputArray);
    jshort* pcm = env->GetShortArrayElements(pcmArray, nullptr);
    jbyte* output = env->GetByteArrayElements(outputArray, nullptr);
    if (pcm == nullptr || output == nullptr) {
        if (pcm != nullptr) env->ReleaseShortArrayElements(pcmArray, pcm, JNI_ABORT);
        if (output != nullptr) env->ReleaseByteArrayElements(outputArray, output, 0);
        throwIllegalState(env, "Unable to access encoder buffers");
        return 0;
    }
    const int channels = lame_get_num_channels(lame);
    int written = -1;
    if (samplesPerChannel * channels <= pcmLength) {
        written = channels == 1
            ? lame_encode_buffer(lame, pcm, pcm, samplesPerChannel,
                reinterpret_cast<unsigned char*>(output), outputLength)
            : lame_encode_buffer_interleaved(lame, pcm, samplesPerChannel,
                reinterpret_cast<unsigned char*>(output), outputLength);
    }
    env->ReleaseShortArrayElements(pcmArray, pcm, JNI_ABORT);
    env->ReleaseByteArrayElements(outputArray, output, 0);
    if (written < 0) {
        throwIllegalState(env, "LAME encoding failed");
        return 0;
    }
    return written;
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_noloquideus_nothingplayer_download_LameEncoder_nativeFlush(
        JNIEnv* env, jobject, jlong handle, jbyteArray outputArray) {
    lame_t lame = fromHandle(handle);
    if (lame == nullptr) {
        throwIllegalState(env, "LAME encoder is closed");
        return 0;
    }
    const jsize outputLength = env->GetArrayLength(outputArray);
    jbyte* output = env->GetByteArrayElements(outputArray, nullptr);
    if (output == nullptr) return 0;
    const int written = lame_encode_flush(
        lame, reinterpret_cast<unsigned char*>(output), outputLength);
    env->ReleaseByteArrayElements(outputArray, output, 0);
    if (written < 0) {
        throwIllegalState(env, "LAME flush failed");
        return 0;
    }
    return written;
}

extern "C" JNIEXPORT void JNICALL
Java_dev_noloquideus_nothingplayer_download_LameEncoder_nativeClose(
        JNIEnv*, jobject, jlong handle) {
    lame_t lame = fromHandle(handle);
    if (lame != nullptr) lame_close(lame);
}
