package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test


class PcmOwnerCoordinatorTest {
    @Before
    fun resetOwner() {
        PcmOwnerCoordinator.reset()
    }


    @After
    fun clearOwner() {
        PcmOwnerCoordinator.reset()
    }


    @Test
    fun keepsPreviousOwnerUntilTheNextEngineIsActive() {
        PcmOwnerCoordinator.request(AudioEngineType.FFMPEG_AUDIO_ENGINE)
        assertEquals(AudioEngineType.NOTHING_DSP, PcmOwnerCoordinator.active)
        assertTrue(PcmOwnerCoordinator.preparing)
        assertTrue(PcmOwnerCoordinator.ownsNothingDsp())
        assertFalse(PcmOwnerCoordinator.ownsNative())
        PcmOwnerCoordinator.markActive(AudioEngineType.FFMPEG_AUDIO_ENGINE)
        assertTrue(PcmOwnerCoordinator.ownsNative())
        assertFalse(PcmOwnerCoordinator.ownsNothingDsp())
        assertFalse(PcmOwnerCoordinator.preparing)
    }


    @Test
    fun audioFxActivationWaitsForControllerConfirmation() {
        var notified = 0
        PcmOwnerCoordinator.setListener { notified++ }
        try {
            PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
            assertTrue(notified > 0)
            assertTrue(PcmOwnerCoordinator.preparing)
            assertFalse(PcmOwnerCoordinator.ownsAudioFx())
            PcmOwnerCoordinator.markAudioFxReady(true)
            assertTrue(PcmOwnerCoordinator.ownsAudioFx())
            assertFalse(PcmOwnerCoordinator.preparing)
        } finally {
            PcmOwnerCoordinator.setListener(null)
        }
    }


    @Test
    fun media3ParametricProcessorPassesSourcePcmToTheRouter() {
        PcmOwnerCoordinator.markActive(AudioEngineType.NOTHING_DSP)
        val processor = ParametricEqAudioProcessor()
        processor.setSettings(
            EqualizerSettings(
                enabled = true,
                selectedEngine = AudioEngineType.NOTHING_DSP,
                limiterEnabled = false,
                preampDb = 6f,
            ),
        )
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
        val input = FloatArray(64) { 0.1f }
        processor.queueInput(floatBuffer(input))
        val output = readFloats(processor.getOutput())
        assertEquals(0.1f, output[0], 1e-5f)
        val router = NativeRealtimeDspRouter()
        try {
            router.configure(48_000, 2)
            router.setSettings(
                EqualizerSettings(
                    enabled = true,
                    selectedEngine = AudioEngineType.NOTHING_DSP,
                    limiterEnabled = false,
                    preampDb = 6f,
                ),
            )
            var processed = router.process(input)
            val deadline = System.currentTimeMillis() + 5_000
            while (System.currentTimeMillis() < deadline && processed[0] <= 0.15f) {
                processed = router.process(input)
                Thread.sleep(10)
            }
            assertTrue(processed[0] > 0.15f)
        } finally {
            router.close()
        }
    }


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
