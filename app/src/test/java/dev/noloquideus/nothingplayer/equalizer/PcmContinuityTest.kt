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
            repeat(24) {
                router.process(input)
                Thread.sleep(10)
            }
            val tail = router.drain()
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
            val counts = seen.groupingBy { it }.eachCount()
            val repeated = counts.filter { it.value > 128 }
            assertTrue("PCM markers repeated across the switch: $repeated", repeated.isEmpty())
            assertTrue("FIR never became active", PcmOwnerCoordinator.active == AudioEngineType.FIR_CONVOLUTION_ENGINE)
            val ordered = seen.filter { value -> counts.getValue(value) == 128 }.distinct()
            assertTrue("Switch dropped PCM markers: seen=${ordered.size} generated=${marker - 1}", ordered.size >= 8)
            for (index in 1 until ordered.size) {
                assertTrue("PCM markers left chronological order: ${ordered[index - 1]} then ${ordered[index]}", ordered[index] > ordered[index - 1])
            }
            val expectedFrames = (marker - 1) * 128
            assertTrue("Switch lost PCM frames: output=${seen.size} input=$expectedFrames", seen.size + 512 >= expectedFrames)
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
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline) {
                val output = router.process(tone())
                if (output.isEmpty() || output.maxOf { abs(it) } < 0.01f) silent++
                if (output.size >= 2) {
                    for (index in output.indices step 2) {
                        maxJump = maxOf(maxJump, abs(output[index] - previous))
                        previous = output[index]
                    }
                }
                if (router.latencySamples() > 0 && silent == 0 && maxJump < 0.08f) break
                Thread.sleep(5)
            }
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
