package dev.noloquideus.nothingplayer.equalizer

class EqualizerController {
    private var parametricProcessor: ParametricEqAudioProcessor? = null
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
    }

    @Synchronized fun release() {
        parametricProcessor?.reset()
        sessionId = 0
    }
}
