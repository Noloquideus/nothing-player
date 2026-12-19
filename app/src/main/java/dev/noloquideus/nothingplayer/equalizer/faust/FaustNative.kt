package dev.noloquideus.nothingplayer.equalizer.faust

internal object FaustNative {
    private val loaded = runCatching { System.loadLibrary("nothing_faust_dsp"); true }.getOrDefault(false)
    fun create(sampleRate: Int): Long = if (loaded) runCatching { nativeCreate(sampleRate) }.getOrDefault(0L) else 0L
    fun setParameters(handle: Long, preampDb: Float, limiter: Boolean) { if (handle != 0L) nativeSetParameters(handle, preampDb, limiter) }
    fun process(handle: Long, pcm: FloatArray, channels: Int): FloatArray? =
        if (handle != 0L) runCatching { nativeProcess(handle, pcm, channels) }.getOrNull() else null
    fun release(handle: Long) { if (handle != 0L) nativeRelease(handle) }
    private external fun nativeCreate(sampleRate: Int): Long
    private external fun nativeSetParameters(handle: Long, preampDb: Float, limiter: Boolean)
    private external fun nativeProcess(handle: Long, input: FloatArray, channels: Int): FloatArray?
    private external fun nativeRelease(handle: Long)
}
