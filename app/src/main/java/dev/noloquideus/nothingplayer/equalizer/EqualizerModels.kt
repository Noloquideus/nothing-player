package dev.noloquideus.nothingplayer.equalizer

enum class EqualizerPreset { FLAT, BASS, VOCAL, ROCK, ELECTRONIC, NOTHING_EARBUDS, SPEAKER, WIRED_HEADPHONES, BLUETOOTH, USB_DAC, CUSTOM }

enum class ParametricFilterType { BELL, LOW_SHELF, HIGH_SHELF, LOW_PASS, HIGH_PASS, NOTCH }

/**
 * The selected EQ implementation.
 *
 * The two legacy booleans remain in [EqualizerSettings] on purpose: they are
 * part of the existing DataStore and per-track model contract. This enum is a
 * type-safe view over the currently supported engines and can be introduced
 * without invalidating old settings or serialized track profiles.
 */
enum class AudioEngineType(
    val storageKey: String,
    val implemented: Boolean,
    val displayName: String,
) {
    NOTHING_DSP("nothing_dsp", true, "Nothing DSP"),
    ANDROID_AUDIO_FX("android_audio_fx", true, "Android AudioFX"),
    FFMPEG_AUDIO_ENGINE("ffmpeg_audio_engine", true, "FFmpeg Audio Engine"),
    FIR_CONVOLUTION_ENGINE("fir_convolution_engine", true, "FIR / Convolution Engine"),
    FAUST_DSP_ENGINE("faust_dsp_engine", true, "FAUST DSP Engine"),
    SOTF_DSP_ENGINE("sotf_dsp_engine", true, "SotF DSP Engine"),
    ;

    val maxFilters: Int
        get() = if (this == FAUST_DSP_ENGINE) 32 else 64

    companion object {
        fun fromStorageKey(value: String?): AudioEngineType? =
            entries.firstOrNull { it.storageKey == value }

        fun fromLegacy(androidAudioFx: Boolean, @Suppress("UNUSED_PARAMETER") parametric: Boolean = false): AudioEngineType =
            if (androidAudioFx) ANDROID_AUDIO_FX else NOTHING_DSP
    }
}

data class EqualizerSettings(
    val enabled: Boolean = false,
    /** Selects the platform AudioFX effect instead of the in-process DSP. */
    val androidAudioFx: Boolean = false,
    /** Nothing DSP owns the full effect chain; keep it enabled by default. */
    val parametric: Boolean = true,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val gains: List<Float> = List(10) { 0f },
    val frequenciesHz: List<Float> = DEFAULT_FREQUENCIES_HZ,
    val q: List<Float> = List(10) { 1f },
    val filterTypes: List<ParametricFilterType> = List(10) { ParametricFilterType.BELL },
    val bandEnabled: List<Boolean> = List(10) { true },
    val preampDb: Float = 0f,
    val bassBoostDb: Float = 0f,
    val loudnessEnabled: Boolean = false,
    val dynamicBassEnabled: Boolean = false,
    val clarityEnabled: Boolean = false,
    val compressorEnabled: Boolean = false,
    val compressorThresholdDb: Float = -18f,
    val compressorRatio: Float = 2f,
    val stereoWidth: Float = 1f,
    val limiterEnabled: Boolean = true,
    val selectedEngine: AudioEngineType = AudioEngineType.NOTHING_DSP,
    /** Runtime-only external FIR kernel; stored separately from Eq presets. */
    val externalImpulse: ConvolutionImpulseResponse? = null,
) {
    /** Typed engine view. Legacy flags remain the source of truth for compatibility. */
    val engine: AudioEngineType
        get() = selectedEngine

    val engineEffectsAvailable: Boolean
        get() = engine.implemented

    /** Returns a copy using the legacy representation understood by old code. */
    fun withEngine(value: AudioEngineType): EqualizerSettings = when (value) {
        AudioEngineType.NOTHING_DSP -> copy(androidAudioFx = false, parametric = true, selectedEngine = value)
        AudioEngineType.ANDROID_AUDIO_FX -> copy(androidAudioFx = true, parametric = false, selectedEngine = value)
        AudioEngineType.FFMPEG_AUDIO_ENGINE -> copy(androidAudioFx = false, parametric = false, selectedEngine = value)
        AudioEngineType.FIR_CONVOLUTION_ENGINE -> copy(androidAudioFx = false, parametric = false, selectedEngine = value)
        AudioEngineType.FAUST_DSP_ENGINE -> copy(androidAudioFx = false, parametric = false, selectedEngine = value)
        AudioEngineType.SOTF_DSP_ENGINE -> copy(androidAudioFx = false, parametric = false, selectedEngine = value)
        else -> this
    }
}

