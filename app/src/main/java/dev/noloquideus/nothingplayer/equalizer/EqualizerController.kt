package dev.noloquideus.nothingplayer.equalizer

class EqualizerController {
    private var parametricProcessor: ParametricEqAudioProcessor? = null
    private val androidAudioFx = AndroidAudioFxController()
    private var sessionId = 0
    private var current = EqualizerSettings()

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
        apply(settings)
    }

    @Synchronized fun apply(settings: EqualizerSettings) {
        current = settings
        parametricProcessor?.setSettings(settings)
        if (sessionId > 0) {
            val wantsAudioFx = settings.engine == AudioEngineType.ANDROID_AUDIO_FX && (PcmOwnerCoordinator.ownsAudioFx() || PcmOwnerCoordinator.requested == AudioEngineType.ANDROID_AUDIO_FX)
            if (wantsAudioFx) {
                PcmOwnerCoordinator.markAudioFxReady(androidAudioFx.attach(sessionId, settings))
            } else {
                androidAudioFx.release()
            }
        }
    }

    @Synchronized fun release() {
        parametricProcessor?.reset()
        androidAudioFx.release()
        sessionId = 0
    }
}
