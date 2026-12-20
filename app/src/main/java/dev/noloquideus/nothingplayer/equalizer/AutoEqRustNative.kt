package dev.noloquideus.nothingplayer.equalizer

/** Upstream AutoEQ optimizer for measured response curves, run on a worker thread. */
internal object AutoEqRustNative {
    private val loaded = runCatching { System.loadLibrary("nothing_sotf_bridge"); true }.getOrDefault(false)

    /** Returns frequency, gain in dB, Q triplets; null when input is unsupported. */
    fun optimize(frequenciesHz: FloatArray, measuredDb: FloatArray): FloatArray? =
        if (loaded) runCatching { nativeOptimize(frequenciesHz, measuredDb) }.getOrNull() else null

    private external fun nativeOptimize(frequenciesHz: FloatArray, measuredDb: FloatArray): FloatArray?
}
