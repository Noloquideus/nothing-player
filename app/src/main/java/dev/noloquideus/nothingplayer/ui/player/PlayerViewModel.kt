package dev.noloquideus.nothingplayer.ui.player

import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.lyrics.GeniusLyricsRepository
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val trackRepository: TrackRepository,
    private val playback: PlaybackConnection,
    private val scope: CoroutineScope,
) {
    private val lyricsRepository = GeniusLyricsRepository()
    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading = _lyricsLoading.asStateFlow()
    private val _lyricsError = MutableStateFlow<String?>(null)
    val lyricsError = _lyricsError.asStateFlow()
    val playbackState = playback.state
    val currentTrack: StateFlow<Track?> = combine(trackRepository.tracks, playback.state) { tracks, state ->
        tracks.firstOrNull { it.uri == state.currentMediaId }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    fun togglePlayPause() = playback.togglePlayPause()
    fun seekTo(positionMs: Long) = playback.seekTo(positionMs)
    fun setPlaybackSpeed(speed: Float) = playback.setPlaybackSpeed(speed)
    fun setPlaybackPitch(pitch: Float) = playback.setPlaybackPitch(pitch)
    fun resetPlaybackParameters() = playback.resetPlaybackParameters()
    fun previous() = playback.previous()
    fun next() = playback.next()
    fun cycleRepeatMode() = playback.cycleRepeatMode()
    fun fetchLyricsIfMissing(track: Track?) {
        if (track == null || track.lyrics.isNotBlank() || _lyricsLoading.value) return
        scope.launch {
            _lyricsLoading.value = true
            _lyricsError.value = null
            runCatching { lyricsRepository.search("${track.artist} ${track.title}").firstOrNull()?.let { lyricsRepository.fetch(it) } ?: error("Lyrics not found") }
                .onSuccess { trackRepository.updateLyrics(track.uri, it) }
                .onFailure { _lyricsError.value = it.message ?: "Lyrics unavailable" }
            _lyricsLoading.value = false
        }
    }
}
