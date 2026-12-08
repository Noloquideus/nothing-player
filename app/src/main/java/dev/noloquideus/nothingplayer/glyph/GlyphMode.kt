package dev.noloquideus.nothingplayer.glyph

enum class GlyphMode { BEAT, BASS, WAVE, SPECTRUM, PULSE, VU_METER, RIPPLE, STARFIELD, DUAL_BARS }

data class GlyphSettings(
    val mode: GlyphMode = GlyphMode.BEAT,
    val intensity: Float = 0.75f,
    val enabled: Boolean = true,
    val batterySaver: Boolean = true,
    val nightMode: Boolean = true,
    val nightIntensity: Float = 0.35f,
)
