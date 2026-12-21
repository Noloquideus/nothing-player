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
    @Volatile var audioFxPrepared: Boolean = false
        private set
    @Volatile private var listener: (() -> Unit)? = null


    fun request(engine: AudioEngineType) {
        synchronized(this) {
            requested = engine
            preparing = engine != active
            if (engine != AudioEngineType.ANDROID_AUDIO_FX) {
                audioFxReady = false
                audioFxPrepared = false
            } else if (active != AudioEngineType.ANDROID_AUDIO_FX) {
                audioFxReady = false
                audioFxPrepared = false
            }
        }
        notifyListener()
    }


    fun setListener(value: (() -> Unit)?) {
        listener = value
    }


    fun markActive(engine: AudioEngineType) {
        val changed = synchronized(this) {
            val ownerChanged = active != engine
            active = engine
            if (requested == engine) preparing = false
            if (engine == AudioEngineType.ANDROID_AUDIO_FX) {
                audioFxPrepared = true
                audioFxReady = true
            } else {
                audioFxReady = false
                audioFxPrepared = false
            }
            ownerChanged
        }
        if (changed) notifyListener()
    }


    fun markFailed() {
        synchronized(this) {
            preparing = false
            audioFxReady = false
            audioFxPrepared = false
        }
    }


    fun expectsAudioFxConfirmation(): Boolean = listener != null


    fun markAudioFxPrepared(success: Boolean) {
        synchronized(this) {
            audioFxPrepared = success
            audioFxReady = success
            if (!success) preparing = false
        }
    }


    fun markAudioFxReady(success: Boolean) {
        markAudioFxPrepared(success)
    }


    fun markAudioFxActive() {
        markActive(AudioEngineType.ANDROID_AUDIO_FX)
    }


    fun ownsNothingDsp(): Boolean = active == AudioEngineType.NOTHING_DSP


    fun ownsNative(): Boolean = active == AudioEngineType.FFMPEG_AUDIO_ENGINE ||
        active == AudioEngineType.FIR_CONVOLUTION_ENGINE ||
        active == AudioEngineType.FAUST_DSP_ENGINE ||
        active == AudioEngineType.SOTF_DSP_ENGINE


    fun ownsAudioFx(): Boolean = active == AudioEngineType.ANDROID_AUDIO_FX


    fun reset() {
        synchronized(this) {
            requested = AudioEngineType.NOTHING_DSP
            active = AudioEngineType.NOTHING_DSP
            preparing = false
            audioFxReady = false
            audioFxPrepared = false
        }
    }


    private fun notifyListener() {
        listener?.invoke()
    }
}