internal fun EqualizerSettings.structureValidationError(maxFilters: Int = 64): String? {
    val sizes = listOf(gains.size, frequenciesHz.size, q.size, filterTypes.size, bandEnabled.size)
    if (sizes.any { it != gains.size }) return "EQ filter arrays have different lengths"
    if (gains.size > maxFilters) return "EQ chain has ${gains.size} filters; the selected backend supports at most $maxFilters"
    if (frequenciesHz.any { !it.isFinite() || it < 20f }) return "EQ contains a frequency outside the Nyquist range"
    if (q.any { !it.isFinite() || it !in .1f..10f }) return "EQ contains an invalid Q factor"
    if (gains.any { !it.isFinite() || it !in -1f..1f }) return "EQ contains an invalid gain"
    if (!preampDb.isFinite() || preampDb !in -12f..6f) return "EQ contains an invalid preamp"
    if (!bassBoostDb.isFinite() || bassBoostDb !in 0f..12f) return "EQ contains an invalid bass boost"
    if (!stereoWidth.isFinite() || stereoWidth !in 0f..2f) return "EQ contains an invalid stereo width"
    if (!compressorThresholdDb.isFinite() || compressorThresholdDb !in -60f..0f) return "EQ contains an invalid compressor threshold"
    if (!compressorRatio.isFinite() || compressorRatio < 1f) return "EQ contains an invalid compressor ratio"
    return null
}


internal fun EqualizerSettings.runtimeValidationError(sampleRate: Int, maxFilters: Int = 64): String? {
    structureValidationError(maxFilters)?.let { return it }
    if (frequenciesHz.any { it >= sampleRate / 2f }) return "EQ contains a frequency outside the Nyquist range"
    return null
}


internal fun EqualizerSettings.acceptedForRuntime(sampleRate: Int, maxFilters: Int = engine.maxFilters): EqualizerSettings {
    if (structureValidationError(maxFilters) != null) return copy(enabled = false)
    val nyquist = sampleRate / 2f
    return copy(bandEnabled = bandEnabled.mapIndexed { index, enabled -> enabled && frequenciesHz[index] < nyquist })
}

val DEFAULT_FREQUENCIES_HZ = listOf(31f, 62f, 125f, 250f, 500f, 1_000f, 2_000f, 4_000f, 8_000f, 16_000f)

fun EqualizerPreset.defaultGains(): List<Float> = when (this) {
    EqualizerPreset.FLAT -> List(10) { 0f }
    EqualizerPreset.BASS -> listOf(0.9f, 0.8f, 0.7f, 0.5f, 0.3f, 0.1f, -0.1f, -0.2f, -0.2f, -0.2f)
    EqualizerPreset.VOCAL -> listOf(-0.2f, -0.1f, 0.1f, 0.4f, 0.7f, 0.8f, 0.7f, 0.5f, 0.2f, 0.1f)
    EqualizerPreset.ROCK -> listOf(0.6f, 0.5f, 0.3f, 0.1f, -0.1f, 0.2f, 0.4f, 0.6f, 0.7f, 0.7f)
    EqualizerPreset.ELECTRONIC -> listOf(0.7f, 0.6f, 0.4f, 0.1f, -0.2f, 0.2f, 0.4f, 0.6f, 0.8f, 0.8f)
    EqualizerPreset.NOTHING_EARBUDS -> listOf(0.3f, 0.2f, 0.1f, 0f, -0.1f, 0.1f, 0.2f, 0.2f, 0.1f, 0f)
    EqualizerPreset.SPEAKER -> listOf(0.5f, 0.4f, 0.2f, 0f, -0.1f, 0.3f, 0.4f, 0.2f, 0f, -0.1f)
    EqualizerPreset.WIRED_HEADPHONES -> listOf(0.1f, 0.1f, 0f, -0.1f, -0.1f, 0f, 0.1f, 0.1f, 0f, -0.1f)
    EqualizerPreset.BLUETOOTH -> listOf(0.2f, 0.1f, 0f, 0f, -0.1f, 0.1f, 0.2f, 0.1f, 0f, -0.1f)
    EqualizerPreset.USB_DAC -> List(10) { 0f }
    EqualizerPreset.CUSTOM -> List(10) { 0f }
}

/** Compact only truly inert bands; a zero-gain notch/pass filter is still audible. */
internal fun EqualizerSettings.withoutNeutralBands(): EqualizerSettings {
    if (listOf(frequenciesHz.size, q.size, filterTypes.size, bandEnabled.size).any { it != gains.size }) return this
    val keep = gains.indices.filter { bandEnabled[it] && (filterTypes[it] != ParametricFilterType.BELL || gains[it] != 0f) }
    return copy(gains = keep.map(gains::get), frequenciesHz = keep.map(frequenciesHz::get),
        q = keep.map(q::get), filterTypes = keep.map(filterTypes::get), bandEnabled = keep.map(bandEnabled::get))
}
