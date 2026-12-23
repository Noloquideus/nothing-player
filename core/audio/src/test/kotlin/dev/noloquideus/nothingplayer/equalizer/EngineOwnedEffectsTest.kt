package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test


class EngineOwnedEffectsTest {
    @Test
    fun limiterCatchesSharpImpulseAfterPreamp() {
        val effects = EngineOwnedEffects(applyEqBands = true)
        effects.configure(48_000, 2)
        effects.setSettings(
            EqualizerSettings(
                enabled = true,
                preampDb = 6f,
                limiterEnabled = true,
            ),
        )
        val input = FloatArray(4_800) { 0.05f }
        input[400] = 1.4f
        input[401] = -1.4f
        val output = effects.process(input) + effects.drain()
        val peak = output.maxOf { kotlin.math.abs(it) }
        val ceiling = Math.pow(10.0, -1.0 / 20.0).toFloat()
        assertTrue("Look-ahead limiter missed a sharp impulse: peak=$peak", peak <= ceiling + 0.001f)
    }


    @Test
    fun limiterReenableDoesNotReplayStaleDelay() {
        val effects = EngineOwnedEffects(applyEqBands = true)
        effects.configure(48_000, 2)
        effects.setSettings(EqualizerSettings(enabled = true, limiterEnabled = true))
        effects.process(FloatArray(512) { 0.4f })
        effects.setSettings(EqualizerSettings(enabled = true, limiterEnabled = false))
        effects.process(FloatArray(64) { 0f })
        effects.setSettings(EqualizerSettings(enabled = true, limiterEnabled = true))
        val output = effects.process(FloatArray(64) { 0f })
        assertTrue("Limiter replayed stale delay after re-enable: peak=${output.maxOf { kotlin.math.abs(it) }}", output.maxOf { kotlin.math.abs(it) } < 0.02f)
    }


    @Test
    fun limiterGainReductionReturnsTowardZeroAfterThePeak() {
        val effects = EngineOwnedEffects(applyEqBands = true)
        effects.configure(48_000, 2)
        effects.setSettings(EqualizerSettings(enabled = true, limiterEnabled = true))
        val impulse = FloatArray(512) { 0.05f }
        impulse[40] = 1.2f
        effects.process(impulse)
        val during = effects.gainReductionDb()
        repeat(20) { effects.process(FloatArray(512) { 0.05f }) }
        val after = effects.gainReductionDb()
        assertTrue("Limiter meter never rose: during=$during", during > 0.2f)
        assertTrue("Limiter meter stayed latched: during=$during after=$after", after < during * 0.5f)
    }


    @Test
    fun inactiveAndFlatBellBandsAreSkipped() {
        val effects = EngineOwnedEffects(applyEqBands = true)
        effects.configure(48_000, 2)
        effects.setSettings(
            EqualizerSettings(
                enabled = true,
                limiterEnabled = false,
                gains = List(10) { 0f },
            ),
        )
        effects.process(FloatArray(64) { 0.1f })
        assertEquals(0, effects.activeFilters())
        effects.setSettings(
            EqualizerSettings(
                enabled = true,
                limiterEnabled = false,
                gains = List(10) { 0f },
                filterTypes = List(10) { if (it == 0) ParametricFilterType.LOW_PASS else ParametricFilterType.BELL },
            ),
        )
        effects.process(FloatArray(64) { 0.1f })
        assertEquals(1, effects.activeFilters())
        effects.setSettings(
            EqualizerSettings(
                enabled = true,
                limiterEnabled = false,
                gains = List(10) { if (it == 5) .5f else 0f },
                bandEnabled = List(10) { it != 5 },
            ),
        )
        effects.process(FloatArray(64) { 0.1f })
        assertEquals(0, effects.activeFilters())
    }


    @Test
    fun firPreampChangesOutputWithoutNothingDsp() {
        val engine = FirRealtimeDspEngine()
        try {
            engine.configure(48_000, 2)
            engine.setSettings(flat(AudioEngineType.FIR_CONVOLUTION_ENGINE))
            val input = sine(1_000.0, .1f)
            val baseline = tailPower(engine.process(input))
            engine.setSettings(flat(AudioEngineType.FIR_CONVOLUTION_ENGINE).copy(preampDb = 6f))
            val boosted = tailPower(engine.process(input))
            assertTrue("FIR preamp did not change the FIR engine output", boosted > baseline * 2.0)
        } finally {
            engine.close()
        }
    }


