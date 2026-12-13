package dev.noloquideus.nothingplayer.recognition

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

enum class SignalQuality { GOOD, LOW_LEVEL, CLIPPING, TOO_SHORT, NO_SIGNAL }

internal object SignalQualityAnalyzer {
    fun classify(pcm: ShortArray, sampleRate: Int = 16_000): SignalQuality {
        if (pcm.size < sampleRate * 3) return SignalQuality.TOO_SHORT
        var power = 0.0
        var clipped = 0
        for (sample in pcm) {
            val amplitude = sample.toDouble() / 32768.0
            power += amplitude * amplitude
            if (abs(sample.toInt()) >= 32_600) clipped++
        }
        val rms = sqrt(power / pcm.size)
        val dbfs = if (rms > 0) 20 * log10(rms) else Double.NEGATIVE_INFINITY
        return when {
            dbfs < -65.0 -> SignalQuality.NO_SIGNAL
            dbfs < -55.0 -> SignalQuality.LOW_LEVEL
            clipped.toDouble() / pcm.size > 0.01 -> SignalQuality.CLIPPING
            else -> SignalQuality.GOOD
        }
    }
}
