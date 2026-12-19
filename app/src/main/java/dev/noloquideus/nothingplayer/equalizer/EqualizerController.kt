package dev.noloquideus.nothingplayer.equalizer

import dev.noloquideus.nothingplayer.equalizer.ffmpeg.FfmpegRealtimeAudioProcessor
import dev.noloquideus.nothingplayer.equalizer.faust.FaustRealtimeAudioProcessor

class EqualizerController {
    private var parametricProcessor: ParametricEqAudioProcessor? = null
    private var ffmpegProcessor: FfmpegRealtimeAudioProcessor? = null
    private var firProcessor: FirConvolutionAudioProcessor? = null
    private var faustProcessor: FaustRealtimeAudioProcessor? = null
    private val androidAudioFx = AndroidAudioFxController()
    private var sessionId = 0
    private var current = EqualizerSettings()

    @Synchronized fun setParametricProcessor(processor: ParametricEqAudioProcessor) {
        parametricProcessor = processor
        processor.setSettings(current)
    }

    @Synchronized fun setFfmpegProcessor(processor: FfmpegRealtimeAudioProcessor) {
        ffmpegProcessor = processor
        processor.setSettings(current)
    }

    @Synchronized fun setFirProcessor(processor: FirConvolutionAudioProcessor) {
        firProcessor = processor
        processor.setEnabled(current.enabled && current.engine == AudioEngineType.FIR_CONVOLUTION_ENGINE)
    }

    @Synchronized fun setFaustProcessor(processor: FaustRealtimeAudioProcessor) {
        faustProcessor = processor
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
        current = settings
        parametricProcessor?.setSettings(settings)
        ffmpegProcessor?.setSettings(settings)
        firProcessor?.setEnabled(settings.enabled && settings.engine == AudioEngineType.FIR_CONVOLUTION_ENGINE)
        faustProcessor?.setSettings(settings)
        if (sessionId > 0) androidAudioFx.attach(sessionId, settings)
    }

    @Synchronized fun release() {
        parametricProcessor?.reset()
        androidAudioFx.release()
        sessionId = 0
    }
}
