package dev.noloquideus.nothingplayer.equalizer

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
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
        PcmOwnerCoordinator.setListener(null)
    }


    @After
    fun clearOwner() {
        PcmOwnerCoordinator.setListener(null)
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
            assertTrue(PcmOwnerCoordinator.audioFxReady)
            assertTrue(PcmOwnerCoordinator.audioFxPrepared)
            assertFalse(PcmOwnerCoordinator.ownsAudioFx())
            assertTrue(PcmOwnerCoordinator.ownsNothingDsp())
            PcmOwnerCoordinator.markAudioFxActive()
            assertTrue(PcmOwnerCoordinator.ownsAudioFx())
            assertFalse(PcmOwnerCoordinator.preparing)
        } finally {
            PcmOwnerCoordinator.setListener(null)
        }
    }


    @Test
    fun confirmationDoesNotMarkAudioFxActiveBeforePreparedHandoff() {
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        PcmOwnerCoordinator.markAudioFxPrepared(true)
        assertTrue(PcmOwnerCoordinator.audioFxPrepared)
        assertTrue(PcmOwnerCoordinator.audioFxReady)
        assertFalse(PcmOwnerCoordinator.ownsAudioFx())
        assertEquals(AudioEngineType.NOTHING_DSP, PcmOwnerCoordinator.active)
        PcmOwnerCoordinator.markAudioFxActive()
        assertTrue(PcmOwnerCoordinator.ownsAudioFx())
    }


    @Test
    fun listenerIsNotInvokedUnderCoordinatorLock() {
        val heldDuringRequest = AtomicBoolean(true)
        val heldDuringActive = AtomicBoolean(true)
        PcmOwnerCoordinator.setListener {
            if (PcmOwnerCoordinator.requested == AudioEngineType.ANDROID_AUDIO_FX && !PcmOwnerCoordinator.ownsAudioFx()) {
                heldDuringRequest.set(Thread.holdsLock(PcmOwnerCoordinator))
            }
            if (PcmOwnerCoordinator.ownsAudioFx()) {
                heldDuringActive.set(Thread.holdsLock(PcmOwnerCoordinator))
            }
        }
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        PcmOwnerCoordinator.markAudioFxPrepared(true)
        PcmOwnerCoordinator.markAudioFxActive()
        assertFalse(heldDuringRequest.get())
        assertFalse(heldDuringActive.get())
    }


    @Test
    fun concurrentRequestAndApplyDoNotDeadlock() {
        val controllerLock = Any()
        val started = CountDownLatch(2)
        val finished = CountDownLatch(2)
        PcmOwnerCoordinator.setListener {
            synchronized(controllerLock) {
                PcmOwnerCoordinator.markAudioFxPrepared(true)
            }
        }
        val requester = Thread {
            started.countDown()
            started.await(1, TimeUnit.SECONDS)
            repeat(200) {
                PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
                PcmOwnerCoordinator.markAudioFxActive()
                PcmOwnerCoordinator.request(AudioEngineType.NOTHING_DSP)
                PcmOwnerCoordinator.markActive(AudioEngineType.NOTHING_DSP)
            }
            finished.countDown()
        }
        val applier = Thread {
            started.countDown()
            started.await(1, TimeUnit.SECONDS)
            repeat(200) {
                synchronized(controllerLock) {
                    PcmOwnerCoordinator.requested
                    PcmOwnerCoordinator.ownsAudioFx()
                    PcmOwnerCoordinator.markAudioFxPrepared(PcmOwnerCoordinator.requested == AudioEngineType.ANDROID_AUDIO_FX)
                }
            }
            finished.countDown()
        }
        requester.start()
        applier.start()
        assertTrue(finished.await(5, TimeUnit.SECONDS))
        requester.join(1_000)
        applier.join(1_000)
        assertFalse(requester.isAlive)
        assertFalse(applier.isAlive)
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
