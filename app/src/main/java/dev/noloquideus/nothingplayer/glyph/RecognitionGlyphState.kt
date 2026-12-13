package dev.noloquideus.nothingplayer.glyph

sealed interface RecognitionGlyphState {
    data class Listening(val progress: Float, val level: Float) : RecognitionGlyphState
    data object Matching : RecognitionGlyphState
    data object Found : RecognitionGlyphState
    data object NoMatch : RecognitionGlyphState
    data object Failed : RecognitionGlyphState
}

internal object RecognitionGlyphRenderer {
    fun render(state: RecognitionGlyphState): GlyphFrame {
        val cells = List(13 * 13) { index ->
            val x = index % 13
            val y = index / 13
            when (state) {
                is RecognitionGlyphState.Listening -> {
                    val litColumns = (state.progress.coerceIn(0f, 1f) * 13).toInt()
                    val height = 1 + (state.level.coerceIn(0f, 1f) * 5).toInt()
                    if (x < litColumns && kotlin.math.abs(y - 6) <= height) 0.75f else 0f
                }
                RecognitionGlyphState.Matching -> if ((x + y) % 4 == 0) 0.55f else 0f
                RecognitionGlyphState.Found -> if (x == y || x + y == 12) 0.8f else 0f
                RecognitionGlyphState.NoMatch -> if (y == 6 && x in 3..9) 0.6f else 0f
                RecognitionGlyphState.Failed -> if ((x == y || x + y == 12) && x in 3..9) 0.6f else 0f
            }
        }
        return GlyphFrame(13, 13, cells)
    }
}
