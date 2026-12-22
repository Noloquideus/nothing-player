package dev.noloquideus.nothingplayer.equalizer


class EqualizerController(
    private val androidAudioFx: AndroidAudioFxController = AndroidAudioFxController(),
) {
    private var parametricProcessor: ParametricEqAudioProcessor? = null
    private var sessionId = 0
    private var current = EqualizerSettings()
    private var heldAudioFx = EqualizerSettings().withEngine(AudioEngineType.ANDROID_AUDIO_FX)


    @Synchronized fun setParametricProcessor(processor: ParametricEqAudioProcessor) {
        parametricProcessor = processor
        processor.setSettings(current)
    }


    @Synchronized fun attach(audioSessionId: Int, settings: EqualizerSettings) {
        if (audioSessionId <= 0) return
        if (sessionId != audioSessionId) {
            release()
            sessionId = audioSessionId
        }
        current = settings
        applyLocked(settings)
    }


    @Synchronized fun apply(settings: EqualizerSettings) {
        current = settings
        applyLocked(settings)
    }


    /** Suspend session-bound hardware effects without resetting the PCM processor or presets. */
    @Synchronized fun suspendSystemEffects() {
        androidAudioFx.release()
        sessionId = 0
        PcmOwnerCoordinator.markAudioFxDisarmed()
    }

    @Synchronized fun release() {
        parametricProcessor?.reset()
        androidAudioFx.release()
        sessionId = 0
    }


    private fun applyLocked(settings: EqualizerSettings) {
        parametricProcessor?.setSettings(settings)
        if (sessionId <= 0) return
        val owner = PcmOwnerCoordinator.ownsAudioFx()
        val requested = PcmOwnerCoordinator.requested == AudioEngineType.ANDROID_AUDIO_FX
        when {
            owner && requested -> keepOrActivateAudioFx(settings)
            owner && PcmOwnerCoordinator.softwareCandidateReady -> disarmAudioFx()
            owner -> keepOrActivateAudioFx(heldAudioFx)
            requested -> prepareAudioFx(settings)
            else -> {
                androidAudioFx.release()
                PcmOwnerCoordinator.markAudioFxDisarmed()
            }
        }
    }


    private fun disarmAudioFx() {
        val disabled = androidAudioFx.apply(heldAudioFx.copy(enabled = false), activate = false)
        if (disabled) PcmOwnerCoordinator.markAudioFxDisarmed()
    }


    private fun keepOrActivateAudioFx(settings: EqualizerSettings) {
        val fx = if (settings.engine == AudioEngineType.ANDROID_AUDIO_FX) {
            settings.withEngine(AudioEngineType.ANDROID_AUDIO_FX)
        } else {
            heldAudioFx
        }
        if (settings.engine == AudioEngineType.ANDROID_AUDIO_FX) heldAudioFx = fx
        if (!fx.enabled) {
            androidAudioFx.apply(fx, activate = false)
            return
        }
        val activated = androidAudioFx.attach(sessionId, fx, activate = true)
        if (!activated) PcmOwnerCoordinator.rejectAudioFxActivation()
    }


    private fun prepareAudioFx(settings: EqualizerSettings) {
        val fx = if (settings.engine == AudioEngineType.ANDROID_AUDIO_FX) {
            settings.withEngine(AudioEngineType.ANDROID_AUDIO_FX)
        } else {
            heldAudioFx
        }
        heldAudioFx = fx
        if (!fx.enabled) {
            androidAudioFx.apply(fx, activate = false)
            PcmOwnerCoordinator.markAudioFxPrepared(true)
            return
        }
        val prepared = androidAudioFx.attach(sessionId, fx, activate = false)
        if (prepared) PcmOwnerCoordinator.markAudioFxPrepared(true) else PcmOwnerCoordinator.markFailed()
    }
}
