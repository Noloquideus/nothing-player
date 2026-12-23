package dev.noloquideus.nothingplayer.equalizer

object FirDesigner {
    fun design(settings: EqualizerSettings, sampleRate: Int): FloatArray {
        val length = selectLength(settings)
        val bins = (length * 2).takeHighestOneBit().let { if (it < length * 2) it shl 1 else it }
        val nyquist = sampleRate.coerceAtLeast(8_000) / 2f
        val hasResponse = settings.gains.indices.any { index ->
            settings.bandEnabled.getOrElse(index) { true } && (
                kotlin.math.abs(settings.gains.getOrElse(index) { 0f }) > 0.0001f ||
                    settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL } != ParametricFilterType.BELL
                )
        }
        // Bass Boost and Clarity belong to the FIR-owned effect stage below.
        if (!hasResponse) {
            // Avoid burning 257 multiplies per sample for the common flat FIR.
            return floatArrayOf(1f)
        }
        val response = FloatArray(bins / 2 + 1) { bin ->
            val hz = bin * sampleRate.toFloat() / bins
            val gainDb = settings.gains.indices.sumOf { index ->
                if (!settings.bandEnabled.getOrElse(index) { true }) return@sumOf 0.0
                val center = settings.frequenciesHz.getOrElse(index) { DEFAULT_FREQUENCIES_HZ[index] }.coerceIn(20f, nyquist)
                val q = settings.q.getOrElse(index) { 1f }.coerceIn(.1f, 10f)
                biquadMagnitudeDb(
                    settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL },
                    hz.coerceAtLeast(1f).toDouble(), center.toDouble(),
                    settings.gains[index].coerceIn(-1f, 1f).toDouble() * 12.0, q.toDouble(), sampleRate.toDouble(),
                )
            }
            Math.pow(10.0, gainDb / 20.0).toFloat()
        }
        val taps = FloatArray(length)
        val center = length / 2
        for (n in taps.indices) {
            val offset = n - center
            var value = 0.0
            for (k in 0 until response.size) {
                val angle = 2.0 * Math.PI * k * offset / bins
                val weight = if (k == 0 || k == response.lastIndex) 1.0 else 2.0
                value += weight * response[k] * kotlin.math.cos(angle)
            }
            val window = 0.5 * (1.0 - kotlin.math.cos(2.0 * Math.PI * n / (length - 1)))
            taps[n] = (value / bins * window).toFloat()
        }
        // Do not normalize by DC: that would erase intentional low/high-pass
        // attenuation and change the absolute correction level. The output
        // limiter remains responsible for protecting PCM headroom.
        return taps
    }

    private fun selectLength(settings: EqualizerSettings): Int {
        val active = settings.gains.indices.count { settings.bandEnabled.getOrElse(it) { true } }
        val hasSteepFilter = settings.filterTypes.any { it == ParametricFilterType.LOW_PASS || it == ParametricFilterType.HIGH_PASS || it == ParametricFilterType.NOTCH }
        return when {
            hasSteepFilter -> 2049
            active <= 2 -> 513
            active <= 6 -> 1025
            else -> 2049
        }
    }

    private fun biquadMagnitudeDb(
        type: ParametricFilterType,
        frequency: Double,
        center: Double,
        gainDb: Double,
        q: Double,
        sampleRate: Double,
    ): Double {
        val w = 2.0 * Math.PI * center.coerceIn(20.0, sampleRate * .49) / sampleRate
        val c = kotlin.math.cos(w)
        val s = kotlin.math.sin(w)
        val a = Math.pow(10.0, gainDb / 40.0)
        val alpha = s / (2.0 * q.coerceIn(.1, 10.0))
        val beta = 2.0 * kotlin.math.sqrt(a) * alpha
        val coefficients = when (type) {
            ParametricFilterType.BELL -> doubleArrayOf(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
            ParametricFilterType.LOW_SHELF -> doubleArrayOf(
                a * ((a + 1) - (a - 1) * c + beta),
                2 * a * ((a - 1) - (a + 1) * c),
                a * ((a + 1) - (a - 1) * c - beta),
                (a + 1) + (a - 1) * c + beta,
                -2 * ((a - 1) + (a + 1) * c),
                (a + 1) + (a - 1) * c - beta,
            )
            ParametricFilterType.HIGH_SHELF -> doubleArrayOf(
                a * ((a + 1) + (a - 1) * c + beta),
                -2 * a * ((a - 1) + (a + 1) * c),
                a * ((a + 1) + (a - 1) * c - beta),
                (a + 1) - (a - 1) * c + beta,
                2 * ((a - 1) - (a + 1) * c),
                (a + 1) - (a - 1) * c - beta,
            )
            ParametricFilterType.LOW_PASS -> doubleArrayOf((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + alpha, -2 * c, 1 - alpha)
            ParametricFilterType.HIGH_PASS -> doubleArrayOf((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + alpha, -2 * c, 1 - alpha)
            ParametricFilterType.NOTCH -> doubleArrayOf(1.0, -2 * c, 1.0, 1 + alpha, -2 * c, 1 - alpha)
        }
        val phase = 2.0 * Math.PI * frequency.coerceAtLeast(1.0) / sampleRate
        val cp = kotlin.math.cos(phase)
        val sp = kotlin.math.sin(phase)
        val c2 = 2 * cp * cp - 1
        val s2 = 2 * sp * cp
        fun magnitude(b0: Double, b1: Double, b2: Double): Double = kotlin.math.hypot(b0 + b1 * cp + b2 * c2, b1 * sp + b2 * s2)
        val numerator = magnitude(coefficients[0], coefficients[1], coefficients[2])
        val denominator = magnitude(coefficients[3], coefficients[4], coefficients[5]).coerceAtLeast(1e-12)
        return (20.0 * kotlin.math.log10((numerator / denominator).coerceAtLeast(1e-12))).coerceIn(-48.0, 48.0)
    }
}
