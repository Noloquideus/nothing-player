package dev.noloquideus.nothingplayer.ui.player

import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class PlayerViewModel(
    repository: TrackRepository,
    private val playback: PlaybackConnection,
    scope: CoroutineScope,
) {
    val playbackState = playback.state
    val currentTrack: StateFlow<Track?> = combine(repository.tracks, playback.state) { tracks, state ->
        tracks.firstOrNull { it.uri == state.currentMediaId }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    fun togglePlayPause() = playback.togglePlayPause()
    fun seekTo(positionMs: Long) = playback.seekTo(positionMs)
    fun previous() = playback.previous()
    fun next() = playback.next()
}
