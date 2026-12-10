package dev.noloquideus.nothingplayer.equalizer

enum class EqualizerPreset { FLAT, BASS, VOCAL, ROCK, ELECTRONIC, NOTHING_EARBUDS, SPEAKER, CUSTOM }

data class EqualizerSettings(
    val enabled: Boolean = true,
    val parametric: Boolean = false,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val gains: List<Float> = List(10) { 0f },
)
