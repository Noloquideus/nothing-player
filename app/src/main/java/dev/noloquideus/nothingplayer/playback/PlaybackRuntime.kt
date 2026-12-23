package dev.noloquideus.nothingplayer.playback

import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Application-owned state shared by the Android service and its controller. */
class PlaybackRuntime {
    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId = _audioSessionId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _equalizerSettings = MutableStateFlow(EqualizerSettings())
    val equalizerSettings = _equalizerSettings.asStateFlow()

    /** Raw global/track settings before the selected output correction layer. */
    private val _baseEqualizerSettings = MutableStateFlow(EqualizerSettings())
    val baseEqualizerSettings = _baseEqualizerSettings.asStateFlow()

    /** Raw global settings. Track overrides never replace this snapshot. */
    private val _globalEqualizerSettings = MutableStateFlow(EqualizerSettings())
    val globalEqualizerSettings = _globalEqualizerSettings.asStateFlow()

    @Volatile var smartGainSettings = SmartGainSettings()
        private set
    fun setSmartGainPreferences(settings: SmartGainSettings) { smartGainSettings = settings }

    private val _smartGainLive = MutableStateFlow(SmartGainLiveState())
    val smartGainLive = _smartGainLive.asStateFlow()
    fun publishSmartGainLive(value: SmartGainLiveState) { _smartGainLive.value = value }

    private val noSmartGain = SmartGainResult()
    private val _smartGainPlans = MutableStateFlow<Map<String, SmartGainResult>>(emptyMap())
    val smartGainPlans = _smartGainPlans.asStateFlow()
    fun setSmartGainPlans(plans: Map<String, SmartGainResult>) { _smartGainPlans.value = plans }
    fun smartGainForMediaId(id: String?): SmartGainResult =
        if (PureAudioState.isBypassed) noSmartGain else id?.let { _smartGainPlans.value[it] } ?: noSmartGain

    private val _pauseAtEnd = MutableStateFlow(false)
    val pauseAtEnd = _pauseAtEnd.asStateFlow()

    private val _inputSignalMetrics = MutableStateFlow(AudioSignalMetrics.DEFAULT)
    val inputSignalMetrics: StateFlow<AudioSignalMetrics> = _inputSignalMetrics.asStateFlow()

    private val _signalMetrics = MutableStateFlow(AudioSignalMetrics.DEFAULT)
    /** Latest post-DSP processor snapshot, safe to collect from Compose or other UI code. */
    val signalMetrics: StateFlow<AudioSignalMetrics> = _signalMetrics.asStateFlow()

    private val _signalMonitoring = MutableStateFlow(true)
    val signalMonitoring: StateFlow<Boolean> = _signalMonitoring.asStateFlow()

    fun setAudioSessionId(id: Int) { _audioSessionId.value = id.takeIf { it > 0 } ?: 0 }
    fun setPlaying(playing: Boolean) { _isPlaying.value = playing }
    fun applyEqualizer(settings: EqualizerSettings) { _equalizerSettings.value = settings }
    fun setBaseEqualizer(settings: EqualizerSettings) { _baseEqualizerSettings.value = settings }
    fun setGlobalEqualizer(settings: EqualizerSettings) { _globalEqualizerSettings.value = settings }
    fun setPauseAtEnd(value: Boolean) { _pauseAtEnd.value = value }
    fun setSignalMonitoring(enabled: Boolean) { _signalMonitoring.value = enabled }

    /**
     * Callback target for the active audio processor.
     *
     * StateFlow value assignment is thread-safe, so this can be called from
     * the Media3 audio thread. The processor should publish at a low cadence
     * (for example, once per 40-100 ms), rather than once per PCM sample.
     */
    fun publishInputSignalMetrics(metrics: AudioSignalMetrics) {
        _inputSignalMetrics.value = metrics.sanitized()
    }


    fun publishSignalMetrics(metrics: AudioSignalMetrics) {
        _signalMetrics.value = metrics.sanitized()
    }

    /** Clears stale meter values when playback has no active audio signal. */
    fun resetSignalMetrics() {
        _inputSignalMetrics.value = AudioSignalMetrics.DEFAULT
        _signalMetrics.value = AudioSignalMetrics.DEFAULT
        _smartGainLive.value = SmartGainLiveState()
    }

    fun serviceStopped() {
        _isPlaying.value = false
        _audioSessionId.value = 0
        resetSignalMetrics()
    }
}
