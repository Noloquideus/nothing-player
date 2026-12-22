package dev.noloquideus.nothingplayer.equalizer

/** Capability reflects the device descriptor until an actual session is configured. */
enum class AudioFxDynamicsSupport(val available: Boolean) {
    AVAILABLE(true), UNAVAILABLE(false)
}

/** The system EQ receives the sampled tonal response, not the software DSP's preamp. */
internal fun audioFxToneResponseDb(settings: EqualizerSettings, frequencyHz: Float): Float =
    FrequencyResponseCalculator.responseDb(settings.copy(parametric = true, preampDb = 0f), frequencyHz)

internal data class AudioFxCompressionBand(
    val cutoffHz: Float,
    val ratio: Float,
    val thresholdDb: Float,
    val makeupDb: Float,
)

/** Plan for native two-band DynamicsProcessing; bass adaptation is limited to the low band. */
internal data class AudioFxDynamicsPlan(
    val preampDb: Float,
    val compressionEnabled: Boolean,
    val limiterEnabled: Boolean,
    val bands: List<AudioFxCompressionBand>,
) {
    val needed: Boolean get() = preampDb != 0f || compressionEnabled || limiterEnabled

    companion object {
        fun from(settings: EqualizerSettings): AudioFxDynamicsPlan {
            val ratio = if (settings.compressorEnabled) settings.compressorRatio.coerceIn(1f, 6f) else 1f
            val threshold = if (settings.compressorEnabled) settings.compressorThresholdDb.coerceIn(-36f, 0f) else 0f
            val adaptive = settings.dynamicBassEnabled
            return AudioFxDynamicsPlan(
                settings.preampDb.coerceIn(-12f, 6f),
                settings.compressorEnabled || adaptive,
                settings.limiterEnabled,
                listOf(
                    AudioFxCompressionBand(160f, if (adaptive) maxOf(1.5f, ratio) else ratio,
                        if (adaptive) minOf(-26f, threshold) else threshold, if (adaptive) 3f else 0f),
                    AudioFxCompressionBand(20_000f, ratio, threshold, 0f),
                ),
            )
        }
    }
}
