package dev.noloquideus.nothingplayer.ui.library

import android.net.Uri
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.data.MetadataResult
import dev.noloquideus.nothingplayer.download.DownloadCoordinator
import dev.noloquideus.nothingplayer.download.DownloadUiState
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
    private val downloads: DownloadCoordinator,
    private val scope: CoroutineScope,
) {
    enum class SmartFilter { ALL, RECENTLY_PLAYED, MOST_PLAYED, FAVORITES, NEVER_PLAYED }
    private val query = MutableStateFlow("")
    val searchQuery = query.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _editingTrack = MutableStateFlow<Track?>(null)
    val editingTrack = _editingTrack.asStateFlow()
    private val dismissedDownload = MutableStateFlow<java.util.UUID?>(null)
    private val _downloadSheetOpen = MutableStateFlow(false)
    val downloadSheetOpen = _downloadSheetOpen.asStateFlow()
    private val _metadataSearchOpen = MutableStateFlow(false)
    val metadataSearchOpen = _metadataSearchOpen.asStateFlow()
    private val _metadataResults = MutableStateFlow<List<MetadataResult>>(emptyList())
    val metadataResults = _metadataResults.asStateFlow()
    private val _metadataSearching = MutableStateFlow(false)
    val metadataSearching = _metadataSearching.asStateFlow()
    private val _createSongOpen = MutableStateFlow(false)
    val createSongOpen = _createSongOpen.asStateFlow()
    private val _artistSheetOpen = MutableStateFlow(false)
    val artistSheetOpen = _artistSheetOpen.asStateFlow()
    private val _selectedArtistId = MutableStateFlow<Long?>(null)
    val selectedArtistId = _selectedArtistId.asStateFlow()
    private val smartFilter = MutableStateFlow(SmartFilter.ALL)
    val selectedSmartFilter = smartFilter.asStateFlow()
    val downloadState: StateFlow<DownloadUiState> = combine(downloads.observe(), dismissedDownload) { state, dismissed ->
        if (state.id == dismissed) DownloadUiState() else state
    }.stateIn(scope, SharingStarted.Eagerly, DownloadUiState())
    val allTracks = repository.tracks.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val mostPlayed = repository.mostPlayed.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val neverPlayed = repository.neverPlayed.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val favorites = repository.favorites.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val artists = repository.artists.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val tracks: StateFlow<List<Track>> = combine(repository.tracks, query, _selectedArtistId, smartFilter) { rows, search, artistId, filter ->
        val selectedName = artists.value.firstOrNull { it.id == artistId }?.name
        val source = when (filter) {
            SmartFilter.ALL -> rows
            SmartFilter.MOST_PLAYED -> rows.sortedWith(compareByDescending<Track> { it.playCount }.thenByDescending { it.lastPlayedAt ?: 0L })
            SmartFilter.FAVORITES -> rows.filter(Track::favorite)
            SmartFilter.NEVER_PLAYED -> rows.filter { it.playCount == 0 }
            SmartFilter.RECENTLY_PLAYED -> rows.sortedByDescending { it.lastPlayedAt ?: 0L }
        }
        source.filter {
            (search.isBlank() || it.title.contains(search, ignoreCase = true) || it.artist.contains(search, ignoreCase = true)) &&
                (artistId == null || it.artistId == artistId || selectedName?.let { name -> it.artist.contains(name, ignoreCase = true) } == true)
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val playbackState = playback.state

    fun setSearchQuery(value: String) { query.value = value }
    fun setSmartFilter(filter: SmartFilter) { smartFilter.value = filter }
    fun openArtists() { _artistSheetOpen.value = true }
    fun closeArtists() { _artistSheetOpen.value = false }
    fun selectArtist(id: Long?) { _selectedArtistId.value = id }
    fun createArtist(name: String) {
        scope.launch {
            val artist = repository.createArtist(name)
            if (artist != null) _message.value = "Artist created: ${artist.name}"
        }
    }
    fun deleteArtist(id: Long) {
        scope.launch {
            repository.deleteArtist(id)
            if (_selectedArtistId.value == id) _selectedArtistId.value = null
            _message.value = "Artist deleted; songs were kept"
        }
    }
    fun attachTrackToArtist(track: Track, artistId: Long) {
        scope.launch {
            repository.attachTrackToArtist(track.uri, artistId)
            _message.value = "Song attached to artist"
        }
    }

    fun openMetadataSearch() {
        _metadataResults.value = emptyList()
        _metadataSearchOpen.value = true
    }
    fun openCreateSong() { _createSongOpen.value = true; _metadataResults.value = emptyList() }
    fun closeCreateSong() { _createSongOpen.value = false }
    fun closeMetadataSearch() { _metadataSearchOpen.value = false }
    fun searchMetadata(value: String) {
        if (value.isBlank()) return
        scope.launch {
            _metadataSearching.value = true
            _metadataResults.value = runCatching { repository.searchMetadata(value.trim()) }
                .onFailure { _message.value = it.message ?: "Metadata search failed" }
                .getOrDefault(emptyList())
            _metadataSearching.value = false
        }
    }
    fun saveMetadata(result: MetadataResult) {
        scope.launch {
            repository.saveMetadata(result)
            _metadataSearchOpen.value = false
            _createSongOpen.value = false
            _message.value = "Saved cover and lyrics. Attach an MP3 from the library later."
        }
    }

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
    fun toggleFavorite(track: Track) { scope.launch { repository.toggleFavorite(track.uri) } }
    fun playNext(track: Track) { playback.playNext(track); _message.value = "Added to play next" }
    fun addToQueue(track: Track) { playback.addToQueue(track); _message.value = "Added to queue" }
    fun remove(track: Track) {
        playback.removeMediaItem(track.uri)
        scope.launch { repository.remove(track.uri) }
    }
    fun attachAudio(track: Track, uri: Uri) {
        scope.launch {
            val attached = runCatching { repository.attachAudio(track.uri, uri) }
                .onFailure { _message.value = it.message ?: "Could not attach MP3" }
                .getOrNull()
            if (attached != null) _message.value = "MP3 attached to ${attached.title}"
        }
    }
    fun moveUp(track: Track) = scope.launch { repository.move(track.uri, -1) }
    fun moveDown(track: Track) = scope.launch { repository.move(track.uri, 1) }
    fun beginEdit(track: Track) { _editingTrack.value = track }
    fun cancelEdit() { _editingTrack.value = null }
    fun saveEdits(title: String, artist: String, lyrics: String, artwork: ByteArray?, glyphMode: String?, glyphIntensity: Float?, glyphEnabled: Boolean?) {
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
            repository.updateGlyphOverride(track.uri, glyphMode, glyphIntensity, glyphEnabled)
            _editingTrack.value = null
            _message.value = "Track updated"
        }
    }
    fun togglePlayPause() = playback.togglePlayPause()
    fun openDownload() { _downloadSheetOpen.value = true }
    fun closeDownload() {
        downloadState.value.id?.takeUnless { downloadState.value.isActive }?.let { dismissedDownload.value = it }
        _downloadSheetOpen.value = false
    }
    fun startDownload(url: String) {
        runCatching { downloads.enqueue(url) }
            .onSuccess {
                dismissedDownload.value = null
                _downloadSheetOpen.value = true
            }
            .onFailure { _message.value = it.message ?: "Paste a supported YouTube video link" }
    }
    fun cancelDownload() { downloadState.value.id?.let(downloads::cancel) }
    fun retryDownload() {
        downloadState.value.normalizedUrl.takeIf(String::isNotBlank)?.let(::startDownload)
    }
    fun clearMessage() { _message.value = null }
    fun showMessage(value: String) { _message.value = value }
}
