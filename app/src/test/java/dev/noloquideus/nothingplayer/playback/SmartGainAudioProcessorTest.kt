package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class SmartGainAudioProcessorTest {
    @Test fun unityPreservesFloatPcmIncludingOutOfRangeSamples() {
        val processor = SmartGainAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
        processor.flush()
        val input = ByteBuffer.allocateDirect(12).order(ByteOrder.nativeOrder())
        input.putFloat(.127f).putFloat(-.9f).putFloat(1.05f).flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        assertEquals(.127f, output.float, 0f)
        assertEquals(-.9f, output.float, 0f)
        assertEquals(1.05f, output.float, 0f)
    }

    @Test fun stereoAttenuationIsIdenticalAcrossChannels() {
        val processor = SmartGainAudioProcessor()
        processor.setGain(.5f)
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        val input = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder())
        input.putShort(12000.toShort()).putShort((-16000).toShort()).putShort(1000.toShort()).putShort((-2000).toShort()).flip()
        processor.queueInput(input)
        val out = processor.output.order(ByteOrder.nativeOrder())
        assertEquals(6000.toShort(), out.short)
        assertEquals((-8000).toShort(), out.short)
        assertEquals(500.toShort(), out.short)
        assertEquals((-1000).toShort(), out.short)
    }
    @Test fun emptyPipelineBufferBeforeFirstPcmBlockDoesNotSelfCopy() {
        val processor = SmartGainAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush()
        processor.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertFalse(processor.output.hasRemaining())
        val input = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
        input.putShort(1234.toShort()).putShort((-1234).toShort()).flip()
        processor.queueInput(input)
        val out = processor.output.order(ByteOrder.nativeOrder())
        assertEquals(1234.toShort(), out.short)
        assertEquals((-1234).toShort(), out.short)
        processor.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertFalse(processor.output.hasRemaining())
    }
    @Test fun normalTargetReductionRampsButProtectiveCeilingIsImmediate() {
        val processor = SmartGainAudioProcessor()
        var command = SmartGainCommand(0f, 3f)
        processor.gainProvider = { command }
        processor.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_FLOAT))
        processor.flush()
        fun feed(frames: Int): FloatArray {
            val buffer = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
            repeat(frames) { buffer.putFloat(.8f) }
            buffer.flip()
            processor.queueInput(buffer)
            val output = processor.output.order(ByteOrder.nativeOrder())
            return FloatArray(frames) { output.float }
        }
        assertEquals(.8f, feed(1).first(), 0f)
        command = SmartGainCommand(-6f, 3f)
        val glide = feed(4800)
        assertTrue(glide.first() > .79f)
        assertTrue(glide.last() in 0.399f..0.41f)
        command = SmartGainCommand(-12f, -12f, guarding = true)
        assertEquals(.8f * command.ceilingMultiplier, feed(1).first(), .00001f)
    }
}
