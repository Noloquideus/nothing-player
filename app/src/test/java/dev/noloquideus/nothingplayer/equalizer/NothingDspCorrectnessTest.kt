package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sin
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test


class NothingDspCorrectnessTest {
    @Before
    fun resetOwner() {
        PcmOwnerCoordinator.reset()
    }


    @After
    fun clearOwner() {
        PcmOwnerCoordinator.reset()
    }


    @Test
    fun media3ChainAppliesNothingDspPreampOnce() {
        val chain = NothingChain()
        try {
            chain.apply(nothing(preampDb = 6f))
            val output = chain.process(constant(0.2f, 2_048))
            val expected = 0.2f * dbToLinear(6f)
            assertEquals(4_096, output.size)
            assertEquals(expected, output[100], 0.01f)
            assertTrue(PcmOwnerCoordinator.ownsNothingDsp())
        } finally {
            chain.close()
        }
    }


    @Test
    fun disabledNothingDspLeavesPcmUnchanged() {
        val chain = NothingChain()
        try {
            chain.apply(nothing(enabled = false, preampDb = 6f, gains = List(10) { if (it == 5) .8f else 0f }))
            val input = sine(1_000.0, 0.2f, 2_048)
            val output = chain.process(input)
            assertEquals(input.size, output.size)
            for (index in input.indices) assertEquals(input[index], output[index], 1e-6f)
        } finally {
            chain.close()
        }
    }


    @Test
    fun equalizerBoostsTheSelectedBand() {
        val chain = NothingChain()
        try {
            chain.apply(nothing())
            val input = sine(1_000.0, 0.1f, 4_096)
            val baseline = tailPower(chain.process(input))
            chain.apply(nothing(gains = List(10) { if (it == 5) .7f else 0f }))
            val boosted = tailPower(chain.process(input))
            assertTrue("Nothing DSP EQ did not boost 1 kHz: baseline=$baseline boosted=$boosted", boosted > baseline * 1.4)
        } finally {
            chain.close()
        }
    }


    @Test
    fun limiterHoldsTheCeilingAndDrainsItsTail() {
        val chain = NothingChain()
        try {
            chain.apply(nothing(preampDb = 6f, limiterEnabled = true))
            val input = FloatArray(4_096) { 0.05f }
            input[400] = 1.4f
            input[401] = -1.4f
            val output = chain.process(input)
            val tail = chain.drain()
            val peak = (output + tail).maxOf { abs(it) }
            val ceiling = Math.pow(10.0, -1.0 / 20.0).toFloat()
            assertEquals(input.size, output.size)
            assertTrue("Limiter tail was dropped: ${tail.size}", tail.isNotEmpty())
            assertTrue("Nothing DSP limiter missed the ceiling: peak=$peak", peak <= ceiling + 0.002f)
        } finally {
            chain.close()
        }
    }


    @Test
    fun stereoImpulseStaysOnItsOwnChannel() {
        val chain = NothingChain()
        try {
            chain.apply(nothing())
            val input = FloatArray(64)
            input[1] = 0.4f
            val output = chain.process(input)
            assertEquals(0f, output[0], 1e-5f)
            assertEquals(0.4f, output[1], 1e-4f)
        } finally {
            chain.close()
        }
    }


    @Test
    fun pcm16PathKeepsFrameCountAndAppliesPreamp() {
        val chain = NothingChain()
        try {
            chain.apply(nothing(preampDb = 6f), encoding = C.ENCODING_PCM_16BIT)
            val output = chain.processPcm16(ShortArray(2_048) { 6_554 })
            assertEquals(2_048, output.size)
            val expected = (6_554 / 32768f) * dbToLinear(6f)
            assertEquals(expected, output[200], 0.02f)
        } finally {
            chain.close()
        }
    }


    @Test
    fun sixChannelNothingDspAppliesPreampWithoutRemixing() {
        val processor = NativeRealtimeAudioProcessor(NativeRealtimeDspRouter())
        try {
            processor.setSettings(nothing(preampDb = 6f))
            processor.configure(AudioProcessor.AudioFormat(48_000, 6, C.ENCODING_PCM_FLOAT))
            val input = FloatArray(24)
            input[5] = 0.2f
            processor.queueInput(floatBuffer(input))
            val output = readFloats(processor.getOutput())
            assertEquals(input.size, output.size)
            for (index in 0 until 5) assertEquals(0f, output[index], 1e-5f)
            assertEquals(0.2f * dbToLinear(6f), output[5], 0.01f)
        } finally {
            processor.reset()
        }
    }


