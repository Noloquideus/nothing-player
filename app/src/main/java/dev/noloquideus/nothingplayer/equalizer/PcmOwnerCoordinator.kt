package dev.noloquideus.nothingplayer.equalizer


object PcmOwnerCoordinator {
    @Volatile var requested: AudioEngineType = AudioEngineType.NOTHING_DSP
        private set
    @Volatile var active: AudioEngineType = AudioEngineType.NOTHING_DSP
        private set
    @Volatile var preparing: Boolean = false
        private set
    @Volatile var audioFxReady: Boolean = false
        private set
    @Volatile private var listener: (() -> Unit)? = null


    @Synchronized fun request(engine: AudioEngineType) {
        requested = engine
        preparing = engine != active
        if (engine != AudioEngineType.ANDROID_AUDIO_FX) audioFxReady = false
        listener?.invoke()
    }


    fun setListener(value: (() -> Unit)?) {
        listener = value
    }


    @Synchronized fun markActive(engine: AudioEngineType) {
        val changed = active != engine
        active = engine
        if (requested == engine) preparing = false
        if (changed) listener?.invoke()
    }


    @Synchronized fun markFailed() {
        preparing = false
        audioFxReady = false
    }


    fun expectsAudioFxConfirmation(): Boolean = listener != null


    @Synchronized fun markAudioFxReady(success: Boolean) {
        audioFxReady = success
        if (success) markActive(AudioEngineType.ANDROID_AUDIO_FX) else markFailed()
    }


    fun ownsNothingDsp(): Boolean = active == AudioEngineType.NOTHING_DSP


    fun ownsNative(): Boolean = active == AudioEngineType.FFMPEG_AUDIO_ENGINE ||
        active == AudioEngineType.FIR_CONVOLUTION_ENGINE ||
        active == AudioEngineType.FAUST_DSP_ENGINE ||
        active == AudioEngineType.SOTF_DSP_ENGINE


    fun ownsAudioFx(): Boolean = active == AudioEngineType.ANDROID_AUDIO_FX


    @Synchronized fun reset() {
        requested = AudioEngineType.NOTHING_DSP
        active = AudioEngineType.NOTHING_DSP
        preparing = false
        audioFxReady = false
    }
}
