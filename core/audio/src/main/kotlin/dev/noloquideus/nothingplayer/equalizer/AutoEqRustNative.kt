package dev.noloquideus.nothingplayer.equalizer

/** Upstream AutoEQ optimizer for measured response curves, run on a worker thread. */
object AutoEqRustNative {
    private val loaded = runCatching { NativeLibraryLoader.load("nothing_sotf_bridge"); true }.getOrDefault(false)

    enum class Target { HEADPHONES, SPEAKER, ROOM }

    data class Options(
        val filterCount: Int = 10,
        val maxBoostDb: Float = 12f,
        val sampleRate: Int = 48_000,
        val target: Target = Target.SPEAKER,
        val maxEvaluations: Int = 1_000,
    )

    /** Compatibility overload for callers that use the default optimizer profile. */
    fun optimize(frequenciesHz: FloatArray, measuredDb: FloatArray): FloatArray? =
        optimize(frequenciesHz, measuredDb, Options())

    /** Returns frequency, gain in dB, Q triplets; null when input is unsupported. */
    fun optimize(frequenciesHz: FloatArray, measuredDb: FloatArray, options: Options = Options()): FloatArray? =
        if (loaded) runCatching {
            nativeOptimize(
                frequenciesHz,
                measuredDb,
                options.filterCount.coerceIn(1, 16),
                // The current DSP representation stores at most +12 dB per
                // filter. Never optimize a curve that playback will clip.
                options.maxBoostDb.coerceIn(1f, 12f),
                options.sampleRate.coerceIn(8_000, 192_000),
                options.target.ordinal,
                options.maxEvaluations.coerceIn(100, 10_000),
            )
        }.getOrNull() else null

    private external fun nativeOptimize(
        frequenciesHz: FloatArray,
        measuredDb: FloatArray,
        filterCount: Int,
        maxBoostDb: Float,
        sampleRate: Int,
        target: Int,
        maxEvaluations: Int,
    ): FloatArray?
}
