package dev.noloquideus.nothingplayer.equalizer

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test


class EqualizerControllerAudioFxHandoffTest {
    private lateinit var audioFx: FakeAndroidAudioFxController
    private lateinit var controller: EqualizerController


    @Before
    fun setUp() {
        PcmOwnerCoordinator.reset()
        PcmOwnerCoordinator.setListener(null)
        audioFx = FakeAndroidAudioFxController()
        controller = EqualizerController(audioFx)
        controller.attach(7, audioFxSettings(enabled = true))
    }


    @After
    fun tearDown() {
        PcmOwnerCoordinator.setListener(null)
        controller.release()
        PcmOwnerCoordinator.reset()
    }


    @Test
    fun prepareAttachesDisabledUntilAudioFxOwnsPcm() {
        PcmOwnerCoordinator.setListener { controller.apply(audioFxSettings(enabled = true)) }
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        controller.apply(audioFxSettings(enabled = true))
        assertTrue(PcmOwnerCoordinator.audioFxPrepared)
        assertTrue(PcmOwnerCoordinator.audioFxReady)
        assertFalse(PcmOwnerCoordinator.ownsAudioFx())
        assertTrue(audioFx.attached)
        assertFalse(audioFx.activated)
        assertEquals(false, audioFx.lastActivate)
        PcmOwnerCoordinator.markAudioFxActive()
        controller.apply(audioFxSettings(enabled = true))
        assertTrue(PcmOwnerCoordinator.ownsAudioFx())
        assertTrue(audioFx.activated)
        assertEquals(true, audioFx.lastActivate)
    }


    @Test
    fun disabledEqStillConfirmsAudioFxSwitch() {
        val disabled = audioFxSettings(enabled = false)
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        controller.apply(disabled)
        assertTrue(PcmOwnerCoordinator.audioFxPrepared)
        assertTrue(PcmOwnerCoordinator.audioFxReady)
        assertFalse(PcmOwnerCoordinator.ownsAudioFx())
        assertFalse(audioFx.activated)
        PcmOwnerCoordinator.markAudioFxActive()
        controller.apply(disabled)
        assertTrue(PcmOwnerCoordinator.ownsAudioFx())
        assertFalse(audioFx.activated)
    }


    @Test
    fun disabledEqAttachFailureDoesNotBlockConfirmation() {
        audioFx.failAttach = true
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        controller.apply(audioFxSettings(enabled = false))
        assertTrue(PcmOwnerCoordinator.audioFxReady)
        assertTrue(PcmOwnerCoordinator.audioFxPrepared)
        assertFalse(PcmOwnerCoordinator.preparing && !PcmOwnerCoordinator.audioFxReady)
    }


    @Test
    fun leavingAudioFxKeepsEffectUntilSoftwareOwnershipReturns() {
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        controller.apply(audioFxSettings(enabled = true))
        PcmOwnerCoordinator.markAudioFxActive()
        controller.apply(audioFxSettings(enabled = true))
        assertTrue(audioFx.activated)
        PcmOwnerCoordinator.request(AudioEngineType.NOTHING_DSP)
        controller.apply(nothingSettings())
        assertTrue(PcmOwnerCoordinator.ownsAudioFx())
        assertTrue(audioFx.attached)
        assertFalse(audioFx.released)
        PcmOwnerCoordinator.markActive(AudioEngineType.NOTHING_DSP)
        controller.apply(nothingSettings())
        assertTrue(PcmOwnerCoordinator.ownsNothingDsp())
        assertTrue(audioFx.released)
    }


    @Test
    fun failedDisarmKeepsTheAudioFxOwner() {
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        controller.apply(audioFxSettings(enabled = true))
        PcmOwnerCoordinator.markAudioFxActive()
        controller.apply(audioFxSettings(enabled = true))
        assertTrue(audioFx.activated)
        audioFx.failDisable = true
        PcmOwnerCoordinator.request(AudioEngineType.NOTHING_DSP)
        controller.apply(nothingSettings())
        assertTrue(audioFx.activated)
        assertFalse(PcmOwnerCoordinator.softwareCandidateReady)
        PcmOwnerCoordinator.markSoftwareCandidateReady(1L)
        controller.apply(nothingSettings())
        assertFalse(PcmOwnerCoordinator.audioFxDisarmed)
        assertTrue(PcmOwnerCoordinator.ownsAudioFx())
        assertFalse(audioFx.released)
    }


