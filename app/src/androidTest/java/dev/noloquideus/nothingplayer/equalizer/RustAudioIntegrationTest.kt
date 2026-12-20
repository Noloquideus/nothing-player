package dev.noloquideus.nothingplayer.equalizer

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RustAudioIntegrationTest {
    @Test fun upstreamSotfGainProcessesPcm() {
        val handle = SotfRustNative.create(48_000, 2)
        assertTrue("SotF Rust library did not load", handle != 0L)
        try {
            SotfRustNative.setGain(handle, 6f)
            SotfRustNative.setOptions(handle, false, 1f)
            // Upstream GainPlugin ramps changes; assert after the smoothing window.
            val input = FloatArray(9_600) { if (it % 2 == 0) .1f else -.1f }
            val output = SotfRustNative.process(handle, input)
            assertNotNull(output)
            assertEquals(input.size, output!!.size)
            assertEquals(.1995f, output[output.size - 2], .005f)
            assertEquals(-.1995f, output[output.size - 1], .005f)
        } finally {
            SotfRustNative.release(handle)
        }
    }

    @Test fun upstreamAutoEqFitsMeasuredCurve() {
        val frequencies = FloatArray(25) { 20f * Math.pow(1000.0, it / 24.0).toFloat() }
        val measured = FloatArray(25) { index -> if (index in 8..14) 5f else 0f }
        val fitted = AutoEqRustNative.optimize(frequencies, measured)
        assertNotNull("AutoEQ Rust optimizer did not return filters", fitted)
        assertEquals(30, fitted!!.size)
        assertTrue(fitted.all { it.isFinite() })
    }

    @Test fun upstreamSotfEqChangesFrequencyResponse() {
        val handle = SotfRustNative.create(48_000, 2)
        assertTrue(handle != 0L)
        try {
            SotfRustNative.setGain(handle, 0f)
            SotfRustNative.setEq(handle, floatArrayOf(1_000f, 6f, 1f, 0f, 1f))
            SotfRustNative.reset(handle)
            val input = FloatArray(24_000) { index ->
                (.1 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
            }
            val output = SotfRustNative.process(handle, input)
            assertNotNull(output)
            val inputPower = input.takeLast(4_800).map { it * it }.average()
            val outputPower = output!!.takeLast(4_800).map { it * it }.average()
            assertTrue("SotF EQ did not boost 1 kHz", outputPower > inputPower * 1.4)
        } finally {
            SotfRustNative.release(handle)
        }
    }

    @Test fun sotfRouterKeepsProfileAfterFlush() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.SOTF_DSP_ENGINE,
                gains = List(10) { if (it == 5) .5f else 0f }, limiterEnabled = false))
            val input = FloatArray(24_000) { index ->
                (.1 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
            }
            val inputPower = input.takeLast(4_800).map { it * it }.average()
            fun assertBoosted(output: FloatArray) {
                val power = output.takeLast(4_800).map { it * it }.average()
                assertTrue("SotF router lost EQ settings", power > inputPower * 1.3)
            }
            assertBoosted(router.process(input))
            router.reset()
            assertBoosted(router.process(input))
        } finally {
            router.close()
        }
    }

    @Test fun enabledSotfPluginsProcessFiniteAudio() {
        val handle = SotfRustNative.create(48_000, 2)
        assertTrue(handle != 0L)
        try {
            SotfRustNative.setOptions(handle, true, 1.2f, true, true, -18f, 2f, true)
            SotfRustNative.setEq(handle, floatArrayOf(125f, 2f, .8f, 1f, 1f), 3f, true)
            val input = FloatArray(9_600) { index ->
                (.2 * kotlin.math.sin(2.0 * Math.PI * 440.0 * (index / 2) / 48_000.0)).toFloat()
            }
            val output = SotfRustNative.process(handle, input)
            assertNotNull(output)
            assertEquals(input.size, output!!.size)
            assertTrue(output.all { it.isFinite() })
        } finally {
            SotfRustNative.release(handle)
        }
    }
}
