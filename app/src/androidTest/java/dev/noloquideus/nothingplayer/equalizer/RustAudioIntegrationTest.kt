package dev.noloquideus.nothingplayer.equalizer

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.noloquideus.nothingplayer.equalizer.ffmpeg.FfmpegNative
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RustAudioIntegrationTest {
    @Test fun ffmpegLibavfilterProcessesMonoAndStereoPcm() {
        for (channels in 1..2) {
            val handle = FfmpegNative.createFilterGraph(48_000, channels, "volume(volume=6dB:precision=float)")
            assertTrue("libavfilter graph unavailable for $channels channels", handle != 0L)
            try {
                repeat(3) {
                    val input = FloatArray(1024 * channels) { i -> if (i % channels == 0) .1f else -.1f }
                    val output = FfmpegNative.processFilterGraph(handle, input)
                    assertNotNull(output)
                    assertEquals(input.size, output!!.size)
                    assertEquals(.1995f, output[0], .005f)
                    if (channels == 2) assertEquals(-.1995f, output[1], .005f)
                }
            } finally { FfmpegNative.releaseFilterGraph(handle) }
        }
    }

    @Test fun ffmpegLibavfilterOwnsEqAndDynamicsChain() {
        val spec = listOf(
            "volume(volume=3dB:precision=float)",
            "equalizer(f=1000:width_type=q:width=1:g=3)",
            "bass(g=2:f=120:p=1)",
            "treble(g=2.5:f=4000:p=1)",
            "acompressor(threshold=0.125:ratio=2:attack=5:release=80:makeup=1)",
            "alimiter(limit=0.891:attack=5:release=50:latency=0)",
            "aformat(sample_fmts=flt)",
        ).joinToString(";")
        val handle = FfmpegNative.createFilterGraph(48_000, 2, spec)
        assertTrue("full libavfilter DSP graph unavailable", handle != 0L)
        try {
            val input = FloatArray(4096) { if (it % 2 == 0) .1f else -.1f }
            val output = FfmpegNative.processFilterGraph(handle, input)
            assertNotNull(output)
            assertEquals(input.size, output!!.size)
            assertTrue(output.all { it.isFinite() && kotlin.math.abs(it) <= 1f })
        } finally { FfmpegNative.releaseFilterGraph(handle) }
    }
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
