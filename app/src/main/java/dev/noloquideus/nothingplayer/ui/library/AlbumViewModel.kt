package dev.noloquideus.nothingplayer.ui.library

import dev.noloquideus.nothingplayer.data.AlbumRepository
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackPersonalSettings
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlbumViewModel(
    private val repository: AlbumRepository,
    trackRepository: TrackRepository,
    private val playback: PlaybackConnection,
    private val scope: CoroutineScope,
    private val audioDnaRepository: AudioDnaRepository,
) {
    val repositoryForNetwork: AlbumRepository get() = repository
    val albums = repository.albums.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val memberships = repository.memberships.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val libraryTracks = trackRepository.tracks.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val playbackState = playback.state
    val activeAlbumId = playback.activeAlbumId
    private val _selectedAlbumId = MutableStateFlow<Long?>(null)
    val selectedAlbumId = _selectedAlbumId.asStateFlow()
    private val _editingTrackUri = MutableStateFlow<String?>(null)
    val editingTrackUri = _editingTrackUri.asStateFlow()

    fun selectAlbum(id: Long?) { _selectedAlbumId.value = id }
    fun requestEdit(trackUri: String) { _editingTrackUri.value = trackUri }
    fun clearEdit() { _editingTrackUri.value = null }

    fun createAlbum(title: String, artwork: ByteArray?) = scope.launch {
        _selectedAlbumId.value = repository.create(title, artwork)
    }

    fun updateAlbum(id: Long, title: String, artwork: ByteArray?) = scope.launch { repository.update(id, title, artwork) }

    fun deleteAlbum(id: Long) = scope.launch {
        if (playback.activeAlbumId.value == id) playback.setQueue(libraryTracks.value, force = true, albumId = null)
        repository.delete(id)
        if (_selectedAlbumId.value == id) _selectedAlbumId.value = null
    }

    fun addTrack(albumId: Long, track: Track) = scope.launch { repository.addTrack(albumId, track) }
    fun removeTrack(albumId: Long, trackUri: String) = scope.launch { repository.removeTrack(albumId, trackUri) }
    fun updateSettings(albumId: Long, trackUri: String, settings: TrackPersonalSettings) = scope.launch {
        repository.updateTrackSettings(albumId, trackUri, settings)
    }
    fun moveTrack(albumId: Long, trackUri: String, direction: Int) = scope.launch {
        repository.moveTrack(albumId, trackUri, direction)
    }

    fun play(albumId: Long, trackUri: String) {
        val libraryByUri = libraryTracks.value.associateBy(Track::uri)
        val queue = memberships.value.asSequence().filter { it.albumId == albumId }.sortedBy { it.sortOrder }
            .mapNotNull { membership -> libraryByUri[membership.trackUri]?.let(membership::applyTo) }.toList()
        queue.firstOrNull { it.uri == trackUri }?.let { playback.playAlbumTrack(albumId, it, queue) }
    }

    fun togglePlayPause() = playback.togglePlayPause()

    fun activateRandom(albumId: Long) {
        val queue = playlistQueue(albumId)
        if (queue.isEmpty()) return
        val randomized = queue.shuffled()
        playback.playAlbumTrack(albumId, randomized.first(), randomized)
    }
    fun activateOriginal(albumId: Long) {
        val queue = playlistQueue(albumId)
        queue.firstOrNull()?.let { playback.playAlbumTrack(albumId, it, queue) }
    }

    fun activateDiscovery(albumId: Long) {
        val queue = playlistQueue(albumId)
            .sortedWith(compareBy<Track> { it.playCount }.thenBy { it.lastPlayedAt ?: Long.MIN_VALUE }.thenBy { it.sortOrder })
        queue.firstOrNull()?.let { playback.playAlbumTrack(albumId, it, queue) }
    }

    fun activateDna(albumId: Long) {
        scope.launch {
            val queue = playlistQueue(albumId)
            val seedUri = playback.state.value.currentMediaId ?: return@launch
            val seedTrack = queue.firstOrNull { it.uri == seedUri } ?: return@launch
            val profiles = audioDnaRepository.allProfiles.first()
            val seed = profiles.firstOrNull { it.trackUri == seedTrack.uri && it.sourceHash == AudioDnaRepository.sourceHash(seedTrack) } ?: return@launch
            val dnaQueue = AudioDnaRepository.queueByDna(seed, queue, profiles)
            if (dnaQueue.size > 1) playback.playAlbumTrack(albumId, dnaQueue.first(), dnaQueue)
        }
    }

    fun activateHarmony(albumId: Long) {
        scope.launch {
            val queue = playlistQueue(albumId)
            val seedUri = playback.state.value.currentMediaId ?: return@launch
            val seedTrack = queue.firstOrNull { it.uri == seedUri } ?: return@launch
            val profiles = audioDnaRepository.allProfiles.first()
            val seed = profiles.firstOrNull { it.trackUri == seedTrack.uri && it.sourceHash == AudioDnaRepository.sourceHash(seedTrack) } ?: return@launch
            val harmonyQueue = AudioDnaRepository.queueByHarmony(seed, queue, profiles)
            if (harmonyQueue.size > 1) playback.playAlbumTrack(albumId, harmonyQueue.first(), harmonyQueue)
        }
    }

    private fun playlistQueue(albumId: Long): List<Track> {
        val libraryByUri = libraryTracks.value.associateBy(Track::uri)
        return memberships.value.asSequence().filter { it.albumId == albumId }.sortedBy { it.sortOrder }
            .mapNotNull { membership -> libraryByUri[membership.trackUri]?.let(membership::applyTo) }.toList()
    }
}
