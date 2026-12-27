package dev.noloquideus.nothingplayer.glyph

import kotlinx.serialization.Serializable

enum class GlyphReaction { STATIC, BEAT, BASS, SPECTRUM, WAVE, PULSE }

@Serializable
data class CustomGlyphPreset(
    val id: String,
    val name: String,
    val mask: List<Float>,
    val reaction: GlyphReaction = GlyphReaction.PULSE,
    val sensitivity: Float = 0.75f,
    val smoothing: Float = 0.35f,
    /** Null is the original portable 13x13 preset format. */
    val phoneProfile: GlyphPhoneProfile? = null,
) {
    val editorProfile: GlyphPhoneProfile get() = phoneProfile ?: GlyphPhoneProfile.DEFAULT
    fun supports(profile: GlyphPhoneProfile): Boolean = phoneProfile == null || phoneProfile == profile

    fun previewFrame(gain: Float = 1f): GlyphFrame {
        val profile = editorProfile
        return GlyphFrame(if (profile.isMatrix) profile.matrixSide else profile.zoneCount,
            if (profile.isMatrix) profile.matrixSide else 1, mask.map { it * gain }, phoneProfile)
    }

    fun normalized(): CustomGlyphPreset? {
        if (id.isBlank() || mask.size != editorProfile.cellCount) return null
        return copy(
            name = name.trim().ifBlank { "Custom preset" }.take(MAX_NAME_LENGTH),
            mask = mask.map { if (it.isFinite()) it.coerceIn(0f, 1f) else 0f },
            sensitivity = sensitivity.coerceIn(0.05f, 1f),
            smoothing = smoothing.coerceIn(0f, 0.95f),
        )
    }

    companion object {
        const val MATRIX_SIZE = 13
        const val MATRIX_CELLS = MATRIX_SIZE * MATRIX_SIZE
        private const val MAX_NAME_LENGTH = 32

        fun blank(id: String, name: String = "Custom preset", phoneProfile: GlyphPhoneProfile? = null) = CustomGlyphPreset(
            id = id,
            name = name,
            mask = List(phoneProfile?.cellCount ?: MATRIX_CELLS) { 0f },
            phoneProfile = phoneProfile,
        )
    }
}
