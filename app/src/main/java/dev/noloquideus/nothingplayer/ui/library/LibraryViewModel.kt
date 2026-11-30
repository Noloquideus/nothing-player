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
    private val _editingTrack = MutableStateFlow<Track?>(null)
    val editingTrack = _editingTrack.asStateFlow()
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
    fun remove(track: Track) {
        playback.removeMediaItem(track.uri)
        scope.launch { repository.remove(track.uri) }
    }
    fun beginEdit(track: Track) { _editingTrack.value = track }
    fun cancelEdit() { _editingTrack.value = null }
    fun saveEdits(title: String, artist: String, lyrics: String, artwork: ByteArray?) {
        val track = _editingTrack.value ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            _message.value = "Title cannot be empty"
            return
        }
        scope.launch {
            repository.updateMetadata(
                uri = track.uri,
                title = cleanTitle,
                artist = artist.trim().ifBlank { "Unknown artist" },
                lyrics = lyrics.trim(),
                artwork = artwork,
            )
            _editingTrack.value = null
            _message.value = "Track updated"
        }
    }
    fun togglePlayPause() = playback.togglePlayPause()
    fun clearMessage() { _message.value = null }
}