    @Test
    fun firCompressorReducesLoudPeaks() {
        val engine = FirRealtimeDspEngine()
        try {
            engine.configure(48_000, 2)
            engine.setSettings(flat(AudioEngineType.FIR_CONVOLUTION_ENGINE))
            val input = sine(1_000.0, .8f)
            val baseline = tailPeak(engine.process(input))
            engine.setSettings(
                flat(AudioEngineType.FIR_CONVOLUTION_ENGINE).copy(
                    compressorEnabled = true,
                    compressorThresholdDb = -18f,
                    compressorRatio = 8f,
                ),
            )
            val compressed = tailPeak(engine.process(input))
            assertTrue("FIR compressor left loud peaks unchanged", compressed < baseline * .85f)
        } finally {
            engine.close()
        }
    }


    @Test
    fun faustEqBoostsSelectedBand() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flat(AudioEngineType.FAUST_DSP_ENGINE))
            val input = sine(1_000.0, .1f)
            val baseline = tailPower(router.process(input))
            router.setSettings(flat(AudioEngineType.FAUST_DSP_ENGINE).copy(gains = List(10) { if (it == 5) .5f else 0f }))
            val boosted = tailPower(router.process(input))
            assertTrue("Faust EQ did not boost the selected band", boosted > baseline * 1.3)
        } finally {
            router.close()
        }
    }


    @Test
    fun faustCompressorReducesLoudPeaks() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flat(AudioEngineType.FAUST_DSP_ENGINE))
            val input = sine(1_000.0, .8f)
            val baseline = tailPeak(router.process(input))
            router.setSettings(
                flat(AudioEngineType.FAUST_DSP_ENGINE).copy(
                    compressorEnabled = true,
                    compressorThresholdDb = -18f,
                    compressorRatio = 8f,
                ),
            )
            val compressed = tailPeak(router.process(input))
            assertTrue("Faust compressor left loud peaks unchanged", compressed < baseline * .85f)
        } finally {
            router.close()
        }
    }


    @Test
    fun sotfFallbackEqBoostsSelectedBand() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flat(AudioEngineType.SOTF_DSP_ENGINE))
            val input = sine(1_000.0, .1f)
            val baseline = tailPower(router.process(input))
            router.setSettings(flat(AudioEngineType.SOTF_DSP_ENGINE).copy(gains = List(10) { if (it == 5) .5f else 0f }))
            val boosted = tailPower(router.process(input))
            assertTrue("SotF fallback EQ did not boost the selected band", boosted > baseline * 1.3)
        } finally {
            router.close()
        }
    }


    @Test
    fun sotfFallbackCompressorReducesLoudPeaks() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(flat(AudioEngineType.SOTF_DSP_ENGINE))
            val input = sine(1_000.0, .8f)
            val baseline = tailPeak(router.process(input))
            router.setSettings(
                flat(AudioEngineType.SOTF_DSP_ENGINE).copy(
                    compressorEnabled = true,
                    compressorThresholdDb = -18f,
                    compressorRatio = 8f,
                ),
            )
            val compressed = tailPeak(router.process(input))
            assertTrue("SotF fallback compressor left loud peaks unchanged", compressed < baseline * .85f)
        } finally {
            router.close()
        }
    }


    private fun flat(engine: AudioEngineType) = EqualizerSettings(
        enabled = true,
        selectedEngine = engine,
        limiterEnabled = false,
    )


    private fun sine(frequencyHz: Double, amplitude: Float) = FloatArray(24_000) { index ->
        (amplitude * kotlin.math.sin(2.0 * Math.PI * frequencyHz * (index / 2) / 48_000.0)).toFloat()
    }


    private fun tailPower(output: FloatArray) = output.takeLast(4_800).map { it * it }.average()


    private fun tailPeak(output: FloatArray) = output.takeLast(4_800).maxOf { kotlin.math.abs(it) }
}
