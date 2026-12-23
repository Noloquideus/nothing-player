package dev.noloquideus.nothingplayer.equalizer


open class PcmOwnership {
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
    @Volatile var audioFxDisarmed: Boolean = false
        private set
    @Volatile var audioFxActivationFailed: Boolean = false
        private set
    @Volatile var softwareOwner: AudioEngineType = AudioEngineType.NOTHING_DSP
        private set
    @Volatile var softwareCandidateReady: Boolean = false
        private set
    @Volatile var softwareReadyRevision: Long = 0L
        private set
    @Volatile private var listener: (() -> Unit)? = null


    fun request(engine: AudioEngineType) {
        synchronized(this) {
            requested = engine
            preparing = engine != active
            audioFxActivationFailed = false
            softwareCandidateReady = false
            softwareReadyRevision = 0L
            if (engine != AudioEngineType.ANDROID_AUDIO_FX) {
                audioFxReady = false
                audioFxPrepared = false
                if (active == AudioEngineType.ANDROID_AUDIO_FX) audioFxDisarmed = false
            } else if (active != AudioEngineType.ANDROID_AUDIO_FX) {
                audioFxReady = false
                audioFxPrepared = false
                audioFxDisarmed = false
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
            softwareCandidateReady = false
            softwareReadyRevision = 0L
            if (engine == AudioEngineType.ANDROID_AUDIO_FX) {
                audioFxPrepared = true
                audioFxReady = true
                audioFxDisarmed = false
            } else {
                softwareOwner = engine
                audioFxReady = false
                audioFxPrepared = false
                audioFxDisarmed = false
                audioFxActivationFailed = false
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
            audioFxDisarmed = false
            softwareCandidateReady = false
            softwareReadyRevision = 0L
        }
    }


    fun markSoftwareCandidateReady(revision: Long) {
        val notify = synchronized(this) {
            if (active != AudioEngineType.ANDROID_AUDIO_FX || requested == AudioEngineType.ANDROID_AUDIO_FX) false
            else if (softwareCandidateReady && softwareReadyRevision == revision) false
            else {
                softwareCandidateReady = true
                softwareReadyRevision = revision
                true
            }
        }
        if (notify) notifyListener()
    }


    fun leavingAudioFxNeedsRelease(): Boolean = synchronized(this) {
        listener != null && active == AudioEngineType.ANDROID_AUDIO_FX && requested != AudioEngineType.ANDROID_AUDIO_FX && !audioFxDisarmed
    }


    fun markAudioFxDisarmed() {
        synchronized(this) { audioFxDisarmed = true }
    }


    fun rejectAudioFxActivation() {
        synchronized(this) {
            audioFxActivationFailed = true
            audioFxReady = false
            audioFxPrepared = false
            audioFxDisarmed = true
            preparing = false
            active = softwareOwner
            requested = softwareOwner
        }
        notifyListener()
    }


    fun clearAudioFxActivationFailure() {
        audioFxActivationFailed = false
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
            audioFxDisarmed = false
            audioFxActivationFailed = false
            softwareOwner = AudioEngineType.NOTHING_DSP
            softwareCandidateReady = false
            softwareReadyRevision = 0L
        }
    }


    private fun notifyListener() {
        listener?.invoke()
    }
}

/** The primary playback session is the only owner of system AudioFX. */
object PcmOwnerCoordinator : PcmOwnership()
