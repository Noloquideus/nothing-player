package dev.noloquideus.nothingplayer.glyph

data class GlyphFrame(
    val width: Int,
    val height: Int,
    val brightness: List<Float>,
    val nativeProfile: GlyphPhoneProfile? = null,
) {
    init {
        require(width > 0 && height > 0)
        require(brightness.size == width * height)
    }

    fun asBrightnessArray(intensity: Float): IntArray = IntArray(brightness.size) { index ->
        (brightness[index].coerceIn(0f, 1f) * intensity.coerceIn(0f, 1f) * 255f).toInt()
    }

    companion object {
        fun blank(size: Int = 13) = GlyphFrame(size, size, List(size * size) { 0f })
        fun eventPulse(size: Int = 13): GlyphFrame {
            val center = (size - 1) / 2f
            return GlyphFrame(size, size, List(size * size) { index ->
                val x = index % size
                val y = index / size
                val distance = kotlin.math.hypot(x - center, y - center)
                (1f - kotlin.math.abs(distance - center) / 1.4f).coerceIn(0f, 1f)
            })
        }
    }
}
