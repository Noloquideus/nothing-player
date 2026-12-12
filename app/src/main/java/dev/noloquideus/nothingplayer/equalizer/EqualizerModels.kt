package dev.noloquideus.nothingplayer.equalizer

enum class EqualizerPreset { FLAT, BASS, VOCAL, ROCK, ELECTRONIC, NOTHING_EARBUDS, SPEAKER, CUSTOM }

data class EqualizerSettings(
    val enabled: Boolean = true,
    val parametric: Boolean = false,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val gains: List<Float> = List(10) { 0f },
)

fun EqualizerPreset.defaultGains(): List<Float> = when (this) {
    EqualizerPreset.FLAT -> List(10) { 0f }
    EqualizerPreset.BASS -> listOf(0.9f, 0.8f, 0.7f, 0.5f, 0.3f, 0.1f, -0.1f, -0.2f, -0.2f, -0.2f)
    EqualizerPreset.VOCAL -> listOf(-0.2f, -0.1f, 0.1f, 0.4f, 0.7f, 0.8f, 0.7f, 0.5f, 0.2f, 0.1f)
    EqualizerPreset.ROCK -> listOf(0.6f, 0.5f, 0.3f, 0.1f, -0.1f, 0.2f, 0.4f, 0.6f, 0.7f, 0.7f)
    EqualizerPreset.ELECTRONIC -> listOf(0.7f, 0.6f, 0.4f, 0.1f, -0.2f, 0.2f, 0.4f, 0.6f, 0.8f, 0.8f)
    EqualizerPreset.NOTHING_EARBUDS -> listOf(0.3f, 0.2f, 0.1f, 0f, -0.1f, 0.1f, 0.2f, 0.2f, 0.1f, 0f)
    EqualizerPreset.SPEAKER -> listOf(0.5f, 0.4f, 0.2f, 0f, -0.1f, 0.3f, 0.4f, 0.2f, 0f, -0.1f)
    EqualizerPreset.CUSTOM -> List(10) { 0f }
}
