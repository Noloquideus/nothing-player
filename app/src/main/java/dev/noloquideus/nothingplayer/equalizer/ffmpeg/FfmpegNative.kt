package dev.noloquideus.nothingplayer.equalizer.ffmpeg

import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.toFfmpegFilterSpec

/**
 * JNI access to FFmpegKit's native libswresample and realtime libavfilter graph.
 * This does not invoke FFmpegKit's command runner or yt-dlp.
 */
object FfmpegNative {
    const val UPDATE_GRAPH_INVALID = 0
    const val UPDATE_ROLLBACK_OK = 1
    const val UPDATE_APPLIED = 2

    private val libraryLoaded = runCatching {
        System.loadLibrary("nothing_ffmpeg")
        true
    }.getOrDefault(false)

    fun isAvailable(): Boolean = libraryLoaded && runCatching { nativeIsAvailable() }.getOrDefault(false)

    fun resample(
        pcm: FloatArray,
        inputSampleRate: Int,
        outputSampleRate: Int,
        channels: Int,
        outputFramesCapacity: Int,
    ): FloatArray? {
        if (!libraryLoaded) return null
        return runCatching {
            nativeResample(pcm, inputSampleRate, outputSampleRate, channels, outputFramesCapacity)
        }.getOrNull()
    }

    fun process(pcm: FloatArray, channels: Int, preampDb: Float, limiterEnabled: Boolean): FloatArray? {
        if (!libraryLoaded) return null
        return runCatching { nativeProcess(pcm, channels, preampDb, limiterEnabled) }.getOrNull()
    }

    fun createFilterGraph(sampleRate: Int, channels: Int, filterSpec: String): Long {
        require(filterSpec.length <= 16_384) { "FFmpeg filter graph is too large" }
        return if (libraryLoaded) runCatching { nativeCreateFilterGraph(sampleRate, channels, filterSpec) }.getOrDefault(0L) else 0L
    }

    fun processFilterGraph(handle: Long, pcm: FloatArray): FloatArray? =
        if (libraryLoaded && handle != 0L) runCatching { nativeProcessFilterGraph(handle, pcm) }.getOrNull() else null

    fun processFilterGraphInto(handle: Long, pcm: FloatArray, output: FloatArray): Int =
        if (libraryLoaded && handle != 0L) runCatching { nativeProcessFilterGraphInto(handle, pcm, output) }.getOrDefault(-1) else -1

    fun drainFilterGraph(handle: Long): FloatArray? =
        if (libraryLoaded && handle != 0L) runCatching { nativeDrainFilterGraph(handle) }.getOrNull() else null

    fun updateFilterGraph(handle: Long, settings: EqualizerSettings, channels: Int): Boolean {
        if (!libraryLoaded || handle == 0L) return false
        return updateFilterGraphSpec(handle, settings.toFfmpegFilterSpec(channels))
    }


    fun updateFilterGraphStatus(handle: Long, settings: EqualizerSettings, channels: Int): Int {
        if (!libraryLoaded || handle == 0L) return UPDATE_GRAPH_INVALID
        return runCatching { nativeUpdateFilterGraphStatus(handle, settings.toFfmpegFilterSpec(channels)) }.getOrDefault(UPDATE_GRAPH_INVALID)
    }


    fun updateFilterGraphSpec(handle: Long, spec: String): Boolean {
        if (!libraryLoaded || handle == 0L) return false
        return runCatching { nativeUpdateFilterGraph(handle, spec) }.getOrDefault(false)
    }

    fun releaseFilterGraph(handle: Long) {
        if (libraryLoaded && handle != 0L) runCatching { nativeReleaseFilterGraph(handle) }
    }

    fun resetFilterGraph(handle: Long) {
        if (libraryLoaded && handle != 0L) runCatching { nativeResetFilterGraph(handle) }
    }

    private external fun nativeCreateFilterGraph(sampleRate: Int, channels: Int, filterSpec: String): Long
    private external fun nativeProcessFilterGraph(handle: Long, pcm: FloatArray): FloatArray?
    private external fun nativeProcessFilterGraphInto(handle: Long, pcm: FloatArray, output: FloatArray): Int
    private external fun nativeDrainFilterGraph(handle: Long): FloatArray?
    private external fun nativeUpdateFilterGraph(handle: Long, filterSpec: String): Boolean
    private external fun nativeUpdateFilterGraphStatus(handle: Long, filterSpec: String): Int
    private external fun nativeReleaseFilterGraph(handle: Long)
    private external fun nativeResetFilterGraph(handle: Long)

    private external fun nativeIsAvailable(): Boolean

    private external fun nativeResample(
        pcm: FloatArray,
        inputSampleRate: Int,
        outputSampleRate: Int,
        channels: Int,
        outputFramesCapacity: Int,
    ): FloatArray?

    private external fun nativeProcess(
        pcm: FloatArray,
        channels: Int,
        preampDb: Float,
        limiterEnabled: Boolean,
    ): FloatArray?
}
