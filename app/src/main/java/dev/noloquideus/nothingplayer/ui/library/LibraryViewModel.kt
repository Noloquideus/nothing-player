package dev.noloquideus.nothingplayer.ui.library

import android.net.Uri
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(
    private val repository: TrackRepository,
    private val playback: PlaybackConnection,
    private val scope: CoroutineScope,
) {
    private val query = MutableStateFlow("")
    val searchQuery = query.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    val allTracks = repository.tracks.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val tracks: StateFlow<List<Track>> = combine(repository.tracks, query) { rows, search ->
        if (search.isBlank()) rows else rows.filter {
            it.title.contains(search, ignoreCase = true) || it.artist.contains(search, ignoreCase = true)
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val playbackState = playback.state

    fun setSearchQuery(value: String) { query.value = value }

    fun import(uris: List<Uri>) {
        scope.launch {
            val result = repository.importUris(uris)
            _message.value = when {
                result.errors.isEmpty() -> "Imported ${result.imported} track(s)"
                else -> "Imported ${result.imported}; ${result.errors.size} failed"
            }
        }
    }

    fun play(track: Track) = playback.playTrack(track, allTracks.value)
    fun remove(track: Track) { scope.launch { repository.remove(track.uri) } }
    fun togglePlayPause() = playback.togglePlayPause()
    fun clearMessage() { _message.value = null }
}
