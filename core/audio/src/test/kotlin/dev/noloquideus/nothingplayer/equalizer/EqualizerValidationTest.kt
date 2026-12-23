package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test


class EqualizerValidationTest {
    @Test
    fun rejectsMismatchedFilterArraysAndNyquistOverflow() {
        val mismatched = EqualizerSettings(gains = listOf(0f, 0f), frequenciesHz = listOf(1_000f), q = listOf(1f, 1f), filterTypes = listOf(ParametricFilterType.BELL, ParametricFilterType.BELL), bandEnabled = listOf(true, true))
        assertEquals("EQ filter arrays have different lengths", mismatched.runtimeValidationError(48_000))
        val tooHigh = EqualizerSettings(enabled = true, frequenciesHz = listOf(30_000f), gains = listOf(0f), q = listOf(1f), filterTypes = listOf(ParametricFilterType.BELL), bandEnabled = listOf(true))
        assertEquals("EQ contains a frequency outside the Nyquist range", tooHigh.runtimeValidationError(48_000))
        val effective = tooHigh.acceptedForRuntime(48_000)
        assertTrue(effective.enabled)
        assertFalse(effective.bandEnabled.single())
        assertEquals(30_000f, tooHigh.frequenciesHz.single())
    }


    @Test
    fun keepsDesiredProfileWhenSampleRateChanges() {
        val profile = EqualizerSettings(
            enabled = true,
            frequenciesHz = listOf(1_000f, 16_000f),
            gains = listOf(.2f, .4f),
            q = listOf(1f, 1f),
            filterTypes = listOf(ParametricFilterType.BELL, ParametricFilterType.BELL),
            bandEnabled = listOf(true, true),
        )
        val at32k = profile.acceptedForRuntime(32_000)
        assertTrue(at32k.enabled)
        assertTrue(at32k.bandEnabled[0])
        assertFalse(at32k.bandEnabled[1])
        val at48k = profile.acceptedForRuntime(48_000)
        assertTrue(at48k.bandEnabled[1])
        assertEquals(profile.frequenciesHz, at48k.frequenciesHz)
    }


    @Test
    fun rejectsChainsLongerThanBackendCapability() {
        val bands = 33
        val chain = EqualizerSettings(
            enabled = true,
            gains = List(bands) { 0f },
            frequenciesHz = List(bands) { 1_000f },
            q = List(bands) { 1f },
            filterTypes = List(bands) { ParametricFilterType.BELL },
            bandEnabled = List(bands) { true },
        )
        assertEquals(
            "EQ chain has 33 filters; the selected backend supports at most 32",
            chain.runtimeValidationError(48_000, 32),
        )
        assertNull(chain.copy(gains = List(32) { 0f }, frequenciesHz = List(32) { 1_000f }, q = List(32) { 1f }, filterTypes = List(32) { ParametricFilterType.BELL }, bandEnabled = List(32) { true }).runtimeValidationError(48_000, 32))
        assertEquals(32, AudioEngineType.FAUST_DSP_ENGINE.maxFilters)
        assertEquals(64, AudioEngineType.SOTF_DSP_ENGINE.maxFilters)
        assertEquals(64, AudioEngineType.NOTHING_DSP.maxFilters)
        listOf(16, 17, 20, 32).forEach { bands ->
            assertNull(chainOf(bands).runtimeValidationError(48_000, 32))
        }
        assertNull(chainOf(64).runtimeValidationError(48_000, 64))
        assertEquals(
            "EQ chain has 64 filters; the selected backend supports at most 32",
            chainOf(64).runtimeValidationError(48_000, 32),
        )
    }


    @Test
    fun skipsNyquistBandAt32kAndRestoresItAtHigherRates() {
        val profile = chainOf(2).copy(frequenciesHz = listOf(1_000f, 16_000f), bandEnabled = listOf(true, true))
        listOf(32_000, 44_100, 48_000, 96_000).forEach { sampleRate ->
            val runtime = profile.acceptedForRuntime(sampleRate)
            assertEquals(profile.frequenciesHz, runtime.frequenciesHz)
            assertTrue(runtime.bandEnabled[0])
            assertEquals(sampleRate / 2f > 16_000f, runtime.bandEnabled[1])
        }
        assertTrue(profile.bandEnabled[1])
    }


    private fun chainOf(bands: Int) = EqualizerSettings(
        enabled = true,
        gains = List(bands) { 0f },
        frequenciesHz = List(bands) { 1_000f },
        q = List(bands) { 1f },
        filterTypes = List(bands) { ParametricFilterType.BELL },
        bandEnabled = List(bands) { true },
    )


    @Test
    fun acceptsACompleteRuntimeChain() {
        assertNull(EqualizerSettings(enabled = true).runtimeValidationError(48_000))
        assertTrue(EqualizerSettings(enabled = true).acceptedForRuntime(48_000).enabled)
    }
}
