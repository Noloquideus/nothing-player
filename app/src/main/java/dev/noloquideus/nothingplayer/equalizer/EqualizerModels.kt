package dev.noloquideus.nothingplayer.equalizer

enum class EqualizerPreset { FLAT, BASS, VOCAL, ROCK, ELECTRONIC, CUSTOM }

data class EqualizerSettings(
    val enabled: Boolean = true,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val gains: List<Float> = List(5) { 0f },
)
