package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrequencyResponseCalculatorTest {
    @Test
    fun flatCurveContainsOnlyPreamp() {
        val settings = EqualizerSettings(preampDb = 3f)

        assertEquals(3f, FrequencyResponseCalculator.responseDb(settings, 31f), .02f)
        assertEquals(3f, FrequencyResponseCalculator.responseDb(settings, 10_000f), .02f)
    }

    @Test
    fun summedBellResponsePeaksAtTheConfiguredBand() {
        val settings = EqualizerSettings(
            gains = listOf(1f) + List(9) { 0f },
            frequenciesHz = listOf(1_000f) + DEFAULT_FREQUENCIES_HZ.drop(1),
            q = listOf(1f) + List(9) { 1f },
            bandEnabled = listOf(true) + List(9) { false },
        )

        val atCenter = FrequencyResponseCalculator.responseDb(settings, 1_000f)
        val farAway = FrequencyResponseCalculator.responseDb(settings, 10_000f)

        assertTrue("center response should reflect the +12 dB bell", atCenter > 11.5f)
        assertTrue("the bell should decay away from its center", atCenter - farAway > 8f)
    }

    @Test
    fun disabledBandDoesNotAffectTheSummedResponse() {
        val settings = EqualizerSettings(
            gains = listOf(1f) + List(9) { 0f },
            frequenciesHz = listOf(1_000f) + DEFAULT_FREQUENCIES_HZ.drop(1),
            q = listOf(1f) + List(9) { 1f },
            filterTypes = listOf(ParametricFilterType.LOW_PASS) + List(9) { ParametricFilterType.BELL },
            bandEnabled = List(10) { false },
        )

        assertEquals(0f, FrequencyResponseCalculator.responseDb(settings, 1_000f), .02f)
    }
}
