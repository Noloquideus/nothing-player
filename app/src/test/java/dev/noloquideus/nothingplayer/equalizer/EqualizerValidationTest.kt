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
        assertFalse(tooHigh.acceptedForRuntime(48_000).enabled)
    }


    @Test
    fun acceptsACompleteRuntimeChain() {
        assertNull(EqualizerSettings(enabled = true).runtimeValidationError(48_000))
        assertTrue(EqualizerSettings(enabled = true).acceptedForRuntime(48_000).enabled)
    }
}