    @Test
    fun leavingAudioFxWaitsUntilSoftwareCandidateIsReady() {
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        controller.apply(audioFxSettings(enabled = true))
        PcmOwnerCoordinator.markAudioFxActive()
        controller.apply(audioFxSettings(enabled = true))
        PcmOwnerCoordinator.request(AudioEngineType.NOTHING_DSP)
        controller.apply(nothingSettings())
        assertTrue(audioFx.activated)
        assertFalse(audioFx.released)
        assertFalse(PcmOwnerCoordinator.audioFxDisarmed)
        PcmOwnerCoordinator.markSoftwareCandidateReady(4L)
        controller.apply(nothingSettings())
        assertTrue(PcmOwnerCoordinator.audioFxDisarmed)
        assertFalse(audioFx.activated)
    }


    @Test
    fun adapterDisableFailureBlocksDisarmConfirmation() {
        val adapter = object : AndroidAudioFxController() {
            override fun disableInstalledEffect(): Boolean = false
        }
        val live = EqualizerController(adapter)
        live.attach(7, audioFxSettings(enabled = true))
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        PcmOwnerCoordinator.markAudioFxActive()
        PcmOwnerCoordinator.request(AudioEngineType.NOTHING_DSP)
        PcmOwnerCoordinator.markSoftwareCandidateReady(2L)
        live.apply(nothingSettings())
        assertFalse(PcmOwnerCoordinator.audioFxDisarmed)
        assertTrue(PcmOwnerCoordinator.ownsAudioFx())
        live.release()
    }


    @Test
    fun failedActivationRestoresTheSoftwareOwner() {
        PcmOwnerCoordinator.markActive(AudioEngineType.NOTHING_DSP)
        PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
        PcmOwnerCoordinator.markAudioFxActive()
        controller.apply(audioFxSettings(enabled = true))
        assertTrue(audioFx.activated)
        audioFx.failActivate = true
        controller.apply(audioFxSettings(enabled = true))
        assertTrue(PcmOwnerCoordinator.audioFxActivationFailed)
        assertTrue(PcmOwnerCoordinator.ownsNothingDsp())
        assertFalse(PcmOwnerCoordinator.ownsAudioFx())
    }


    @Test
    fun concurrentCoordinatorAndControllerApplyDoNotDeadlock() {
        val finished = CountDownLatch(2)
        PcmOwnerCoordinator.setListener { controller.apply(audioFxSettings(enabled = true)) }
        val requester = Thread {
            repeat(100) {
                PcmOwnerCoordinator.request(AudioEngineType.ANDROID_AUDIO_FX)
                controller.apply(audioFxSettings(enabled = true))
                PcmOwnerCoordinator.markAudioFxActive()
                PcmOwnerCoordinator.request(AudioEngineType.NOTHING_DSP)
                controller.apply(nothingSettings())
                PcmOwnerCoordinator.markActive(AudioEngineType.NOTHING_DSP)
            }
            finished.countDown()
        }
        val applier = Thread {
            repeat(100) {
                controller.apply(
                    if (PcmOwnerCoordinator.requested == AudioEngineType.ANDROID_AUDIO_FX) {
                        audioFxSettings(enabled = true)
                    } else {
                        nothingSettings()
                    },
                )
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


    private fun audioFxSettings(enabled: Boolean) = EqualizerSettings(
        enabled = enabled,
        androidAudioFx = true,
        parametric = false,
        selectedEngine = AudioEngineType.ANDROID_AUDIO_FX,
        limiterEnabled = false,
    )


    private fun nothingSettings() = EqualizerSettings(
        enabled = true,
        selectedEngine = AudioEngineType.NOTHING_DSP,
        limiterEnabled = false,
    )


    private class FakeAndroidAudioFxController : AndroidAudioFxController() {
        var attached = false
        var activated = false
        var released = false
        var failAttach = false
        var failActivate = false
        var failDisable = false
        var lastActivate: Boolean? = null


        override fun attach(audioSessionId: Int, settings: EqualizerSettings, activate: Boolean): Boolean {
            if (!settings.enabled) {
                activated = false
                lastActivate = false
                return true
            }
            if (failAttach || audioSessionId <= 0 || (failActivate && activate)) return false
            attached = true
            released = false
            activated = activate
            lastActivate = activate
            return true
        }


        override fun apply(settings: EqualizerSettings, activate: Boolean): Boolean {
            if (!settings.enabled) {
                if (failDisable) return false
                activated = false
                lastActivate = false
                return true
            }
            if (!attached) return false
            activated = activate
            lastActivate = activate
            return true
        }


        override fun release() {
            attached = false
            activated = false
            released = true
            lastActivate = null
        }
    }
}
