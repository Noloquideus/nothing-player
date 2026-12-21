package dev.noloquideus.nothingplayer.equalizer

/** JNI bridge to the pinned upstream SotF Rust plugin. */
internal object SotfRustNative {
    private val loaded = runCatching { System.loadLibrary("nothing_sotf_bridge"); true }.getOrDefault(false)

    fun isLoaded(): Boolean = loaded

    @Synchronized fun create(sampleRate: Int, channels: Int): Long =
        if (loaded) runCatching { nativeCreate(sampleRate, channels) }.getOrDefault(0L) else 0L

    @Synchronized fun setGain(handle: Long, gainDb: Float): Boolean =
        handle != 0L && runCatching { nativeSetGain(handle, gainDb) }.getOrDefault(false)

    @Synchronized fun setOptions(handle: Long, limiter: Boolean, width: Float,
        loudness: Boolean = false, compressor: Boolean = false, thresholdDb: Float = -18f, ratio: Float = 2f,
        dynamicBass: Boolean = false): Boolean =
        handle != 0L && runCatching { nativeSetOptions(handle, limiter, width, loudness, compressor, thresholdDb, ratio, dynamicBass) }.getOrDefault(false)

    @Synchronized fun setEq(handle: Long, bands: FloatArray, bassBoostDb: Float = 0f, clarity: Boolean = false): Boolean =
        handle != 0L && runCatching { nativeSetEq(handle, bands, bassBoostDb, clarity) }.getOrDefault(false)

    @Synchronized fun process(handle: Long, pcm: FloatArray): FloatArray? =
        if (handle != 0L) runCatching { nativeProcess(handle, pcm) }.getOrNull() else null

    @Synchronized fun processInto(handle: Long, pcm: FloatArray, output: FloatArray): Int =
        if (handle != 0L) runCatching { nativeProcessInto(handle, pcm, output) }.getOrDefault(-1) else -1

    @Synchronized fun release(handle: Long) {
        if (handle != 0L) nativeRelease(handle)
    }

    @Synchronized fun reset(handle: Long) {
        if (handle != 0L) nativeReset(handle)
    }

    private external fun nativeCreate(sampleRate: Int, channels: Int): Long
    private external fun nativeSetGain(handle: Long, gainDb: Float): Boolean
    private external fun nativeSetOptions(handle: Long, limiter: Boolean, width: Float,
        loudness: Boolean, compressor: Boolean, thresholdDb: Float, ratio: Float, dynamicBass: Boolean): Boolean
    private external fun nativeSetEq(handle: Long, bands: FloatArray, bassBoostDb: Float, clarity: Boolean): Boolean
    private external fun nativeProcess(handle: Long, pcm: FloatArray): FloatArray?
    private external fun nativeProcessInto(handle: Long, pcm: FloatArray, output: FloatArray): Int
    private external fun nativeRelease(handle: Long)
    private external fun nativeReset(handle: Long)
}
