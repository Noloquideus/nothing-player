package dev.noloquideus.nothingplayer.glyph

import kotlin.math.sqrt

/** Frequency proxies, not separated vocal or drum stems. Android FFT rate is in millihertz. */
data class LiveCoverBands(val bass: Float = 0f, val presence: Float = 0f, val percussion: Float = 0f)

internal object LiveCoverSignal {
    fun fromFft(data: ByteArray?, rateMilliHz: Int, previous: LiveCoverBands): LiveCoverBands {
        if (data == null || data.size < 8 || rateMilliHz <= 0) return LiveCoverBands()
        val hzPerBin = rateMilliHz / 1000f / data.size
        fun band(low: Float, high: Float): Float {
            var max = 0f
            var sum = 0f
            var count = 0
            for (bin in 1 until data.size / 2) {
                val hz = bin * hzPerBin
                if (hz < low) continue
                if (hz >= high) break
                val re = data[bin * 2].toFloat()
                val im = data[bin * 2 + 1].toFloat()
                val level = sqrt(re * re + im * im) / 180f
                max = maxOf(max, level)
                sum += level
                count++
            }
            return if (count == 0) 0f else (max * .65f + sum / count * .35f).coerceIn(0f, 1f)
        }
        val bass = band(35f, 260f)
        val presence = band(300f, 3400f)
        val highs = band(3500f, 12000f)
        val attack = ((bass - previous.bass).coerceAtLeast(0f) * 2.5f + highs * .75f).coerceIn(0f, 1f)
        return LiveCoverBands(bass, presence, maxOf(attack, previous.percussion * .65f))
    }
}
