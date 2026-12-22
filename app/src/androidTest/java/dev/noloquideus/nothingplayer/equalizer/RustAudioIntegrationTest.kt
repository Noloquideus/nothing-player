package dev.noloquideus.nothingplayer.equalizer

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.noloquideus.nothingplayer.equalizer.faust.FaustNative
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

    @Test fun ffmpegLoudnessAndNotchChangeRealPcm() {
        val flat = EqualizerSettings(enabled = true, limiterEnabled = false).withEngine(AudioEngineType.FFMPEG_AUDIO_ENGINE)
        fun processed(settings: EqualizerSettings, hz: Double): Double {
            val graph = FfmpegNative.createFilterGraph(48_000, 2, settings.toFfmpegFilterSpec(2))
            assertTrue("FFmpeg rejected ${settings.toFfmpegFilterSpec(2)}", graph != 0L)
            try {
                val input = FloatArray(24_000) { i -> (.1 * kotlin.math.sin(2.0 * Math.PI * hz * (i / 2) / 48_000)).toFloat() }
                val output = FfmpegNative.processFilterGraph(graph, input)
                assertNotNull(output)
                return output!!.takeLast(4_800).map { it * it }.average()
            } finally { FfmpegNative.releaseFilterGraph(graph) }
        }
        assertTrue(processed(flat.copy(loudnessEnabled = true), 50.0) > processed(flat, 50.0) * 1.2)
        val notch = flat.copy(gains = listOf(0f), frequenciesHz = listOf(1_000f), q = listOf(2f), filterTypes = listOf(ParametricFilterType.NOTCH), bandEnabled = listOf(true))
        assertTrue(processed(notch, 1_000.0) < processed(flat, 1_000.0) * .1)
    }

    @Test fun ffmpegNativeGraphAppliesLiveGainAndHonorsQ() {
        val initial = EqualizerSettings(
            enabled = true,
            selectedEngine = AudioEngineType.FFMPEG_AUDIO_ENGINE,
            limiterEnabled = false,
            gains = listOf(0f),
            frequenciesHz = listOf(1_000f),
            q = listOf(.7f),
            filterTypes = listOf(ParametricFilterType.BELL),
            bandEnabled = listOf(true),
        )
        val handle = FfmpegNative.createFilterGraph(
            48_000,
            2,
            "volume(volume=0.0dB:precision=float);equalizer(f=1000.0:width_type=q:width=0.7:g=0.0);aformat(sample_fmts=flt)",
        )
        assertTrue("libavfilter graph unavailable", handle != 0L)
        try {
            val input = FloatArray(24_000) { index ->
                (.1 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
            }
            val baseline = FfmpegNative.processFilterGraph(handle, input)
            assertNotNull(baseline)
            val boostedSettings = initial.copy(gains = listOf(.5f), q = listOf(2.4f))
            assertTrue(FfmpegNative.updateFilterGraph(handle, boostedSettings, 2))
            val boosted = FfmpegNative.processFilterGraph(handle, input)
            assertNotNull(boosted)
            val baselinePower = baseline!!.takeLast(4_800).map { it * it }.average()
            val boostedPower = boosted!!.takeLast(4_800).map { it * it }.average()
            assertTrue("Live FFmpeg gain command did not change the graph output", boostedPower > baselinePower * 1.3)
            val lowpassHandle = FfmpegNative.createFilterGraph(
                48_000,
                2,
                "volume(volume=0.0dB:precision=float);lowpass(f=200.0:width_type=q:width=3.0);aformat(sample_fmts=flt)",
            )
            assertTrue("FFmpeg rejected lowpass Q in the native graph", lowpassHandle != 0L)
            try {
                val filtered = FfmpegNative.processFilterGraph(lowpassHandle, input)
                assertNotNull(filtered)
                val filteredPower = filtered!!.takeLast(4_800).map { it * it }.average()
                assertTrue("Lowpass graph did not attenuate 1 kHz", filteredPower < baselinePower * .5)
            } finally {
                FfmpegNative.releaseFilterGraph(lowpassHandle)
            }
        } finally {
            FfmpegNative.releaseFilterGraph(handle)
        }
    }

    @Test fun ffmpegNativeGraphDrainReturnsProcessedTail() {
        val spec = listOf(
            "volume(volume=3.0dB:precision=float)",
            "bandreject(f=1000.0:width_type=q:w=1.0)",
            "bass(g=3:f=100:p=1)",
            "treble(g=2:f=6000:p=1)",
            "alimiter(limit=0.891:attack=5:release=50:latency=0)",
            "aformat(sample_fmts=flt)",
        ).joinToString(";")
        val handle = FfmpegNative.createFilterGraph(48_000, 2, spec)
        assertTrue("full native graph with notch and loudness unavailable", handle != 0L)
        try {
            val input = FloatArray(4_096) { if (it % 2 == 0) .2f else -.2f }
            val output = FfmpegNative.processFilterGraph(handle, input)
            assertNotNull(output)
            val tail = FfmpegNative.drainFilterGraph(handle)
            assertNotNull(tail)
            assertTrue((output!!.toList() + tail!!.toList()).all { it.isFinite() })
        } finally {
            FfmpegNative.releaseFilterGraph(handle)
        }
    }
    @Test fun faustNativeOwnsEqAndHardCeiling() {
        val handle = FaustNative.create(48_000)
        assertTrue("Faust native library did not load", handle != 0L)
        try {
            val flat = EqualizerSettings(
                enabled = true,
                selectedEngine = AudioEngineType.FAUST_DSP_ENGINE,
                limiterEnabled = false,
                gains = List(10) { 0f },
            )
            FaustNative.setParameters(handle, 0f, false)
            FaustNative.setChain(handle, flat)
            val input = FloatArray(24_000) { index ->
                (.1 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
            }
            val baseline = FaustNative.process(handle, input, 2)
            assertNotNull(baseline)
            FaustNative.reset(handle)
            FaustNative.setChain(handle, flat.copy(gains = List(10) { if (it == 5) .5f else 0f }))
            val boosted = FaustNative.process(handle, input, 2)
            assertNotNull(boosted)
            val baselinePower = baseline!!.takeLast(4_800).map { it * it }.average()
            val boostedPower = boosted!!.takeLast(4_800).map { it * it }.average()
            assertTrue("Faust native EQ did not boost 1 kHz", boostedPower > baselinePower * 1.3)
            FaustNative.reset(handle)
            FaustNative.setParameters(handle, 6f, true)
            FaustNative.setChain(handle, flat.copy(preampDb = 6f, limiterEnabled = true))
            val hot = FloatArray(4_800) { 0.2f }
            hot[400] = 1.4f
            hot[401] = -1.4f
            val limited = FaustNative.process(handle, hot, 2)!! + (FaustNative.drain(handle, 2) ?: floatArrayOf())
            val peak = limited.maxOf { kotlin.math.abs(it) }
            val ceiling = Math.pow(10.0, -1.0 / 20.0).toFloat()
            assertTrue("Faust limiter missed the hard ceiling: peak=$peak", peak <= ceiling + 0.02f)
        } finally {
            FaustNative.release(handle)
        }
    }


    @Test fun faustLimiterOffPassesPeaksAboveCeiling() {
        val handle = FaustNative.create(48_000)
        assertTrue("Faust native library did not load", handle != 0L)
        try {
            val flat = EqualizerSettings(
                enabled = true,
                selectedEngine = AudioEngineType.FAUST_DSP_ENGINE,
                limiterEnabled = false,
                gains = List(10) { 0f },
            )
            FaustNative.setParameters(handle, 0f, false)
            FaustNative.setChain(handle, flat)
            val input = FloatArray(4_800) { index -> if (index % 2 == 0) 0.95f else -0.95f }
            val output = FaustNative.process(handle, input, 2)
            assertNotNull(output)
            val peak = output!!.takeLast(960).maxOf { kotlin.math.abs(it) }
            assertTrue("Faust clipped a 0.95 peak while the limiter was off: peak=$peak", peak > 0.93f)
        } finally {
            FaustNative.release(handle)
        }
    }


    @Test fun faustDynamicBassBoostsLowsWithoutLiftingHighs() {
        val handle = FaustNative.create(48_000)
        assertTrue(handle != 0L)
        try {
            val flat = EqualizerSettings(
                enabled = true,
                selectedEngine = AudioEngineType.FAUST_DSP_ENGINE,
                limiterEnabled = false,
                gains = List(10) { 0f },
            )
            FaustNative.setParameters(handle, 0f, false)
            FaustNative.setChain(handle, flat)
            val input = FloatArray(24_000) { index ->
                val t = (index / 2) / 48_000.0
                (0.08 * kotlin.math.sin(2.0 * Math.PI * 80.0 * t) + 0.08 * kotlin.math.sin(2.0 * Math.PI * 5_000.0 * t)).toFloat()
            }
            val dry = FaustNative.process(handle, input, 2)!!
            FaustNative.reset(handle)
            FaustNative.setChain(handle, flat.copy(dynamicBassEnabled = true))
            val wet = FaustNative.process(handle, input, 2)!!
            val dryLow = bandPower(dry, 80.0)
            val wetLow = bandPower(wet, 80.0)
            val dryHigh = bandPower(dry, 5_000.0)
            val wetHigh = bandPower(wet, 5_000.0)
            assertTrue("Dynamic Bass did not lift 80 Hz: dry=$dryLow wet=$wetLow", wetLow > dryLow * 1.15)
            assertTrue("Dynamic Bass lifted 5 kHz with the lows: dry=$dryHigh wet=$wetHigh", wetHigh < dryHigh * 1.12)
        } finally {
            FaustNative.release(handle)
        }
    }


    @Test fun faustNotchRejectsCenterFrequency() {
        val handle = FaustNative.create(48_000)
        assertTrue(handle != 0L)
        try {
            FaustNative.setParameters(handle, 0f, false)
            FaustNative.setChain(
                handle,
                EqualizerSettings(
                    enabled = true,
                    selectedEngine = AudioEngineType.FAUST_DSP_ENGINE,
                    limiterEnabled = false,
                    gains = listOf(0f),
                    frequenciesHz = listOf(1_000f),
                    q = listOf(4f),
                    filterTypes = listOf(ParametricFilterType.NOTCH),
                    bandEnabled = listOf(true),
                ),
            )
            val input = FloatArray(24_000) { index ->
                (.2 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
            }
            val output = FaustNative.process(handle, input, 2)!!
            val inputPower = input.takeLast(4_800).map { it * it }.average()
            val outputPower = output.takeLast(4_800).map { it * it }.average()
            assertTrue("Faust notch left too much 1 kHz energy: in=$inputPower out=$outputPower", outputPower < inputPower * 0.001)
        } finally {
            FaustNative.release(handle)
        }
    }


    @Test fun faustShelfResponseChangesWithQ() {
        val handle = FaustNative.create(48_000)
        assertTrue(handle != 0L)
        try {
            fun shelf(q: Float) = EqualizerSettings(
                enabled = true,
                selectedEngine = AudioEngineType.FAUST_DSP_ENGINE,
                limiterEnabled = false,
                gains = listOf(.6f),
                frequenciesHz = listOf(1_000f),
                q = listOf(q),
                filterTypes = listOf(ParametricFilterType.LOW_SHELF),
                bandEnabled = listOf(true),
            )
            val input = FloatArray(24_000) { index ->
                (.15 * kotlin.math.sin(2.0 * Math.PI * 700.0 * (index / 2) / 48_000.0)).toFloat()
            }
            FaustNative.setParameters(handle, 0f, false)
            FaustNative.setChain(handle, shelf(.3f))
            val wide = FaustNative.process(handle, input, 2)!!.takeLast(4_800).map { it * it }.average()
            FaustNative.reset(handle)
            FaustNative.setChain(handle, shelf(6f))
            val narrow = FaustNative.process(handle, input, 2)!!.takeLast(4_800).map { it * it }.average()
            assertTrue("Faust shelf Q did not change the 700 Hz response: wide=$wide narrow=$narrow", kotlin.math.abs(wide - narrow) > wide * 0.03)
        } finally {
            FaustNative.release(handle)
        }
    }


    @Test fun faustAppliesTheSeventeenthEqBand() {
        val handle = FaustNative.create(48_000)
        assertTrue("Faust native library did not load", handle != 0L)
        try {
            fun chain(boostLast: Boolean) = EqualizerSettings(
                enabled = true,
                selectedEngine = AudioEngineType.FAUST_DSP_ENGINE,
                limiterEnabled = false,
                gains = List(17) { index -> if (boostLast && index == 16) .6f else 0f },
                frequenciesHz = List(17) { index -> if (index == 16) 1_000f else 80f + index * 40f },
                q = List(17) { 1f },
                filterTypes = List(17) { ParametricFilterType.BELL },
                bandEnabled = List(17) { true },
            )
            FaustNative.setParameters(handle, 0f, false)
            FaustNative.setChain(handle, chain(false))
            val input = FloatArray(24_000) { index ->
                (.1 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
            }
            val baseline = FaustNative.process(handle, input, 2)
            assertNotNull(baseline)
            FaustNative.reset(handle)
            FaustNative.setChain(handle, chain(true))
            val boosted = FaustNative.process(handle, input, 2)
            assertNotNull(boosted)
            val baselinePower = baseline!!.takeLast(4_800).map { it * it }.average()
            val boostedPower = boosted!!.takeLast(4_800).map { it * it }.average()
            assertTrue("Faust ignored EQ band 17: baseline=$baselinePower boosted=$boostedPower", boostedPower > baselinePower * 1.3)
        } finally {
            FaustNative.release(handle)
        }
    }


    @Test fun faustAppliesTheThirtySecondEqBand() {
        val handle = FaustNative.create(48_000)
        assertTrue("Faust native library did not load", handle != 0L)
        try {
            fun chain(boostLast: Boolean) = EqualizerSettings(
                enabled = true,
                selectedEngine = AudioEngineType.FAUST_DSP_ENGINE,
                limiterEnabled = false,
                gains = List(32) { index -> if (boostLast && index == 31) .6f else 0f },
                frequenciesHz = List(32) { index -> if (index == 31) 1_000f else 80f + index * 20f },
                q = List(32) { 1f },
                filterTypes = List(32) { ParametricFilterType.BELL },
                bandEnabled = List(32) { true },
            )
            FaustNative.setParameters(handle, 0f, false)
            FaustNative.setChain(handle, chain(false))
            val input = FloatArray(24_000) { index ->
                (.1 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
            }
            val baseline = FaustNative.process(handle, input, 2)
            assertNotNull(baseline)
            FaustNative.reset(handle)
            FaustNative.setChain(handle, chain(true))
            val boosted = FaustNative.process(handle, input, 2)
            assertNotNull(boosted)
            val baselinePower = baseline!!.takeLast(4_800).map { it * it }.average()
            val boostedPower = boosted!!.takeLast(4_800).map { it * it }.average()
            assertTrue("Faust ignored EQ band 32: baseline=$baselinePower boosted=$boostedPower", boostedPower > baselinePower * 1.3)
        } finally {
            FaustNative.release(handle)
        }
    }


    @Test fun faustLimiterOffReportsZeroLatencyAndSkipsLookaheadDrain() {
        val handle = FaustNative.create(48_000)
        assertTrue("Faust native library did not load", handle != 0L)
        try {
            FaustNative.setParameters(handle, 0f, false)
            FaustNative.setChain(
                handle,
                EqualizerSettings(
                    enabled = true,
                    selectedEngine = AudioEngineType.FAUST_DSP_ENGINE,
                    limiterEnabled = false,
                    gains = List(10) { 0f },
                ),
            )
            assertEquals(0, FaustNative.latencySamples(handle))
            val drain = FaustNative.drain(handle, 2) ?: floatArrayOf()
            assertTrue("Faust drained look-ahead samples while the limiter was off", drain.isEmpty())
            FaustNative.setParameters(handle, 0f, true)
            assertTrue(FaustNative.latencySamples(handle) > 0)
            val limitedDrain = FaustNative.drain(handle, 2)
            assertNotNull(limitedDrain)
            assertTrue(limitedDrain!!.isNotEmpty())
        } finally {
            FaustNative.release(handle)
        }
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

    @Test fun sotfAppliesTheSixtyFourthEqBand() {
        fun process(boostLast: Boolean): Double {
            val handle = SotfRustNative.create(48_000, 2)
            assertTrue(handle != 0L)
            try {
                // All 64 filters are enabled, including 63 nonzero, disjoint
                // low gains; the last filter must reach the fourth Rust stage.
                val bands = FloatArray(64 * 5) { offset ->
                    val band = offset / 5
                    when (offset % 5) {
                        0 -> if (band == 63) 1_000f else 40f + band * 130f
                        1 -> if (band == 63) (if (boostLast) 6f else 0f) else .05f
                        2 -> 2f
                        3 -> 0f
                        else -> 1f
                    }
                }
                assertTrue("SotF rejected 64 filters", SotfRustNative.setEq(handle, bands))
                val input = FloatArray(24_000) { i -> (.1 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (i / 2) / 48_000.0)).toFloat() }
                val output = SotfRustNative.process(handle, input)
                assertNotNull(output)
                assertTrue(output!!.all { it.isFinite() })
                return output.takeLast(4_800).map { it * it }.average()
            } finally { SotfRustNative.release(handle) }
        }
        assertTrue("SotF ignored filter 64", process(true) > process(false) * 2.0)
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

    @Test fun sotfAcceptsDeviceCorrectionChainWithClarity() {
        val handle = SotfRustNative.create(48_000, 2)
        assertTrue(handle != 0L)
        try {
            val bands = FloatArray(20 * 5) { index ->
                when (index % 5) {
                    0 -> 80f + (index / 5) * 400f
                    1 -> 0f
                    2 -> 1f
                    3 -> 0f
                    else -> 1f
                }
            }
            assertTrue("SotF rejected a 20-band chain plus clarity", SotfRustNative.setEq(handle, bands, 3f, true))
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


    @Test fun sotfReportsGainAndOptionApplyResults() {
        val handle = SotfRustNative.create(48_000, 2)
        assertTrue(handle != 0L)
        try {
            assertTrue(SotfRustNative.setGain(handle, 3f))
            assertTrue(SotfRustNative.setOptions(handle, true, 1.2f, true, true, -18f, 2f, true))
            assertTrue(!SotfRustNative.setGain(0L, 3f))
            assertTrue(!SotfRustNative.setOptions(0L, false, 1f))
            assertTrue(!SotfRustNative.setEq(handle, floatArrayOf(1_000f, 3f, 1f), 0f, false))
        } finally {
            SotfRustNative.release(handle)
        }
    }


    @Test fun ffmpegVariableBlocksMatchSingleBlockAfterCompensation() {
        val settings = EqualizerSettings(
            enabled = true,
            selectedEngine = AudioEngineType.FFMPEG_AUDIO_ENGINE,
            limiterEnabled = true,
            gains = List(10) { if (it == 5) .4f else 0f },
        )
        val signal = FloatArray(9_600) { index ->
            (.2 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
        }
        val engine = FfmpegNativeDspEngine()
        try {
            engine.configure(48_000, 2)
            engine.setSettings(settings)
            val whole = ArrayList<Float>()
            engine.process(signal).forEach { whole.add(it) }
            engine.drain().forEach { whole.add(it) }
            engine.reset()
            engine.setSettings(settings)
            val chunked = ArrayList<Float>()
            var offset = 0
            val sizes = intArrayOf(64, 250, 1_024, 18, 2_048, 512)
            var sizeIndex = 0
            while (offset < signal.size) {
                val take = sizes[sizeIndex % sizes.size].coerceAtMost(signal.size - offset).let { it - (it % 2) }.coerceAtLeast(2)
                engine.process(signal.copyOfRange(offset, offset + take)).forEach { chunked.add(it) }
                offset += take
                sizeIndex++
            }
            engine.drain().forEach { chunked.add(it) }
            assertTrue(
                "FFmpeg produced extra frames for chunked input: whole=${whole.size} chunked=${chunked.size} input=${signal.size}",
                chunked.size <= signal.size + 2_048 && whole.size <= signal.size + 2_048,
            )
            assertTrue(
                "FFmpeg produced a different number of frames for chunked input: whole=${whole.size} chunked=${chunked.size}",
                kotlin.math.abs(whole.size - chunked.size) <= 4,
            )
            val count = minOf(whole.size, chunked.size)
            var error = 0.0
            for (index in 0 until count) {
                val delta = whole[index] - chunked[index]
                error += delta * delta
            }
            assertTrue("FFmpeg PCM depended on block size: mse=${error / count}", count > 1_000 && error / count < 1e-4)
        } finally {
            engine.close()
        }
    }


    @Test fun ffmpegRejectedLiveUpdateKeepsPreviousGraph() {
        val initial = EqualizerSettings(
            enabled = true,
            selectedEngine = AudioEngineType.FFMPEG_AUDIO_ENGINE,
            limiterEnabled = false,
            gains = listOf(0f),
            frequenciesHz = listOf(1_000f),
            q = listOf(1f),
            filterTypes = listOf(ParametricFilterType.BELL),
            bandEnabled = listOf(true),
        )
        val handle = FfmpegNative.createFilterGraph(48_000, 2, initial.toFfmpegFilterSpec(2))
        assertTrue(handle != 0L)
        try {
            val input = FloatArray(4_800) { index ->
                (.15 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * (index / 2) / 48_000.0)).toFloat()
            }
            val baseline = FfmpegNative.processFilterGraph(handle, input)
            assertNotNull(baseline)
            val rejected = FfmpegNative.updateFilterGraphSpec(
                handle,
                "volume(volume=6.0dB:precision=float);equalizer(f=not-a-number:width_type=q:width=1.0:g=6.0);aformat(sample_fmts=flt)",
            )
            assertTrue("FFmpeg accepted an invalid live EQ command", !rejected)
            val restored = FfmpegNative.processFilterGraph(handle, input)
            assertNotNull(restored)
            val baselinePower = baseline!!.takeLast(2_400).map { it * it }.average()
            val restoredPower = restored!!.takeLast(2_400).map { it * it }.average()
            assertTrue(
                "Rejected FFmpeg update changed the previous graph: baseline=$baselinePower restored=$restoredPower",
                restoredPower < baselinePower * 1.4 && restoredPower > baselinePower * 0.6,
            )
        } finally {
            FfmpegNative.releaseFilterGraph(handle)
        }
    }


    private fun bandPower(samples: FloatArray, frequencyHz: Double): Double {
        var re = 0.0
        var im = 0.0
        val frames = 2_400
        val startFrame = samples.size / 2 - frames
        for (index in 0 until frames) {
            val sample = samples[(startFrame + index) * 2].toDouble()
            val angle = 2.0 * Math.PI * frequencyHz * index / 48_000.0
            re += sample * kotlin.math.cos(angle)
            im += sample * kotlin.math.sin(angle)
        }
        return re * re + im * im
    }
}
