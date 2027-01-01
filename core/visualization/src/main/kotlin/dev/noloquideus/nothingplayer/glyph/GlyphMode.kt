package dev.noloquideus.nothingplayer.glyph

enum class GlyphMode {
    BEAT, BASS, WAVE, SPECTRUM, PULSE, VU_METER, RIPPLE, STARFIELD, DUAL_BARS,
    HEARTBEAT, VINYL, BLACK_HOLE, RAIN, FIREWORKS, DNA, EQUALIZER, PROGRESS, BASS_DROP,
}

data class GlyphSettings(
    val mode: GlyphMode = GlyphMode.BEAT,
    val customPresetId: String? = null,
    val intensity: Float = 0.75f,
    val batterySaver: Boolean = true,
    val nightMode: Boolean = true,
    val nightIntensity: Float = 0.35f,
    val phoneProfile: GlyphPhoneProfile = GlyphPhoneProfile.DEFAULT,
    val autoPhoneProfile: Boolean = true,
)
