package dev.noloquideus.nothingplayer.playback

import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Application-owned state shared by the Android service and its controller. */
class PlaybackRuntime {
    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId = _audioSessionId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _equalizerSettings = MutableStateFlow(EqualizerSettings())
    val equalizerSettings = _equalizerSettings.asStateFlow()

    private val _pauseAtEnd = MutableStateFlow(false)
    val pauseAtEnd = _pauseAtEnd.asStateFlow()

    fun setAudioSessionId(id: Int) { _audioSessionId.value = id.takeIf { it > 0 } ?: 0 }
    fun setPlaying(playing: Boolean) { _isPlaying.value = playing }
    fun applyEqualizer(settings: EqualizerSettings) { _equalizerSettings.value = settings }
    fun setPauseAtEnd(value: Boolean) { _pauseAtEnd.value = value }
    fun serviceStopped() {
        _isPlaying.value = false
        _audioSessionId.value = 0
    }
}
