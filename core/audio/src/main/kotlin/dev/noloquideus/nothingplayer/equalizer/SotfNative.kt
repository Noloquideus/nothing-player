package dev.noloquideus.nothingplayer.equalizer

/** JNI surface for the standalone realtime SotF-compatible plugin graph. */
internal object SotfNative {
    private val loaded = runCatching { NativeLibraryLoader.load("nothing_sotf_dsp"); true }.getOrDefault(false)
    fun configure(sampleRate: Int, channels: Int) { if (loaded) runCatching { nativeConfigure(sampleRate, channels) } }
    fun process(
        pcm: FloatArray,
        channels: Int,
        preampDb: Float,
        limiter: Boolean,
        stereoWidth: Float,
        bassBoostDb: Float,
        loudness: Boolean,
        dynamicBass: Boolean,
        clarity: Boolean,
        compressor: Boolean,
        compressorThresholdDb: Float,
        compressorRatio: Float,
    ): FloatArray? = if (loaded) runCatching {
        nativeProcess(pcm, channels, preampDb, limiter, stereoWidth, bassBoostDb, loudness,
            dynamicBass, clarity, compressor, compressorThresholdDb, compressorRatio)
    }.getOrNull() else null
    fun processInto(
        pcm: FloatArray,
        output: FloatArray,
        channels: Int,
        preampDb: Float,
        limiter: Boolean,
        stereoWidth: Float,
        bassBoostDb: Float,
        loudness: Boolean,
        dynamicBass: Boolean,
        clarity: Boolean,
        compressor: Boolean,
        compressorThresholdDb: Float,
        compressorRatio: Float,
    ): Int = if (loaded) runCatching {
        nativeProcessInto(pcm, output, channels, preampDb, limiter, stereoWidth, bassBoostDb, loudness,
            dynamicBass, clarity, compressor, compressorThresholdDb, compressorRatio)
    }.getOrDefault(-1) else -1
    fun reset() { if (loaded) runCatching { nativeReset() } }
    private external fun nativeConfigure(sampleRate: Int, channels: Int)
    private external fun nativeProcess(
        pcm: FloatArray, channels: Int, preampDb: Float, limiter: Boolean,
        stereoWidth: Float, bassBoostDb: Float, loudness: Boolean, dynamicBass: Boolean,
        clarity: Boolean, compressor: Boolean, compressorThresholdDb: Float, compressorRatio: Float,
    ): FloatArray?
    private external fun nativeProcessInto(
        pcm: FloatArray, output: FloatArray, channels: Int, preampDb: Float, limiter: Boolean,
        stereoWidth: Float, bassBoostDb: Float, loudness: Boolean, dynamicBass: Boolean,
        clarity: Boolean, compressor: Boolean, compressorThresholdDb: Float, compressorRatio: Float,
    ): Int
    private external fun nativeReset()
}
