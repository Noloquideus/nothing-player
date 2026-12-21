package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test


class NativeRealtimeAudioProcessorChannelTest {
    @Test
    fun stereoImpulseStaysOnItsOwnChannel() {
        val processor = NativeRealtimeAudioProcessor(NativeRealtimeDspRouter())
        try {
            processor.setSettings(flat())
            processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
            val samples = FloatArray(16)
            samples[1] = 0.5f
            processor.queueInput(floatBuffer(samples))
            val output = readFloats(processor.getOutput())
            assertEquals(samples.size, output.size)
            assertEquals(0f, output[0], 1e-5f)
            assertEquals(0.5f, output[1], 1e-4f)
        } finally {
            processor.reset()
        }
    }


    @Test
    fun sixChannelImpulseKeepsChannelOrderAndFrameCount() {
        assertUnsupportedLayoutKeepsPcm(6)
    }


    @Test
    fun eightChannelImpulseKeepsChannelOrderAndFrameCount() {
        assertUnsupportedLayoutKeepsPcm(8)
    }


    @Test
    fun nothingDspStillProcessesSixChannelPcm() {
        val processor = NativeRealtimeAudioProcessor(NativeRealtimeDspRouter())
        try {
            processor.setSettings(
                EqualizerSettings(
                    enabled = true,
                    selectedEngine = AudioEngineType.NOTHING_DSP,
                    limiterEnabled = false,
                    preampDb = 6f,
                ),
            )
            processor.configure(AudioProcessor.AudioFormat(48_000, 6, C.ENCODING_PCM_FLOAT))
            val samples = FloatArray(24) { 0.2f }
            processor.queueInput(floatBuffer(samples))
            val output = readFloats(processor.getOutput())
            assertEquals(samples.size, output.size)
            assertTrue("Nothing DSP bypassed 5.1 PCM", output.maxOf { kotlin.math.abs(it) } > 0.3f)
        } finally {
            processor.reset()
        }
    }


    private fun assertUnsupportedLayoutKeepsPcm(channels: Int) {
        val processor = NativeRealtimeAudioProcessor(NativeRealtimeDspRouter())
        try {
            processor.setSettings(flat().copy(gains = List(10) { .5f }, preampDb = 6f))
            val format = processor.configure(AudioProcessor.AudioFormat(48_000, channels, C.ENCODING_PCM_FLOAT))
            assertEquals(channels, format.channelCount)
            val samples = FloatArray(channels * 4)
            samples[channels - 1] = 0.4f
            processor.queueInput(floatBuffer(samples))
            val output = readFloats(processor.getOutput())
            assertEquals(samples.size, output.size)
            for (index in samples.indices) {
                assertEquals("channel layout mixed sample $index", samples[index], output[index], 1e-5f)
            }
            val status = DspRuntimeStatusRegistry.statuses.value[AudioEngineType.FIR_CONVOLUTION_ENGINE]
            assertTrue(status?.message?.contains("channel", ignoreCase = true) == true)
        } finally {
            processor.reset()
        }
    }


    private fun flat() = EqualizerSettings(
        enabled = true,
        selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE,
        limiterEnabled = false,
    )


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
