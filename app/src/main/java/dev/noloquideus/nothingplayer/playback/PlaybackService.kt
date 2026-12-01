package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import dev.noloquideus.nothingplayer.equalizer.EqualizerController
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class PlaybackService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private val equalizer = EqualizerController()

    override fun onCreate() {
        super.onCreate()
        serviceInstance = this
        player = ExoPlayer.Builder(this).build().also { exoPlayer ->
            exoPlayer.setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true,
            )
            exoPlayer.setHandleAudioBecomingNoisy(true)
            exoPlayer.addListener(object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    _audioSessionId.value = audioSessionId.takeIf { it > 0 } ?: 0
                    equalizer.attach(audioSessionId, _equalizerSettings.value)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                    if (!isPlaying) _audioSessionId.value = exoPlayer.audioSessionId.takeIf { it > 0 } ?: 0
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (exoPlayer.hasNextMediaItem()) {
                        exoPlayer.seekToNextMediaItem()
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                }
            })
        }
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        _isPlaying.value = false
        _audioSessionId.value = 0
        equalizer.release()
        mediaSession?.release()
        mediaSession = null
        player.release()
        super.onDestroy()
        serviceInstance = null
    }

    companion object {
        private val _audioSessionId = MutableStateFlow(0)
        val audioSessionId = _audioSessionId.asStateFlow()
        private val _isPlaying = MutableStateFlow(false)
        val isPlaying = _isPlaying.asStateFlow()
        private val _equalizerSettings = MutableStateFlow(EqualizerSettings())
        private var serviceInstance: PlaybackService? = null
        fun applyEqualizer(settings: EqualizerSettings) {
            _equalizerSettings.value = settings
            serviceInstance?.equalizer?.apply(settings)
        }
    }
}
