package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FirConvolutionAudioProcessorTest {
    @Test
    fun impulseResponse_isAppliedAcrossInputBuffersAndDrainedAtEndOfStream() {
        val processor = FirConvolutionAudioProcessor(
            ConvolutionImpulseResponse.mono(48_000, floatArrayOf(.25f, .5f, .25f)),
        )
        processor.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))

        processor.queueInput(floatBuffer(1f))
        assertSamples(processor.getOutput(), 0.25f)

        processor.queueInput(floatBuffer(0f))
        assertSamples(processor.getOutput(), 0.5f)

        processor.queueEndOfStream()
        assertSamples(processor.getOutput(), 0.25f, 0f)
        assertTrue(processor.isEnded())
    }

    @Test
    fun identity_preservesPcm16Samples() {
        val processor = FirConvolutionAudioProcessor(ConvolutionImpulseResponse.identity(48_000))
        processor.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        val input = ByteBuffer.allocate(6).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(0, 0)
            .putShort(2, 12_345)
            .putShort(4, (-23_456).toShort())
            .also { it.position(0) }

        processor.queueInput(input)
        val output = processor.getOutput().order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0.toShort(), output.getShort())
        assertEquals(12_345.toShort(), output.getShort())
        assertEquals((-23_456).toShort(), output.getShort())
    }

    @Test
    fun flush_clearsTheConvolutionHistory() {
        val processor = FirConvolutionAudioProcessor(
            ConvolutionImpulseResponse.mono(48_000, floatArrayOf(1f, 1f)),
        )
        processor.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
        processor.queueInput(floatBuffer(1f))
        processor.getOutput()
        processor.flush()

        processor.queueInput(floatBuffer(0f))
        assertSamples(processor.getOutput(), 0f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun configure_rejectsAnIrForAnotherSampleRate() {
        val processor = FirConvolutionAudioProcessor(ConvolutionImpulseResponse.mono(44_100, floatArrayOf(1f)))
        processor.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
    }

    private fun floatBuffer(vararg samples: Float): ByteBuffer =
        ByteBuffer.allocate(samples.size * Float.SIZE_BYTES)
            .order(ByteOrder.LITTLE_ENDIAN)
            .also { buffer ->
                samples.forEach(buffer::putFloat)
                buffer.flip()
            }

    private fun assertSamples(buffer: ByteBuffer, vararg expected: Float) {
        val actual = buffer.order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        assertEquals(expected.size, actual.remaining())
        expected.forEach { assertEquals(it, actual.get(), 0.000001f) }
    }
}
