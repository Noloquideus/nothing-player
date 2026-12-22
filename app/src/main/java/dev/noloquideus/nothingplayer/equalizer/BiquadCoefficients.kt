package dev.noloquideus.nothingplayer.equalizer

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The coefficient design used by the in-process EQ and by its UI preview.
 * Keeping this in one place prevents the graph from drifting away from DSP.
 */
internal data class BiquadCoefficients(
    val b0: Float,
    val b1: Float,
    val b2: Float,
    val a1: Float,
    val a2: Float,
) {
    fun magnitudeDbAt(frequencyHz: Float, sampleRateHz: Float): Float {
        val omega = (2f * PI.toFloat() * frequencyHz / sampleRateHz)
            .coerceIn(.0001f, PI.toFloat() - .0001f)
        val cos1 = cos(omega)
        val sin1 = sin(omega)
        val cos2 = cos(2f * omega)
        val sin2 = sin(2f * omega)
        val numeratorReal = b0 + b1 * cos1 + b2 * cos2
        val numeratorImaginary = -b1 * sin1 - b2 * sin2
        val denominatorReal = 1f + a1 * cos1 + a2 * cos2
        val denominatorImaginary = -a1 * sin1 - a2 * sin2
        val numeratorMagnitude = numeratorReal * numeratorReal + numeratorImaginary * numeratorImaginary
        val denominatorMagnitude = denominatorReal * denominatorReal + denominatorImaginary * denominatorImaginary
        return (10f * log10((numeratorMagnitude / denominatorMagnitude).coerceAtLeast(1e-12f)))
            .coerceIn(-120f, 120f)
    }
}

internal object BiquadDesign {
    fun identity() = BiquadCoefficients(1f, 0f, 0f, 0f, 0f)

    fun peaking(frequencyHz: Float, gainDb: Float, q: Float, sampleRateHz: Float): BiquadCoefficients {
        val a = 10f.pow(gainDb / 40f)
        val omega = normalizedOmega(frequencyHz, sampleRateHz)
        val alpha = sin(omega) / (2f * q)
        val c = cos(omega)
        val a0 = 1f + alpha / a
        return BiquadCoefficients(
            (1f + alpha * a) / a0,
            -2f * c / a0,
            (1f - alpha * a) / a0,
            -2f * c / a0,
            (1f - alpha / a) / a0,
        )
    }

    fun lowShelf(frequencyHz: Float, gainDb: Float, slope: Float, sampleRateHz: Float) =
        shelf(frequencyHz, gainDb, slope, sampleRateHz, low = true)

    fun highShelf(frequencyHz: Float, gainDb: Float, slope: Float, sampleRateHz: Float) =
        shelf(frequencyHz, gainDb, slope, sampleRateHz, low = false)

    fun lowPass(frequencyHz: Float, q: Float, sampleRateHz: Float) =
        pass(frequencyHz, q, sampleRateHz, high = false)

    fun highPass(frequencyHz: Float, q: Float, sampleRateHz: Float) =
        pass(frequencyHz, q, sampleRateHz, high = true)

    fun notch(frequencyHz: Float, q: Float, sampleRateHz: Float): BiquadCoefficients {
        val omega = normalizedOmega(frequencyHz, sampleRateHz)
        val c = cos(omega)
        val alpha = sin(omega) / (2f * q.coerceAtLeast(.1f))
        val a0 = 1f + alpha
        return BiquadCoefficients(1f / a0, -2f * c / a0, 1f / a0, -2f * c / a0, (1f - alpha) / a0)
    }

    private fun pass(frequencyHz: Float, q: Float, sampleRateHz: Float, high: Boolean): BiquadCoefficients {
        val omega = normalizedOmega(frequencyHz, sampleRateHz)
        val c = cos(omega)
        val alpha = sin(omega) / (2f * q.coerceAtLeast(.1f))
        val a0 = 1f + alpha
        val b0 = if (high) (1f + c) / 2f else (1f - c) / 2f
        val b1 = if (high) -(1f + c) else 1f - c
        return BiquadCoefficients(b0 / a0, b1 / a0, b0 / a0, -2f * c / a0, (1f - alpha) / a0)
    }

