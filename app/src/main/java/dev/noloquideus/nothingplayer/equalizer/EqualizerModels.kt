package dev.noloquideus.nothingplayer.equalizer

enum class EqualizerPreset { FLAT, BASS, VOCAL, ROCK, ELECTRONIC, NOTHING_EARBUDS, SPEAKER, WIRED_HEADPHONES, BLUETOOTH, USB_DAC, CUSTOM }

enum class ParametricFilterType { BELL, LOW_SHELF, HIGH_SHELF, LOW_PASS, HIGH_PASS, NOTCH }

data class EqualizerSettings(
    val enabled: Boolean = false,
    /** Selects the platform AudioFX effect instead of the in-process DSP. */
    val androidAudioFx: Boolean = false,
    val parametric: Boolean = false,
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
)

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
