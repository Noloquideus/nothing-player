package dev.noloquideus.nothingplayer.glyph

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sin

sealed interface RecognitionGlyphState {
    data object Preparing : RecognitionGlyphState
    data class Listening(
        val progress: Float,
        val level: Float,
        val levels: List<Float> = emptyList(),
    ) : RecognitionGlyphState
    data object Fingerprinting : RecognitionGlyphState
    data object Matching : RecognitionGlyphState
    data object Aggregating : RecognitionGlyphState
    data object Found : RecognitionGlyphState
    data object Ambiguous : RecognitionGlyphState
    data object NoMatch : RecognitionGlyphState
    data object Failed : RecognitionGlyphState
    data object Cancelled : RecognitionGlyphState
}

/** Pure, monochrome 13x13 renderer. Animation time is supplied by the coordinator. */
internal object RecognitionGlyphRenderer {
    private const val SIZE = 13
    private val found = listOf(
        ".............", ".............", "..........#..", ".........##..", "........##...",
        ".......##....", "..#...##.....", "..##.##......", "...###.......", "....#........",
        ".............", ".............", ".............",
    )
    private val failed = listOf(
        ".............", ".............", "..#.......#..", "...#.....#...", "....#...#....",
        ".....#.#.....", "......#......", ".....#.#.....", "....#...#....",
        "...#.....#...", "..#.......#..", ".............", ".............",
    )

    fun render(state: RecognitionGlyphState, elapsedMs: Long = 0L): GlyphFrame {
        val cells = List(SIZE * SIZE) { index ->
            val x = index % SIZE
            val y = index / SIZE
            when (state) {
                RecognitionGlyphState.Preparing -> centerPulse(x, y, elapsedMs)
                is RecognitionGlyphState.Listening -> listening(x, y, state, elapsedMs)
                RecognitionGlyphState.Fingerprinting -> fingerprinting(x, y, elapsedMs)
                RecognitionGlyphState.Matching -> matching(x, y, elapsedMs)
                RecognitionGlyphState.Aggregating -> centerPulse(x, y, elapsedMs)
                RecognitionGlyphState.Found -> if (found[y][x] == '#' && x <= (elapsedMs / 45L).toInt()) 0.8f else 0f
                RecognitionGlyphState.Ambiguous -> if (y == 6 && x in 4..8 && x != 6) 0.6f else 0f
                RecognitionGlyphState.NoMatch -> if (y == 6 && x in 3..(3 + elapsedMs / 90L).toInt().coerceAtMost(9)) 0.6f else 0f
                RecognitionGlyphState.Failed -> if (failed[y][x] == '#' && y <= (elapsedMs / 45L).toInt()) 0.65f else 0f
                RecognitionGlyphState.Cancelled -> if (x == 6 && y == 6 && elapsedMs < 120) (0.4f * (1f - elapsedMs / 120f)) else 0f
            }
        }
        return GlyphFrame(SIZE, SIZE, cells)
    }

    private fun listening(x: Int, y: Int, state: RecognitionGlyphState.Listening, elapsedMs: Long): Float {
        val distance = hypot((x - 6).toFloat(), (y - 6).toFloat())
        if (abs(distance - 5.2f) < 0.55f) {
            val angle = (atan2((y - 6).toDouble(), (x - 6).toDouble()) + PI / 2 + 2 * PI) % (2 * PI)
            val phase = (elapsedMs.coerceAtLeast(0L) % 1_500L) / 1_500.0 * 2.0 * PI
            val distanceFromPhase = ((phase - angle + 2.0 * PI) % (2.0 * PI))
            val movingHighlight = (1.0 - (distanceFromPhase / (PI * .7)).coerceIn(0.0, 1.0)).toFloat()
            val progressRing = if (angle / (2 * PI) <= state.progress.coerceIn(0f, 1f)) .62f else .08f
            return (progressRing + movingHighlight * .32f).coerceIn(0f, .9f)
        }
        if (x !in 3..9) return 0f
        val level = (state.levels.getOrNull(x - 3) ?: state.level).coerceIn(0f, 1f)
        if (!level.isFinite()) return 0f
        val phase = sin(elapsedMs.coerceAtLeast(0L) * 2 * PI / 620.0 + x * .9).toFloat()
        val animatedLevel = (level * .72f + ((phase + 1f) * .14f)).coerceIn(0f, 1f)
        val height = if (animatedLevel < 0.04f) 0 else (animatedLevel * 4f).toInt().coerceIn(1, 4)
        return if (height > 0 && abs(y - 6) <= height) {
            (.45f + animatedLevel * .4f).coerceIn(.45f, .9f)
        } else 0f
    }

    private fun matching(x: Int, y: Int, elapsedMs: Long): Float {
        val distance = hypot((x - 6).toFloat(), (y - 6).toFloat())
        if (abs(distance - 5.2f) < 0.55f) {
            val angle = (atan2((y - 6).toDouble(), (x - 6).toDouble()) + PI / 2 + 2 * PI) % (2 * PI)
            val phase = ((elapsedMs.coerceAtLeast(0L) % 1_600L) / 1_600.0) * 2 * PI
            val behind = (phase - angle + 2 * PI) % (2 * PI)
            return if (behind < PI * 0.8) (0.25 + 0.55 * (1 - behind / (PI * 0.8))).toFloat() else 0.06f
        }
        return if (y == 6 && x in 3..9) 0.35f else 0f
    }

    private fun fingerprinting(x: Int, y: Int, elapsedMs: Long): Float {
        val scan = ((elapsedMs.coerceAtLeast(0L) / 110L) % SIZE).toInt()
        return when {
            x == scan && y in 2..10 -> 0.65f
            y == 6 && x in 3..9 -> 0.25f
            else -> 0f
        }
    }

    private fun centerPulse(x: Int, y: Int, elapsedMs: Long): Float {
        val distance = hypot((x - 6).toFloat(), (y - 6).toFloat())
        val pulse = (0.35 + 0.18 * sin(elapsedMs.coerceAtLeast(0L) * 2 * PI / 1_500)).toFloat()
        return if (distance <= 1.5f) pulse else 0f
    }
}