    private fun shelf(frequencyHz: Float, gainDb: Float, slope: Float, sampleRateHz: Float, low: Boolean): BiquadCoefficients {
        val a = 10f.pow(gainDb / 40f)
        val omega = normalizedOmega(frequencyHz, sampleRateHz)
        val c = cos(omega)
        val s = sin(omega)
        val alpha = s / 2f * sqrt((a + 1f / a) * (1f / slope - 1f) + 2f)
        val k = 2f * sqrt(a) * alpha
        val values = if (low) {
            floatArrayOf(
                a * ((a + 1f) - (a - 1f) * c + k),
                2f * a * ((a - 1f) - (a + 1f) * c),
                a * ((a + 1f) - (a - 1f) * c - k),
                (a + 1f) + (a - 1f) * c + k,
                -2f * ((a - 1f) + (a + 1f) * c),
                (a + 1f) + (a - 1f) * c - k,
            )
        } else {
            floatArrayOf(
                a * ((a + 1f) + (a - 1f) * c + k),
                -2f * a * ((a - 1f) + (a + 1f) * c),
                a * ((a + 1f) + (a - 1f) * c - k),
                (a + 1f) - (a - 1f) * c + k,
                2f * ((a - 1f) - (a + 1f) * c),
                (a + 1f) - (a - 1f) * c - k,
            )
        }
        return BiquadCoefficients(values[0] / values[3], values[1] / values[3], values[2] / values[3], values[4] / values[3], values[5] / values[3])
    }

    private fun normalizedOmega(frequencyHz: Float, sampleRateHz: Float): Float =
        (2f * PI.toFloat() * frequencyHz / sampleRateHz).coerceIn(.0001f, PI.toFloat() - .0001f)
}

/** Calculates the product of all active static filters in dB. */
internal object FrequencyResponseCalculator {
    const val DEFAULT_SAMPLE_RATE_HZ = 48_000f

    fun responseDb(settings: EqualizerSettings, frequencyHz: Float, sampleRateHz: Float = DEFAULT_SAMPLE_RATE_HZ): Float {
        val safeFrequency = frequencyHz.coerceIn(20f, (sampleRateHz / 2f - 20f).coerceAtLeast(20f))
        var responseDb = settings.preampDb
        val base = minOf(settings.gains.size, settings.frequenciesHz.size, settings.q.size)
        for (index in 0 until base) {
            if (!settings.bandEnabled.getOrElse(index) { true } || (settings.gains[index] == 0f && settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL } == ParametricFilterType.BELL)) continue
            val filter = if (settings.bandEnabled.getOrElse(index) { true }) {
                val frequency = settings.frequenciesHz[index].coerceIn(20f, (sampleRateHz / 2f - 20f).coerceAtLeast(20f))
                val gainDb = settings.gains[index].coerceIn(-1f, 1f) * 12f
                val q = settings.q[index].coerceIn(.1f, 10f)
                when (settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL }) {
                    ParametricFilterType.BELL -> BiquadDesign.peaking(frequency, gainDb, q, sampleRateHz)
                    ParametricFilterType.LOW_SHELF -> BiquadDesign.lowShelf(frequency, gainDb, q.coerceIn(.1f, 2f), sampleRateHz)
                    ParametricFilterType.HIGH_SHELF -> BiquadDesign.highShelf(frequency, gainDb, q.coerceIn(.1f, 2f), sampleRateHz)
                    ParametricFilterType.LOW_PASS -> BiquadDesign.lowPass(frequency, q, sampleRateHz)
                    ParametricFilterType.HIGH_PASS -> BiquadDesign.highPass(frequency, q, sampleRateHz)
                    ParametricFilterType.NOTCH -> BiquadDesign.notch(frequency, q, sampleRateHz)
                }
            } else BiquadDesign.identity()
            responseDb += filter.magnitudeDbAt(safeFrequency, sampleRateHz)
        }
        if (settings.parametric && settings.bassBoostDb > .001f) {
            responseDb += BiquadDesign.lowShelf(100f, settings.bassBoostDb.coerceIn(0f, 12f), .7f, sampleRateHz)
                .magnitudeDbAt(safeFrequency, sampleRateHz)
        }
        if (settings.parametric && settings.loudnessEnabled) {
            responseDb += BiquadDesign.lowShelf(90f, 2.5f, .7f, sampleRateHz).magnitudeDbAt(safeFrequency, sampleRateHz)
            responseDb += BiquadDesign.highShelf(9_000f.coerceAtMost(sampleRateHz / 2f - 20f), 2f, .7f, sampleRateHz)
                .magnitudeDbAt(safeFrequency, sampleRateHz)
        }
        if (settings.parametric && settings.clarityEnabled) {
            responseDb += BiquadDesign.peaking(3_500f.coerceAtMost(sampleRateHz / 2f - 20f), 2.5f, 1f, sampleRateHz)
                .magnitudeDbAt(safeFrequency, sampleRateHz)
        }
        return responseDb.coerceIn(-120f, 120f)
    }
}
