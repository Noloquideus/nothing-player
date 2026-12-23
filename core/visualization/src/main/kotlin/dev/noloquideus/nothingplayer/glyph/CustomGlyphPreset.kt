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
) {
    fun normalized(): CustomGlyphPreset? {
        if (id.isBlank() || mask.size != MATRIX_CELLS) return null
        return copy(
            name = name.trim().ifBlank { "Custom preset" }.take(MAX_NAME_LENGTH),
            mask = mask.map { it.coerceIn(0f, 1f) },
            sensitivity = sensitivity.coerceIn(0.05f, 1f),
            smoothing = smoothing.coerceIn(0f, 0.95f),
        )
    }

    companion object {
        const val MATRIX_SIZE = 13
        const val MATRIX_CELLS = MATRIX_SIZE * MATRIX_SIZE
        private const val MAX_NAME_LENGTH = 32

        fun blank(id: String, name: String = "Custom preset") = CustomGlyphPreset(
            id = id,
            name = name,
            mask = List(MATRIX_CELLS) { 0f },
        )
    }
}
