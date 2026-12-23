package dev.noloquideus.nothingplayer.progress

enum class ProgressSegmentStyle { FULL, DOT, SQUARE }
enum class ProgressBarStyle { EQUALIZER, WAVEFORM, RADIAL, LINE, RECTANGLE }
enum class ProgressReactionMode { OFF, PLAYED, ALL }

const val DEFAULT_PROGRESS_COLOR = 0xFFFF101B.toInt()
const val PROGRESS_THEME_ACCENT = 0

fun progressIntensity(value: Float): Float = if (value.isFinite()) value.coerceIn(.5f, 2f) else 1f
fun parseProgressColor(hex: String): Int? {
    val digits = hex.trim().removePrefix("#")
    return if (digits.length == 6 && digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) digits.toIntOrNull(16)?.or(0xFF000000.toInt()) else null
}

data class ProgressBarSettings(
    val useGlobal: Boolean = true,
    val segmentStyle: ProgressSegmentStyle = ProgressSegmentStyle.DOT,
    val barStyle: ProgressBarStyle = ProgressBarStyle.WAVEFORM,
    val intensity: Float = 1f,
    val colorArgb: Int = DEFAULT_PROGRESS_COLOR,
    val reactionMode: ProgressReactionMode = ProgressReactionMode.PLAYED,
)
