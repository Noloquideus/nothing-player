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
        androidAudioFx.attach(audioSessionId, settings)
        apply(settings)
    }

    @Synchronized fun apply(settings: EqualizerSettings) {
        val validated = settings.acceptedForRuntime(48_000)
        current = validated
        parametricProcessor?.setSettings(validated)
        if (sessionId > 0) androidAudioFx.attach(sessionId, validated)
    }

    @Synchronized fun release() {
        parametricProcessor?.reset()
        androidAudioFx.release()
        sessionId = 0
    }
}