    @Test
    fun seekClearsLimiterAndFilterState() {
        val chain = NothingChain()
        try {
            chain.apply(nothing(limiterEnabled = true, gains = List(10) { if (it == 5) .8f else 0f }))
            chain.process(sine(1_000.0, 0.5f, 2_048))
            chain.flush()
            val silence = chain.process(FloatArray(2_048) { 0f })
            val peak = silence.maxOf { abs(it) }
            assertTrue("Seek left Nothing DSP state in the next block: peak=$peak", peak < 0.02f)
        } finally {
            chain.close()
        }
    }


    @Test
    fun liveGainChangeDoesNotDropFrameCount() {
        val chain = NothingChain()
        try {
            chain.apply(nothing())
            val input = sine(1_000.0, 0.15f, 1_024)
            val first = chain.process(input)
            chain.apply(nothing(gains = List(10) { if (it == 5) .5f else 0f }))
            val second = chain.process(input)
            assertEquals(input.size, first.size)
            assertEquals(input.size, second.size)
            assertTrue(tailPower(second) > tailPower(first) * 1.2)
        } finally {
            chain.close()
        }
    }


    private inner class NothingChain {
        private val parametric = ParametricEqAudioProcessor()
        private val native = NativeRealtimeAudioProcessor(NativeRealtimeDspRouter())
        private var encoding = C.ENCODING_PCM_FLOAT


        fun apply(settings: EqualizerSettings, encoding: Int = C.ENCODING_PCM_FLOAT) {
            this.encoding = encoding
            parametric.setSettings(settings)
            native.setSettings(settings)
            val format = AudioProcessor.AudioFormat(48_000, 2, encoding)
            parametric.configure(format)
            native.configure(format)
        }


        fun process(samples: FloatArray): FloatArray {
            parametric.queueInput(floatBuffer(samples))
            native.queueInput(parametric.getOutput().order(ByteOrder.LITTLE_ENDIAN))
            return readFloats(native.getOutput())
        }


        fun processPcm16(samples: ShortArray): FloatArray {
            parametric.queueInput(shortBuffer(samples))
            native.queueInput(parametric.getOutput().order(ByteOrder.LITTLE_ENDIAN))
            return readShortsAsFloat(native.getOutput())
        }


        fun drain(): FloatArray {
            native.queueEndOfStream()
            return readFloats(native.getOutput())
        }


        fun flush() {
            parametric.flush()
            native.flush()
        }


        fun close() {
            parametric.reset()
            native.reset()
        }
    }


    private fun nothing(
        enabled: Boolean = true,
        preampDb: Float = 0f,
        limiterEnabled: Boolean = false,
        gains: List<Float> = List(10) { 0f },
    ) = EqualizerSettings(
        enabled = enabled,
        selectedEngine = AudioEngineType.NOTHING_DSP,
        limiterEnabled = limiterEnabled,
        preampDb = preampDb,
        gains = gains,
    )


    private fun constant(value: Float, frames: Int) = FloatArray(frames * 2) { value }


    private fun sine(frequencyHz: Double, amplitude: Float, frames: Int) = FloatArray(frames * 2) { index ->
        (amplitude * sin(2.0 * Math.PI * frequencyHz * (index / 2) / 48_000.0)).toFloat()
    }


    private fun tailPower(output: FloatArray) = output.takeLast(output.size / 2).map { it * it }.average()


    private fun dbToLinear(db: Float) = Math.pow(10.0, db / 20.0).toFloat()


    private fun floatBuffer(samples: FloatArray): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(samples.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        buffer.asFloatBuffer().put(samples)
        buffer.position(0)
        return buffer
    }


    private fun shortBuffer(samples: ShortArray): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        buffer.asShortBuffer().put(samples)
        buffer.position(0)
        return buffer
    }


    private fun readFloats(buffer: ByteBuffer): FloatArray {
        val values = FloatArray(buffer.remaining() / 4)
        buffer.order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(values)
        return values
    }


    private fun readShortsAsFloat(buffer: ByteBuffer): FloatArray {
        val shorts = ShortArray(buffer.remaining() / 2)
        buffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
        return FloatArray(shorts.size) { shorts[it] / 32768f }
    }
}
