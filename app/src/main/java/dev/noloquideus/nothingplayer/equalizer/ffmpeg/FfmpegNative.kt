package dev.noloquideus.nothingplayer.equalizer.ffmpeg

/**
 * Very small JNI surface for the native FFmpeg adapter.
 *
 * This deliberately does not call FFmpegKit.execute or the yt-dlp command
 * wrapper. The native implementation resolves libswresample and calls its PCM
 * API directly.
 */
internal object FfmpegNative {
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
