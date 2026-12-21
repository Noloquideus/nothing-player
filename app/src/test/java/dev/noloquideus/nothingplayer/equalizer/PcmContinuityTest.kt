package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test


class PcmContinuityTest {
    @Before
    fun resetOwner() {
        PcmOwnerCoordinator.reset()
    }


    @After
    fun clearOwner() {
        PcmOwnerCoordinator.reset()
    }


    @Test
    fun switchingNothingDspToFirDoesNotApplyPreampTwice() {
        assertSinglePreampAcrossSwitch(
            EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, preampDb = 6f),
            EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, preampDb = 6f),
            AudioEngineType.FIR_CONVOLUTION_ENGINE,
        )
    }


    @Test
    fun switchingFirToNothingDspDoesNotApplyPreampTwice() {
        assertSinglePreampAcrossSwitch(
            EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, preampDb = 6f),
            EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, preampDb = 6f),
            AudioEngineType.NOTHING_DSP,
        )
    }


    @Test
    fun disabledEngineDoesNotDrainATail() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val enabled = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = true, gains = List(10) { if (it == 5) .6f else 0f })
            router.setSettings(enabled)
            val input = FloatArray(512) { 0.4f }
            repeat(8) { router.process(input) }
            router.setSettings(enabled.copy(enabled = false))
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && !router.disabledBypassSettled()) {
                router.process(input)
            }
            repeat(8) { router.process(input) }
            val tail = router.drain()
            assertTrue("Disabled DSP never settled", router.disabledBypassSettled())
            assertEquals(0, tail.size)
        } finally {
            router.close()
        }
    }


    @Test
    fun resetClearsProcessedHistoryBeforeTheNextSwitch() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, preampDb = 6f))
            val loud = FloatArray(1_024) { 0.5f }
            repeat(8) { router.process(loud) }
            router.reset()
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, gains = List(10) { if (it == 5) .6f else 0f }))
            val silence = FloatArray(512) { 0f }
            var leaked = 0f
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                leaked = maxOf(leaked, router.process(silence).maxOf { abs(it) })
                if (PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE && leaked >= 0f) {
                    repeat(8) { leaked = maxOf(leaked, router.process(silence).maxOf { abs(it) }) }
                    break
                }
                Thread.sleep(10)
            }
            assertTrue("Seek left pre-reset PCM in the next engine switch: peak=$leaked", leaked < 0.02f)
        } finally {
            router.close()
        }
    }


    @Test
    fun nyquistDisabledBandReturnsAfterSampleRateIncreases() {
        val parametric = ParametricEqAudioProcessor()
        val native = NativeRealtimeAudioProcessor(NativeRealtimeDspRouter())
        try {
            val profile = EqualizerSettings(
                enabled = true,
                selectedEngine = AudioEngineType.NOTHING_DSP,
                limiterEnabled = false,
                frequenciesHz = listOf(1_000f, 16_000f),
                gains = listOf(0f, .8f),
                q = listOf(1f, 1f),
                filterTypes = listOf(ParametricFilterType.BELL, ParametricFilterType.BELL),
                bandEnabled = listOf(true, true),
            )
            parametric.setSettings(profile)
            native.setSettings(profile)
            parametric.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
            native.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
            val at48 = tailPower(process(parametric, native, sine(48_000, 16_000.0, 4_096)))
            parametric.configure(AudioProcessor.AudioFormat(32_000, 2, C.ENCODING_PCM_FLOAT))
            native.configure(AudioProcessor.AudioFormat(32_000, 2, C.ENCODING_PCM_FLOAT))
            process(parametric, native, sine(32_000, 8_000.0, 2_048))
            parametric.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
            native.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
            val restored = tailPower(process(parametric, native, sine(48_000, 16_000.0, 4_096)))
            assertTrue("16 kHz band stayed disabled after returning to 48 kHz: first=$at48 restored=$restored", restored > at48 * 0.7)
        } finally {
            parametric.reset()
            native.reset()
        }
    }


    @Test
    fun latencyHoldKeepsARampContinuousAfterCrossfade() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, gains = List(10) { if (it == 5) .4f else 0f }))
            var phase = 0
            fun tone(): FloatArray = FloatArray(512) { index ->
                val sample = (.2 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * phase / 48_000.0)).toFloat()
                if (index % 2 == 1) phase++
                sample
            }
            repeat(16) { router.process(tone()) }
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false))
            var previous = 0f
            var maxJump = 0f
            var sawNothing = false
            var settled = 0
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                val output = router.process(tone())
                if (PcmOwnerCoordinator.active == AudioEngineType.NOTHING_DSP) {
                    sawNothing = true
                    settled++
                    if (settled > 8) {
                        for (index in output.indices step 2) {
                            maxJump = maxOf(maxJump, abs(output[index] - previous))
                            previous = output[index]
                        }
                    } else {
                        previous = output[output.size - 2]
                    }
                    if (settled >= 20) break
                }
                Thread.sleep(5)
            }
            assertTrue("Nothing DSP never became active", sawNothing)
            assertTrue("Crossfade dropped latency alignment: maxJump=$maxJump", maxJump < 0.08f)
        } finally {
            router.close()
        }
    }


    @Test
    fun secondEngineSwitchKeepsLatencyAlignment() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, gains = List(10) { if (it == 5) .4f else 0f }))
            var phase = 0
            fun tone(): FloatArray = FloatArray(512) { index ->
                val sample = (.2 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * phase / 48_000.0)).toFloat()
                if (index % 2 == 1) phase++
                sample
            }
            repeat(16) { router.process(tone()) }
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false))
            waitUntil(router, ::tone, AudioEngineType.NOTHING_DSP)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, gains = List(10) { if (it == 5) .4f else 0f }))
            var previous = 0f
            var maxJump = 0f
            var sawFir = false
            var settled = 0
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                val output = router.process(tone())
                if (output.isEmpty()) {
                    Thread.sleep(5)
                    continue
                }
                if (PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                    sawFir = true
                    settled++
                    if (settled > 8) {
                        for (index in output.indices step 2) {
                            maxJump = maxOf(maxJump, abs(output[index] - previous))
                            previous = output[index]
                        }
                    } else {
                        previous = output[output.size - 2]
                    }
                    if (settled >= 20) break
                }
                Thread.sleep(5)
            }
            assertTrue("FIR never became active on the second switch", sawFir)
            assertTrue("Second switch dropped latency alignment: maxJump=$maxJump", maxJump < 0.08f)
        } finally {
            router.close()
        }
    }


    @Test
    fun uniqueMarkersAreNotRepeatedOrDroppedAcrossASwitch() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            var marker = 1
            fun block(): FloatArray = FloatArray(256) { marker / 10_000f }.also { marker++ }
            val seen = mutableListOf<Float>()
            repeat(6) { seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 } }
            router.setSettings(flat.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && PcmOwnerCoordinator.active != AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                val output = router.process(block())
                if (output.isNotEmpty()) seen += output.filterIndexed { index, _ -> index % 2 == 0 }
                Thread.sleep(5)
            }
            repeat(8) {
                val output = router.process(block())
                if (output.isNotEmpty()) seen += output.filterIndexed { index, _ -> index % 2 == 0 }
            }
            seen += router.drain().filterIndexed { index, _ -> index % 2 == 0 }
            val markers = seen.filter { it >= 1f / 10_000f }
            val counts = markers.groupingBy { it }.eachCount()
            val repeated = counts.filter { it.value > 128 }
            assertTrue("PCM markers repeated across the switch: $repeated", repeated.isEmpty())
            assertTrue("FIR never became active", PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE)
            val ordered = markers.map { value -> kotlin.math.round(value * 10_000f).toInt() }
            val unique = ordered.distinct()
            assertEquals("Switch repeated PCM markers: $ordered", unique.size, ordered.chunked(128).size)
            for (index in 1 until unique.size) {
                assertEquals("PCM markers left chronological order", unique[index - 1] + 1, unique[index])
            }
            assertEquals("Switch dropped PCM markers: seen=${unique.size} generated=${marker - 1}", marker - 1, unique.last())
        } finally {
            router.close()
        }
    }


    @Test
    fun switchingNothingDspToFirDoesNotReplayRecentPcmMarkers() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            var marker = 1
            fun block(): FloatArray = FloatArray(256) { marker / 10_000f }.also { marker++ }
            val recent = mutableListOf<Float>()
            repeat(8) {
                val value = marker / 10_000f
                recent += value
                router.process(block())
            }
            val replayWindow = recent.takeLast(4).toSet()
            router.setSettings(flat.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, gains = List(10) { if (it == 5) .4f else 0f }))
            val seen = mutableListOf<Float>()
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && PcmOwnerCoordinator.active != AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 }
                Thread.sleep(5)
            }
            repeat(8) { seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 } }
            seen += router.drain().filterIndexed { index, _ -> index % 2 == 0 }
            val replayed = seen.filter { it in replayWindow }
            assertTrue("FIR never became active", PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE)
            assertTrue("Nothing DSP to FIR replayed recent PCM markers: $replayed", replayed.isEmpty())
        } finally {
            router.close()
        }
    }


    @Test
    fun audioFxNullEngineSwitchCompletesAfterExtraProcessBlocksDuringPrepare() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false))
            val input = FloatArray(256) { 0.2f }
            repeat(6) { router.process(input) }
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.ANDROID_AUDIO_FX, limiterEnabled = false))
            val deadline = System.currentTimeMillis() + 5_000
            var completed = false
            while (System.currentTimeMillis() < deadline) {
                router.process(input)
                router.process(input)
                router.process(input)
                if (PcmOwnerCoordinator.ownsAudioFx()) {
                    completed = true
                    break
                }
                Thread.sleep(5)
            }
            assertTrue("AudioFX switch hung after extra process() blocks during prepare; active=${PcmOwnerCoordinator.active}", completed)
            val output = router.process(input)
            assertTrue("AudioFX passthrough dropped PCM", output.isNotEmpty() && output.maxOf { abs(it) } > 0.05f)
        } finally {
            router.close()
        }
    }


    @Test
    fun audioFxSwitchDoesNotHangWhenConfirmationIsRequired() {
        val router = NativeRealtimeDspRouter()
        PcmOwnerCoordinator.setListener { }
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false))
            val input = FloatArray(256) { 0.2f }
            repeat(4) { router.process(input) }
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.ANDROID_AUDIO_FX, limiterEnabled = false))
            repeat(6) { router.process(input) }
            assertTrue("Software owner was released before AudioFX confirmation", PcmOwnerCoordinator.ownsNothingDsp())
            PcmOwnerCoordinator.markAudioFxPrepared(true)
            val deadline = System.currentTimeMillis() + 5_000
            var completed = false
            while (System.currentTimeMillis() < deadline) {
                router.process(input)
                if (PcmOwnerCoordinator.ownsAudioFx()) {
                    completed = true
                    break
                }
                Thread.sleep(5)
            }
            assertTrue("AudioFX switch hung after confirmation; active=${PcmOwnerCoordinator.active}", completed)
        } finally {
            PcmOwnerCoordinator.setListener(null)
            router.close()
        }
    }


    @Test
    fun audioFxPassthroughKeepsHeldAlignment() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val fir = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, gains = List(10) { if (it == 5) .4f else 0f })
            router.setSettings(fir)
            val input = FloatArray(256) { 0.2f }
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && PcmOwnerCoordinator.active != AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                router.process(input)
                Thread.sleep(5)
            }
            repeat(8) { router.process(input) }
            assertTrue("FIR never became active", PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE)
            router.setSettings(fir.copy(selectedEngine = AudioEngineType.ANDROID_AUDIO_FX, gains = List(10) { 0f }))
            var aligned = false
            while (System.currentTimeMillis() < deadline) {
                val output = router.process(input)
                if (PcmOwnerCoordinator.ownsAudioFx()) {
                    assertEquals(0, output.size % 2)
                    assertTrue("AudioFX passthrough dropped PCM", output.isNotEmpty())
                    val marker = FloatArray(input.size) { 0.77f }
                    val held = router.process(marker)
                    aligned = router.latencySamples() > marker.size / 2 && !held.contentEquals(marker)
                    break
                }
                Thread.sleep(5)
            }
            assertTrue("AudioFX passthrough dropped held alignment", aligned)
        } finally {
            router.close()
        }
    }


    @Test
    fun softwareDspWaitsUntilAudioFxIsDisarmed() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false)
            router.setSettings(nothing)
            val input = FloatArray(256) { 0.2f }
            repeat(4) { router.process(input) }
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.ANDROID_AUDIO_FX))
            val ready = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < ready && !PcmOwnerCoordinator.ownsAudioFx()) {
                router.process(input)
                Thread.sleep(5)
            }
            assertTrue("AudioFX never became the PCM owner", PcmOwnerCoordinator.ownsAudioFx())
            PcmOwnerCoordinator.setListener { }
            router.setSettings(nothing)
            repeat(12) { router.process(input) }
            assertTrue("Software DSP took PCM before AudioFX was disarmed", PcmOwnerCoordinator.ownsAudioFx())
            PcmOwnerCoordinator.markAudioFxDisarmed()
            var returned = false
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                router.process(input)
                if (PcmOwnerCoordinator.ownsNothingDsp()) {
                    returned = true
                    break
                }
                Thread.sleep(5)
            }
            assertTrue("Software DSP did not start after AudioFX was disarmed", returned)
        } finally {
            PcmOwnerCoordinator.setListener(null)
            router.close()
        }
    }


    @Test
    fun limiterLatencyIncreaseDoesNotReplayMarkers() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            var marker = 1
            fun block(): FloatArray = FloatArray(256) { marker / 10_000f }.also { marker++ }
            val seen = mutableListOf<Float>()
            repeat(8) { seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 } }
            router.setSettings(flat.copy(limiterEnabled = true))
            val deadline = System.currentTimeMillis() + 5_000
            var skipped = 0
            while (System.currentTimeMillis() < deadline && router.latencySamples() == 0) {
                seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 }
                Thread.sleep(5)
            }
            val latency = router.latencySamples()
            while (skipped < latency) {
                val output = router.process(block())
                seen += output.filterIndexed { index, _ -> index % 2 == 0 }
                skipped += output.size / 2
            }
            repeat(12) { seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 } }
            seen += router.drain().filterIndexed { index, _ -> index % 2 == 0 }
            val ordered = seen.mapNotNull { value ->
                val scaled = value * 10_000f
                val nearest = kotlin.math.round(scaled).toInt()
                if (nearest >= 1 && kotlin.math.abs(scaled - nearest) < 0.05f) nearest else null
            }
            assertTrue("Limiter latency never engaged", router.latencySamples() > 0)
            for (index in 1 until ordered.size) {
                assertTrue("Latency increase replayed PCM marker ${ordered[index - 1]} then ${ordered[index]} seen=$ordered", ordered[index] >= ordered[index - 1])
            }
            val unique = ordered.distinct()
            for (index in 1 until unique.size) {
                assertEquals("Latency increase skipped or reordered PCM markers", unique[index - 1] + 1, unique[index])
            }
        } finally {
            router.close()
        }
    }


    @Test
    fun disabledAudioFxSwitchDoesNotWaitForConfirmation() {
        val router = NativeRealtimeDspRouter()
        PcmOwnerCoordinator.setListener { }
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false))
            val input = FloatArray(256) { 0.2f }
            repeat(4) { router.process(input) }
            router.setSettings(EqualizerSettings(enabled = false, selectedEngine = AudioEngineType.ANDROID_AUDIO_FX, limiterEnabled = false))
            val deadline = System.currentTimeMillis() + 5_000
            var completed = false
            while (System.currentTimeMillis() < deadline) {
                router.process(input)
                if (PcmOwnerCoordinator.ownsAudioFx() || PcmOwnerCoordinator.requested == AudioEngineType.ANDROID_AUDIO_FX && !PcmOwnerCoordinator.preparing) {
                    completed = PcmOwnerCoordinator.ownsAudioFx()
                    if (completed) break
                }
                Thread.sleep(5)
            }
            assertTrue("Disabled AudioFX switch hung waiting for confirmation; active=${PcmOwnerCoordinator.active} preparing=${PcmOwnerCoordinator.preparing}", PcmOwnerCoordinator.ownsAudioFx())
        } finally {
            PcmOwnerCoordinator.setListener(null)
            router.close()
        }
    }


    @Test
    fun fifoOverflowKeepsChronologicalLeftoverFrames() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.transitionFifoMaxSamples = 64
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            var marker = 1
            fun block(): FloatArray = FloatArray(256) { marker / 10_000f }.also { marker++ }
            val seen = mutableListOf<Float>()
            repeat(4) { seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 } }
            router.setSettings(flat.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && PcmOwnerCoordinator.active != AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                val output = router.process(block())
                if (output.isNotEmpty()) seen += output.filterIndexed { index, _ -> index % 2 == 0 }
                Thread.sleep(5)
            }
            repeat(6) {
                val output = router.process(block())
                if (output.isNotEmpty()) seen += output.filterIndexed { index, _ -> index % 2 == 0 }
            }
            seen += router.drain().filterIndexed { index, _ -> index % 2 == 0 }
            val ordered = seen.mapNotNull { value ->
                val scaled = value * 10_000f
                val nearest = kotlin.math.round(scaled).toInt()
                if (nearest >= 1 && abs(scaled - nearest) < 0.05f) nearest else null
            }
            assertTrue("FIR never became active after FIFO overflow", PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE)
            val unique = ordered.distinct()
            for (index in 1 until unique.size) {
                assertEquals("FIFO overflow leftover frames left chronological order", unique[index - 1] + 1, unique[index])
            }
            assertEquals("FIFO overflow dropped leftover markers: seen=${unique.size} generated=${marker - 1}", marker - 1, unique.last())
            assertTrue("Transition pending grew past the FIFO cap: ${router.transitionPendingSamples()}", router.transitionPendingSamples() <= router.transitionFifoMaxSamples * 2)
        } finally {
            router.close()
        }
    }


    @Test
    fun drainPendingIntoHonorsTheCallerRoomAndKeepsFrameAlignment() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f }))
            val input = FloatArray(256) { index -> (index + 1) / 1_000f }
            val first = FloatArray(64)
            assertEquals(64, router.processInto(input, first))
            val oversized = FloatArray(512)
            val drained = router.drainPendingInto(oversized, 32)
            assertEquals(32, drained)
            assertEquals(router.pendingOutputSamples() + 32 + 64, input.size)
            for (index in 0 until 32) {
                assertEquals(input[64 + index], oversized[index], 0.0001f)
            }
        } finally {
            router.close()
        }
    }


    @Test
    fun sixChannelShortOutputKeepsInterleavedFramesIntact() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 6)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f }))
            val input = FloatArray(60) { index -> (index + 1).toFloat() }
            val first = FloatArray(5)
            val written = router.processInto(input, first)
            assertEquals(0, written % 6)
            val rest = FloatArray(60)
            val drained = router.drainPendingInto(rest, rest.size)
            val combined = first.copyOf(written) + rest.copyOf(drained)
            assertEquals(0, combined.size % 6)
            for (index in combined.indices) {
                assertEquals(input[index], combined[index], 0.0001f)
            }
        } finally {
            router.close()
        }
    }


    @Test
    fun shortProcessIntoKeepsLeftoverMarkersForTheNextDrain() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f }))
            val input = FloatArray(256) { index -> (index + 1) / 1_000f }
            val first = FloatArray(64)
            val written = router.processInto(input, first)
            assertEquals(64, written)
            assertTrue(router.pendingOutputSamples() > 0)
            val rest = FloatArray(router.pendingOutputSamples())
            val drained = router.drainPendingInto(rest)
            assertEquals(rest.size, drained)
            val combined = first + rest
            assertEquals(input.size, combined.size)
            for (index in input.indices) {
                assertEquals(input[index], combined[index], 0.0001f)
            }
            assertEquals(0, router.pendingOutputSamples())
        } finally {
            router.close()
        }
    }


    @Test
    fun quietPassageDoesNotReplayUndelayedMarkersAfterLatencyFill() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            var marker = 1
            fun block(value: Float): FloatArray = FloatArray(256) { value }
            val seen = mutableListOf<Int>()
            fun collect(output: FloatArray) {
                output.filterIndexed { index, _ -> index % 2 == 0 }.forEach { sample ->
                    val nearest = kotlin.math.round(sample * 10_000f).toInt()
                    if (nearest >= 1) seen += nearest
                }
            }
            repeat(4) {
                collect(router.process(block(marker / 10_000f)))
                marker++
            }
            router.setSettings(flat.copy(limiterEnabled = true))
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && router.latencySamples() == 0) {
                collect(router.process(FloatArray(256) { 0f }))
                Thread.sleep(5)
            }
            repeat(6) {
                collect(router.process(block(marker / 10_000f)))
                marker++
            }
            collect(router.drain())
            val unique = seen.distinct()
            for (index in 1 until unique.size) {
                assertEquals("Latency fill replayed or reordered markers", unique[index - 1] + 1, unique[index])
            }
            assertTrue("Latency fill dropped the first marker", unique.first() == 1)
        } finally {
            router.close()
        }
    }


    @Test
    fun longSilenceDuringLatencyFillDoesNotReplayMarkers() {
        assertLimiterMarkersStayOrdered(48_000, silenceBlocks = 24)
    }


    @Test
    fun impulseOnBlockBoundarySurvivesLatencyFillOnce() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            val lead = FloatArray(256) { 0.05f }
            repeat(6) { router.process(lead) }
            router.setSettings(flat.copy(limiterEnabled = true))
            val collected = mutableListOf<Float>()
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && router.latencySamples() == 0) {
                collected += router.process(lead).toList()
                Thread.sleep(5)
            }
            val impulse = FloatArray(256) { 0.05f }
            impulse[254] = 0.8f
            impulse[255] = 0.8f
            collected += router.process(impulse).toList()
            repeat(10) { collected += router.process(lead).toList() }
            collected += router.drain().toList()
            val peaks = collected.filterIndexed { index, sample -> index % 2 == 0 && sample > 0.4f }
            assertTrue("Limiter latency never engaged", router.latencySamples() > 0)
            assertEquals("Block-boundary impulse was replayed or dropped: $peaks", 1, peaks.size)
        } finally {
            router.close()
        }
    }


    @Test
    fun limiterLatencyFillKeepsMarkersAt44100() {
        assertLimiterMarkersStayOrdered(44_100, silenceBlocks = 0)
    }


    @Test
    fun firLatencySwitchDoesNotReplayMarkers() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            var marker = 1
            fun block(): FloatArray = FloatArray(256) { marker / 10_000f }.also { marker++ }
            val seen = mutableListOf<Int>()
            fun collect(output: FloatArray) {
                if (output.size < 2) return
                val mid = output[(output.size / 4) * 2]
                val nearest = kotlin.math.round(mid * 10_000f).toInt()
                if (nearest >= 1) seen += nearest
            }
            repeat(8) { collect(router.process(block())) }
            router.setSettings(flat.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, gains = List(10) { if (it == 5) .4f else 0f }))
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && (PcmOwnerCoordinator.active != AudioEngineType.FIR_CONVOLUTION_ENGINE || router.latencySamples() < 1_024)) {
                collect(router.process(block()))
                Thread.sleep(5)
            }
            repeat(16) { collect(router.process(block())) }
            collect(router.drain())
            assertTrue("FIR never became active", PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE)
            assertEquals("FIR latency was not 1024", 1_024, router.latencySamples())
            for (index in 1 until seen.size) {
                assertTrue("FIR switch replayed marker ${seen[index - 1]} then ${seen[index]} seen=$seen", seen[index] >= seen[index - 1])
            }
        } finally {
            router.close()
        }
    }


    @Test
    fun limiterLatencyFillDoesNotInsertSilenceOnANonZeroInput() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            val input = FloatArray(256) { 0.22f }
            repeat(8) { router.process(input) }
            router.setSettings(flat.copy(limiterEnabled = true))
            var silent = 0
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && router.latencySamples() == 0) {
                val output = router.process(input)
                if (output.isEmpty() || output.maxOf { abs(it) } < 0.01f) silent++
                Thread.sleep(5)
            }
            repeat(8) {
                val output = router.process(input)
                if (output.isEmpty() || output.maxOf { abs(it) } < 0.01f) silent++
            }
            assertTrue("Limiter latency never engaged", router.latencySamples() > 0)
            assertTrue("Latency fill inserted silence on a non-zero input: silent=$silent", silent == 0)
        } finally {
            router.close()
        }
    }


    @Test
    fun audioFxActivationFailureRestoresSoftwareOwnerWithoutStickingBypass() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, preampDb = 6f)
            router.setSettings(nothing)
            val input = FloatArray(256) { 0.2f }
            repeat(6) { router.process(input) }
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.ANDROID_AUDIO_FX))
            val ready = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < ready && !PcmOwnerCoordinator.ownsAudioFx()) {
                router.process(input)
                Thread.sleep(5)
            }
            assertTrue("AudioFX never became the PCM owner", PcmOwnerCoordinator.ownsAudioFx())
            PcmOwnerCoordinator.rejectAudioFxActivation()
            var restored = false
            var peak = 0f
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                peak = maxOf(peak, router.process(input).maxOf { abs(it) })
                if (PcmOwnerCoordinator.ownsNothingDsp() && peak > 0.25f) {
                    restored = true
                    break
                }
                Thread.sleep(5)
            }
            assertTrue("Software DSP did not return after AudioFX activation failed", restored)
            assertTrue("Software restore left bypass stuck: peak=$peak", peak > 0.25f)
        } finally {
            router.close()
        }
    }


    @Test
    fun audioFxFailureDuringFadeRestoresSoftwareOnce() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, preampDb = 6f)
            router.setSettings(nothing)
            val input = FloatArray(256) { 0.2f }
            repeat(6) { router.process(input) }
            router.setSettings(nothing.copy(limiterEnabled = true))
            repeat(2) { router.process(input) }
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.ANDROID_AUDIO_FX, limiterEnabled = true))
            val ready = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < ready && !PcmOwnerCoordinator.ownsAudioFx()) {
                router.process(input)
                Thread.sleep(5)
            }
            PcmOwnerCoordinator.rejectAudioFxActivation()
            var restored = false
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                router.process(input)
                if (PcmOwnerCoordinator.ownsNothingDsp()) {
                    restored = true
                    break
                }
                Thread.sleep(5)
            }
            assertTrue("Software DSP did not return after AudioFX failed during fade", restored)
            assertTrue("Restored software stayed silent", router.process(input).maxOf { abs(it) } > 0.05f)
        } finally {
            router.close()
        }
    }


    @Test
    fun audioFxFailureThenSeekKeepsSoftwareAudible() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, preampDb = 6f)
            router.setSettings(nothing)
            val input = FloatArray(256) { 0.2f }
            repeat(6) { router.process(input) }
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.ANDROID_AUDIO_FX))
            val ready = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < ready && !PcmOwnerCoordinator.ownsAudioFx()) {
                router.process(input)
                Thread.sleep(5)
            }
            PcmOwnerCoordinator.rejectAudioFxActivation()
            router.process(input)
            router.reset()
            var peak = 0f
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                peak = maxOf(peak, router.process(input).maxOf { abs(it) })
                if (PcmOwnerCoordinator.ownsNothingDsp() && peak > 0.05f) break
                Thread.sleep(5)
            }
            assertTrue("Seek after AudioFX failure silenced software DSP: peak=$peak", peak > 0.05f)
        } finally {
            router.close()
        }
    }


    @Test
    fun rapidEngineSwitchesDoNotHang() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val engines = listOf(
                AudioEngineType.NOTHING_DSP,
                AudioEngineType.FIR_CONVOLUTION_ENGINE,
                AudioEngineType.ANDROID_AUDIO_FX,
                AudioEngineType.NOTHING_DSP,
                AudioEngineType.FIR_CONVOLUTION_ENGINE,
            )
            val input = FloatArray(256) { 0.15f }
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false))
            repeat(4) { router.process(input) }
            val deadline = System.currentTimeMillis() + 5_000
            engines.forEach { engine ->
                router.setSettings(EqualizerSettings(enabled = true, selectedEngine = engine, limiterEnabled = false, gains = List(10) { if (it == 5) .3f else 0f }))
                repeat(3) {
                    val output = router.process(input)
                    assertTrue("Rapid switch produced a hung empty stall", output.isNotEmpty() || System.currentTimeMillis() < deadline)
                }
            }
            var settled = false
            while (System.currentTimeMillis() < deadline) {
                val output = router.process(input)
                if (output.isNotEmpty() && PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                    settled = true
                    break
                }
                Thread.sleep(5)
            }
            assertTrue("Rapid engine switches hung before FIR became active; active=${PcmOwnerCoordinator.active}", settled)
        } finally {
            router.close()
        }
    }


    @Test
    fun lateCatchUpKeepsTheActiveEngine() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.maxCatchUpRounds = 1
            router.catchUpDeadlineMs = 1L
            router.engineFactory = { type ->
                if (type == AudioEngineType.FIR_CONVOLUTION_ENGINE) SlowPassthroughEngine() else null
            }
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false)
            router.setSettings(nothing)
            val input = FloatArray(256) { 0.2f }
            repeat(6) { router.process(input) }
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            val deadline = System.currentTimeMillis() + 5_000
            var peak = 0f
            while (System.currentTimeMillis() < deadline) {
                peak = maxOf(peak, router.process(input).maxOf { abs(it) })
                if (!PcmOwnerCoordinator.preparing && PcmOwnerCoordinator.active == AudioEngineType.NOTHING_DSP) break
                Thread.sleep(5)
            }
            assertEquals(AudioEngineType.NOTHING_DSP, PcmOwnerCoordinator.active)
            assertTrue("Active DSP went silent after catch-up was abandoned: peak=$peak", peak > 0.05f)
        } finally {
            router.close()
        }
    }


    @Test
    fun warmedCatchUpHonorsTheSharedDeadline() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            var now = 1_000_000_000L
            router.catchUpNowNs = { now }
            router.catchUpDeadlineMs = 20L
            router.maxCatchUpRounds = 64
            router.engineFactory = { type ->
                if (type == AudioEngineType.FIR_CONVOLUTION_ENGINE) SlowPassthroughEngine() else null
            }
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false)
            router.setSettings(nothing)
            val input = FloatArray(256) { 0.2f }
            repeat(6) { router.process(input) }
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && PcmOwnerCoordinator.active != AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                router.process(input)
                now += 30_000_000L
                Thread.sleep(5)
                if (!PcmOwnerCoordinator.preparing && PcmOwnerCoordinator.active == AudioEngineType.NOTHING_DSP && now > 1_000_000_000L + 80_000_000L) break
            }
            assertEquals(AudioEngineType.NOTHING_DSP, PcmOwnerCoordinator.active)
            assertTrue("Slow catch-up stayed active past the deadline", router.process(input).maxOf { abs(it) } > 0.05f)
        } finally {
            router.close()
        }
    }


    @Test
    fun seekDuringCatchUpKeepsTheActiveEngineUntilTheNewEpochWarms() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.engineFactory = { type ->
                if (type == AudioEngineType.FIR_CONVOLUTION_ENGINE) SlowPassthroughEngine() else null
            }
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, preampDb = 6f)
            router.setSettings(nothing)
            val loud = FloatArray(256) { 0.4f }
            repeat(6) { router.process(loud) }
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            repeat(2) { router.process(loud) }
            router.reset()
            val silence = FloatArray(256) { 0f }
            var leaked = 0f
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                leaked = maxOf(leaked, router.process(silence).maxOf { abs(it) })
                if (PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE) break
                Thread.sleep(5)
            }
            assertTrue("Seek during catch-up leaked pre-seek audio: leaked=$leaked", leaked < 0.05f)
        } finally {
            router.close()
        }
    }


    @Test
    fun sampleRateChangeDuringCatchUpKeepsNothingDspAudible() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.engineFactory = { type ->
                if (type == AudioEngineType.FIR_CONVOLUTION_ENGINE) SlowPassthroughEngine() else null
            }
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false)
            router.setSettings(nothing)
            val input = FloatArray(256) { 0.2f }
            repeat(6) { router.process(input) }
            router.setSettings(nothing.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            repeat(2) { router.process(input) }
            router.configure(44_100, 2)
            router.setSettings(nothing)
            var peak = 0f
            repeat(8) { peak = maxOf(peak, router.process(input).maxOf { abs(it) }) }
            assertEquals(AudioEngineType.NOTHING_DSP, PcmOwnerCoordinator.active)
            assertTrue("Sample-rate change during catch-up silenced DSP: peak=$peak", peak > 0.05f)
        } finally {
            router.close()
        }
    }


    @Test
    fun disableDuringCrossfadeKeepsQueuedPcm() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            var marker = 1
            fun block(): FloatArray = FloatArray(256) { marker / 10_000f }.also { marker++ }
            val seen = mutableListOf<Float>()
            repeat(6) { seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 } }
            router.setSettings(flat.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && PcmOwnerCoordinator.active != AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                val output = router.process(block())
                if (output.isNotEmpty()) seen += output.filterIndexed { index, _ -> index % 2 == 0 }
                Thread.sleep(5)
            }
            router.process(block())
            router.setSettings(flat.copy(enabled = false, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE))
            seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 }
            seen += router.drain().filterIndexed { index, _ -> index % 2 == 0 }
            val markers = seen.filter { it >= 1f / 10_000f }
            assertTrue("Disable during crossfade dropped queued PCM: seen=${markers.size} generated=${marker - 1}", markers.size >= 8)
            assertEquals(0, router.drain().size)
        } finally {
            router.close()
        }
    }


    @Test
    fun drainEmitsHeldLatencyAlignmentTailWhenDspTurnsOff() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, gains = List(10) { if (it == 5) .5f else 0f }))
            val input = FloatArray(512) { 0.25f }
            repeat(12) { router.process(input) }
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false))
            waitUntil(router, { input }, AudioEngineType.NOTHING_DSP)
            repeat(4) { router.process(input) }
            router.setSettings(EqualizerSettings(enabled = false, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false))
            router.process(input)
            val tail = router.drain()
            assertTrue("Disabling DSP dropped the held latency tail: size=${tail.size}", tail.isNotEmpty())
        } finally {
            router.close()
        }
    }


    @Test
    fun limiterToggleKeepsPcmContinuous() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            var phase = 0
            fun tone(): FloatArray = FloatArray(512) { index ->
                val sample = (.2 * kotlin.math.sin(2.0 * Math.PI * 1_000.0 * phase / 48_000.0)).toFloat()
                if (index % 2 == 1) phase++
                sample
            }
            repeat(12) { router.process(tone()) }
            router.setSettings(flat.copy(limiterEnabled = true))
            var previous = 0f
            var maxJump = 0f
            var silent = 0
            var skipped = 0
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                val output = router.process(tone())
                val latency = router.latencySamples()
                if (latency > 0 && skipped < latency) {
                    skipped += output.size / 2
                    if (output.size >= 2) previous = output[output.size - 2]
                    Thread.sleep(5)
                    continue
                }
                if (output.isEmpty() || output.maxOf { abs(it) } < 0.01f) silent++
                if (output.size >= 2) {
                    for (index in output.indices step 2) {
                        maxJump = maxOf(maxJump, abs(output[index] - previous))
                        previous = output[index]
                    }
                }
                if (latency > 0 && skipped >= latency && silent == 0 && maxJump < 0.08f) break
                Thread.sleep(5)
            }
            assertTrue("Limiter latency never engaged", router.latencySamples() > 0)
            assertTrue("Limiter toggle inserted silence: silent=$silent", silent == 0)
            assertTrue("Limiter toggle jumped PCM: maxJump=$maxJump", maxJump < 0.08f)
        } finally {
            router.close()
        }
    }


    @Test
    fun secondSwitchWaitsForTheActiveCrossfade() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            val nothing = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            val fir = nothing.copy(selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE)
            router.setSettings(nothing)
            var marker = 1
            fun block(): FloatArray = FloatArray(256) { marker / 10_000f }.also { marker++ }
            val seen = mutableListOf<Float>()
            repeat(6) { seen += router.process(block()).filterIndexed { index, _ -> index % 2 == 0 } }
            router.setSettings(fir)
            router.process(block())
            router.setSettings(nothing)
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && PcmOwnerCoordinator.active != AudioEngineType.NOTHING_DSP) {
                val output = router.process(block())
                if (output.isNotEmpty()) seen += output.filterIndexed { index, _ -> index % 2 == 0 }
                Thread.sleep(5)
            }
            repeat(8) {
                val output = router.process(block())
                if (output.isNotEmpty()) seen += output.filterIndexed { index, _ -> index % 2 == 0 }
            }
            val counts = seen.groupingBy { it }.eachCount()
            val repeated = counts.filter { it.value > 128 }
            assertTrue("Queued switch repeated PCM markers: $repeated", repeated.isEmpty())
            val expectedFrames = (marker - 1) * 128
            assertTrue("Queued switch lost PCM frames: output=${seen.size} input=$expectedFrames", seen.size + 768 >= expectedFrames)
        } finally {
            router.close()
        }
    }


    @Test
    fun drainEmitsHeldLatencyAlignmentTail() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, gains = List(10) { if (it == 5) .5f else 0f }))
            val input = FloatArray(512) { 0.25f }
            repeat(12) { router.process(input) }
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false))
            waitUntil(router, { input }, AudioEngineType.NOTHING_DSP)
            repeat(8) { router.process(input) }
            val tail = router.drain()
            assertTrue("Held latency alignment was not drained: size=${tail.size}", tail.isNotEmpty())
        } finally {
            router.close()
        }
    }


    @Test
    fun seekDuringPreparationDoesNotWarmFromPreSeekAudio() {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, preampDb = 6f))
            val loud = FloatArray(1_024) { 0.6f }
            repeat(8) { router.process(loud) }
            router.setSettings(EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE, limiterEnabled = false, gains = List(10) { if (it == 5) .6f else 0f }))
            router.reset()
            val silence = FloatArray(512) { 0f }
            var leaked = 0f
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                val output = router.process(silence)
                if (output.isNotEmpty()) leaked = maxOf(leaked, output.maxOf { abs(it) })
                if (PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE) {
                    repeat(8) {
                        val next = router.process(silence)
                        if (next.isNotEmpty()) leaked = maxOf(leaked, next.maxOf { abs(it) })
                    }
                    break
                }
                Thread.sleep(10)
            }
            assertTrue("Seek warmed the next engine from pre-seek PCM: peak=$leaked", leaked < 0.02f)
        } finally {
            router.close()
        }
    }


    private class SlowPassthroughEngine : RealtimeDspEngine {
        override val name: String = "Slow passthrough"
        private var closed = false


        override fun configure(sampleRate: Int, channels: Int) = Unit


        override fun setSettings(settings: EqualizerSettings) = Unit


        override fun process(input: FloatArray): FloatArray {
            Thread.sleep(40)
            return input.copyOf()
        }


        override fun reset() = Unit


        override fun close() {
            closed = true
        }
    }


    private fun waitUntil(router: NativeRealtimeDspRouter, block: () -> FloatArray, engine: AudioEngineType) {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            router.process(block())
            if (PcmOwnerCoordinator.active == engine) return
            Thread.sleep(5)
        }
        throw AssertionError("Engine $engine did not become active")
    }


    private fun assertSinglePreampAcrossSwitch(from: EqualizerSettings, to: EqualizerSettings, target: AudioEngineType) {
        val parametric = ParametricEqAudioProcessor()
        val native = NativeRealtimeAudioProcessor(NativeRealtimeDspRouter())
        try {
            apply(parametric, native, from)
            val input = FloatArray(512) { 0.2f }
            val before = process(parametric, native, input)
            assertTrue(before.maxOf { abs(it) } > 0.35f)
            apply(parametric, native, to)
            var peak = 0f
            var settled = 0
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                val output = process(parametric, native, input)
                peak = maxOf(peak, output.maxOf { abs(it) })
                if (PcmOwnerCoordinator.active == target) settled++
                if (settled >= 24) break
                Thread.sleep(10)
            }
            assertTrue("$target never became active", PcmOwnerCoordinator.active == target)
            assertTrue("Engines applied preamp twice: peak=$peak", peak < 0.5f)
        } finally {
            parametric.reset()
            native.reset()
        }
    }


    private fun apply(parametric: ParametricEqAudioProcessor, native: NativeRealtimeAudioProcessor, settings: EqualizerSettings) {
        parametric.setSettings(settings)
        native.setSettings(settings)
        val format = AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT)
        parametric.configure(format)
        native.configure(format)
    }


    private fun process(parametric: ParametricEqAudioProcessor, native: NativeRealtimeAudioProcessor, samples: FloatArray): FloatArray {
        parametric.queueInput(floatBuffer(samples))
        native.queueInput(parametric.getOutput().order(ByteOrder.LITTLE_ENDIAN))
        return readFloats(native.getOutput())
    }


    private fun process(processor: NativeRealtimeAudioProcessor, samples: FloatArray): FloatArray {
        processor.queueInput(floatBuffer(samples))
        return readFloats(processor.getOutput())
    }


    private fun assertLimiterMarkersStayOrdered(sampleRate: Int, silenceBlocks: Int) {
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(sampleRate, 2)
            val flat = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.NOTHING_DSP, limiterEnabled = false, gains = List(10) { 0f })
            router.setSettings(flat)
            var marker = 1
            fun block(): FloatArray = FloatArray(256) { marker / 10_000f }.also { marker++ }
            val seen = mutableListOf<Int>()
            fun collect(output: FloatArray) {
                output.filterIndexed { index, _ -> index % 2 == 0 }.forEach { sample ->
                    val nearest = kotlin.math.round(sample * 10_000f).toInt()
                    if (nearest >= 1) seen += nearest
                }
            }
            repeat(6) { collect(router.process(block())) }
            router.setSettings(flat.copy(limiterEnabled = true))
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && router.latencySamples() == 0) {
                if (silenceBlocks > 0) collect(router.process(FloatArray(256) { 0f }))
                else collect(router.process(block()))
                Thread.sleep(5)
            }
            repeat(silenceBlocks) { collect(router.process(FloatArray(256) { 0f })) }
            repeat(10) { collect(router.process(block())) }
            collect(router.drain())
            assertTrue("Limiter latency never engaged at $sampleRate", router.latencySamples() > 0)
            for (index in 1 until seen.size) {
                assertTrue("Latency fill replayed marker ${seen[index - 1]} then ${seen[index]} at $sampleRate", seen[index] >= seen[index - 1])
            }
            val unique = seen.distinct()
            for (index in 1 until unique.size) {
                assertEquals("Latency fill skipped markers at $sampleRate", unique[index - 1] + 1, unique[index])
            }
        } finally {
            router.close()
        }
    }


    private fun sine(sampleRate: Int, frequency: Double, frames: Int) = FloatArray(frames * 2) { index ->
        (.1 * kotlin.math.sin(2.0 * Math.PI * frequency * (index / 2) / sampleRate)).toFloat()
    }


    private fun tailPower(output: FloatArray) = output.takeLast(output.size / 2).map { it * it }.average()


    private fun floatBuffer(samples: FloatArray): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(samples.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        buffer.asFloatBuffer().put(samples)
        buffer.position(0)
        return buffer
    }


    private fun readFloats(buffer: ByteBuffer): FloatArray {
        val values = FloatArray(buffer.remaining() / 4)
        buffer.order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(values)
        return values
    }
}
