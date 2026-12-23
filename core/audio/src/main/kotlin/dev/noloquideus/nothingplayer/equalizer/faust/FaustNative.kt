package dev.noloquideus.nothingplayer.equalizer.faust

import dev.noloquideus.nothingplayer.equalizer.NativeLibraryLoader

import dev.noloquideus.nothingplayer.equalizer.DEFAULT_FREQUENCIES_HZ
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.ParametricFilterType

object FaustNative {
    private val loaded = runCatching { NativeLibraryLoader.load("nothing_faust_dsp"); true }.getOrDefault(false)
    fun create(sampleRate: Int): Long = if (loaded) runCatching { nativeCreate(sampleRate) }.getOrDefault(0L) else 0L
    fun setParameters(handle: Long, preampDb: Float, limiter: Boolean) { if (handle != 0L) nativeSetParameters(handle, preampDb, limiter) }
    fun setChain(handle: Long, settings: EqualizerSettings): Boolean {
        if (handle == 0L) return false
        if (settings.gains.size > 32) return false
        val bands = FloatArray(settings.gains.size * 5)
        for (index in settings.gains.indices) {
            val base = index * 5
            bands[base] = settings.frequenciesHz.getOrElse(index) { DEFAULT_FREQUENCIES_HZ[index] }
            bands[base + 1] = settings.gains[index] * 12f
            bands[base + 2] = settings.q.getOrElse(index) { 1f }
            bands[base + 3] = settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL }.ordinal.toFloat()
            bands[base + 4] = if (settings.bandEnabled.getOrElse(index) { true } && (settings.gains[index] != 0f || settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL } != ParametricFilterType.BELL)) 1f else 0f
        }
        return runCatching {
            nativeSetChain(
                handle,
                bands,
                settings.bassBoostDb,
                settings.loudnessEnabled,
                settings.dynamicBassEnabled,
                settings.clarityEnabled,
                settings.compressorEnabled,
                settings.compressorThresholdDb,
                settings.compressorRatio,
                settings.stereoWidth,
            )
        }.getOrDefault(false)
    }
    fun process(handle: Long, pcm: FloatArray, channels: Int): FloatArray? =
        if (handle != 0L) runCatching { nativeProcess(handle, pcm, channels) }.getOrNull() else null
    fun processInto(handle: Long, pcm: FloatArray, output: FloatArray, channels: Int): Int =
        if (handle != 0L) runCatching { nativeProcessInto(handle, pcm, output, channels) }.getOrDefault(-1) else -1
    fun drain(handle: Long, channels: Int): FloatArray? =
        if (handle != 0L) runCatching { nativeDrain(handle, channels) }.getOrNull() else null
    fun latencySamples(handle: Long): Int =
        if (handle != 0L) runCatching { nativeLatencySamples(handle) }.getOrDefault(0) else 0
    fun reset(handle: Long) { if (handle != 0L) runCatching { nativeReset(handle) } }
    fun release(handle: Long) { if (handle != 0L) nativeRelease(handle) }
    private external fun nativeCreate(sampleRate: Int): Long
    private external fun nativeSetParameters(handle: Long, preampDb: Float, limiter: Boolean)
    private external fun nativeSetChain(
        handle: Long,
        bands: FloatArray,
        bassBoostDb: Float,
        loudness: Boolean,
        dynamicBass: Boolean,
        clarity: Boolean,
        compressor: Boolean,
        compressorThresholdDb: Float,
        compressorRatio: Float,
        stereoWidth: Float,
    ): Boolean
    private external fun nativeProcess(handle: Long, input: FloatArray, channels: Int): FloatArray?
    private external fun nativeProcessInto(handle: Long, input: FloatArray, output: FloatArray, channels: Int): Int
    private external fun nativeDrain(handle: Long, channels: Int): FloatArray?
    private external fun nativeLatencySamples(handle: Long): Int
    private external fun nativeReset(handle: Long)
    private external fun nativeRelease(handle: Long)
}
