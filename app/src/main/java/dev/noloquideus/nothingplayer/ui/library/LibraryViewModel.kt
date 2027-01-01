package dev.noloquideus.nothingplayer.ui.library

import android.net.Uri
import android.content.SharedPreferences
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.data.StorageMoveKind
import dev.noloquideus.nothingplayer.data.storageMessage
import dev.noloquideus.nothingplayer.data.TrackAudioVariant
import dev.noloquideus.nothingplayer.data.MetadataResult
import dev.noloquideus.nothingplayer.data.ArtistEntity
import dev.noloquideus.nothingplayer.data.ArtistNameParser
import dev.noloquideus.nothingplayer.download.DownloadCoordinator
import dev.noloquideus.nothingplayer.download.DownloadUiState
import dev.noloquideus.nothingplayer.download.MusicSearchResult
import dev.noloquideus.nothingplayer.download.MusicSource
import dev.noloquideus.nothingplayer.download.MusicSourceSearch
import dev.noloquideus.nothingplayer.download.musicIdentity
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackPersonalSettings
import dev.noloquideus.nothingplayer.glyph.GlyphPresetRepository
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsRepository
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

data class MusicSourceSearchUiState(
    val open: Boolean = false,
    val targetTrackUri: String? = null,
    val initialQuery: String = "",
    val selectedSources: Set<MusicSource> = MusicSource.entries.toSet(),
    val currentUrl: String? = null,
    val results: List<MusicSearchResult> = emptyList(),
    val errors: Map<MusicSource, String> = emptyMap(),
    val searching: Boolean = false,
)

enum class LibraryFilter(val title: String, val sortKey: String) {
    DEFAULT(trNow("Added order"), "default"),
    TITLE(trNow("Title"), "title"),
    ARTIST(trNow("Artist"), "artist"),
    MOST_PLAYED(trNow("Most played"), "most_played"),
    LEAST_PLAYED(trNow("Least played"), "least_played"),
    RECENT(trNow("Recently added"), "recent"),
    QUEUE(trNow("Current queue"), "queue"),
}

enum class ArtistSortMode(val title: String) {
    NAME(trNow("Name A–Z")),
    MOST_TRACKS(trNow("Most tracks")),
}

data class ArtistUiState(
    val query: String = "",
    val sort: ArtistSortMode = ArtistSortMode.NAME,
    val grid: Boolean = true,
    val addingArtist: Boolean = false,
    val artistName: String = "",
)

data class ArtistCatalogState(
    val memberships: Int = 0,
    val visibleArtists: List<ArtistEntity> = emptyList(),
    val tracksByArtist: Map<Long, List<Track>> = emptyMap(),
)

private data class LibraryBrowseQuery(val search: String, val artistId: Long?, val artistName: String, val sortMode: String)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val repository: TrackRepository,
    private val playback: PlaybackConnection,
    private val downloads: DownloadCoordinator,
    private val scope: CoroutineScope,
    glyphPresetRepository: GlyphPresetRepository,
    equalizerSettingsRepository: EqualizerSettingsRepository,
    private val sourceSearch: MusicSourceSearch,
    scrollPreferences: SharedPreferences? = null,
) {
    private val reorderMutex = Mutex()
    val glyphPresets = glyphPresetRepository.presets.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val globalEqualizer = equalizerSettingsRepository.settings.stateIn(scope, SharingStarted.Eagerly, EqualizerSettings())
    private val query = MutableStateFlow("")
    private var libraryQuery = ""
    private var queueQuery = ""
    private val _libraryFilter = MutableStateFlow(LibraryFilter.DEFAULT)
    val libraryFilter = _libraryFilter.asStateFlow()
    val searchQuery = query.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _editingTrack = MutableStateFlow<Track?>(null)
    val editingTrack = _editingTrack.asStateFlow()
    private val _audioVariants = MutableStateFlow<List<TrackAudioVariant>>(emptyList())
    val audioVariants = _audioVariants.asStateFlow()
    private var audioVariantsJob: Job? = null
    private val dismissedDownload = MutableStateFlow<java.util.UUID?>(null)
    private val requestedDownload = MutableStateFlow<java.util.UUID?>(null)
    private val _downloadSheetOpen = MutableStateFlow(false)
    val downloadSheetOpen = _downloadSheetOpen.asStateFlow()
    private val _metadataSearchOpen = MutableStateFlow(false)
    val metadataSearchOpen = _metadataSearchOpen.asStateFlow()
    private val _metadataResults = MutableStateFlow<List<MetadataResult>>(emptyList())
    val metadataResults = _metadataResults.asStateFlow()
    private val _metadataSearching = MutableStateFlow(false)
    val metadataSearching = _metadataSearching.asStateFlow()
    private val _metadataSaving = MutableStateFlow(false)
    val metadataSaving = _metadataSaving.asStateFlow()
    private val _metadataError = MutableStateFlow<String?>(null)
    val metadataError = _metadataError.asStateFlow()
    private var metadataSearchJob: Job? = null
    private val _sourceUiState = MutableStateFlow(MusicSourceSearchUiState())
    val sourceUiState = _sourceUiState.asStateFlow()
    private var sourceSearchJob: Job? = null
    private val _createSongOpen = MutableStateFlow(false)
    val createSongOpen = _createSongOpen.asStateFlow()
    private val _artistSheetOpen = MutableStateFlow(false)
    val artistSheetOpen = _artistSheetOpen.asStateFlow()
    private val _selectedArtistId = MutableStateFlow<Long?>(null)
    val selectedArtistId = _selectedArtistId.asStateFlow()
    private val _artistUiState = MutableStateFlow(ArtistUiState())
    val artistUiState = _artistUiState.asStateFlow()
    val downloadState: StateFlow<DownloadUiState> = combine(
        requestedDownload.flatMapLatest { id -> if (id == null) downloads.observe() else downloads.observe(id) },
        dismissedDownload,
    ) { state, dismissed ->
        if (state.id == dismissed) DownloadUiState() else state
    }.stateIn(scope, SharingStarted.Eagerly, DownloadUiState())
    val lyricsDownloadEnabled: Boolean get() = downloads.lyricsDownloadEnabled()
    fun setLyricsDownloadEnabled(enabled: Boolean) = downloads.setLyricsDownloadEnabled(enabled)
    // The queue already needs the whole library. Share its snapshot with the
    // visible rows rather than creating a second Room PagingSource that resets
    // whenever listening counters are written. Library snapshots ignore counters,
    // while retaining metadata and any ordering changes.
    private val trackSnapshots = repository.tracks.map(::LibraryTrackSnapshot).distinctUntilChanged()
        .shareIn(scope, SharingStarted.Eagerly, replay = 1)
    val allTracks = trackSnapshots.map { it.tracks }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    internal val scrollPositions = LibraryScrollPositions(
        readSaved = { position ->
            val prefix = "${position.sortMode}:${position.searching}:"
            scrollPreferences?.getString(prefix + "key", null)?.let { key ->
                LibraryScrollAnchor(key, scrollPreferences.getInt(prefix + "index", 0), scrollPreferences.getInt(prefix + "offset", 0).coerceAtLeast(0))
            }
        },
        writeSaved = { position, anchor ->
            val prefix = "${position.sortMode}:${position.searching}:"
            scrollPreferences?.edit()?.putString(prefix + "key", anchor.key)
                ?.putInt(prefix + "index", anchor.index)?.putInt(prefix + "offset", anchor.offset)?.apply()
        },
    )
    val artists = repository.artists.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val artistCatalog = combine(artists, allTracks, artistUiState) { artistRows, trackRows, uiState ->
        val tracksByArtist = artistRows.associate { artist ->
            artist.id to trackRows.filter { track -> track.belongsTo(artist) }
        }
        val visibleArtists = artistRows
            .filter { artist -> uiState.query.isBlank() || artist.name.contains(uiState.query, ignoreCase = true) }
            .let { filtered ->
                when (uiState.sort) {
                    ArtistSortMode.MOST_TRACKS -> filtered.sortedByDescending { tracksByArtist[it.id].orEmpty().size }
                    ArtistSortMode.NAME -> filtered.sortedBy { it.name.lowercase() }
                }
            }
        ArtistCatalogState(
            memberships = tracksByArtist.values.sumOf { it.size },
            visibleArtists = visibleArtists,
            tracksByArtist = tracksByArtist,
        )
    }.stateIn(scope, SharingStarted.Eagerly, ArtistCatalogState())
    /** SQL filters and sorts lightweight URIs; the LazyColumn renders only visible
     * rows from the already shared track snapshot. No page window can shift under
     * the user's scroll position when a listening counter changes. */
    internal val libraryBrowse = combine(
        query.debounce(250).distinctUntilChanged(),
        _selectedArtistId,
        artists,
        _libraryFilter,
    ) { search, artistId, artistRows, filter ->
        val artistName = artistRows.firstOrNull { it.id == artistId }?.name.orEmpty()
        LibraryBrowseQuery(search.trim(), artistId, artistName, filter.sortKey)
    }.distinctUntilChanged().flatMapLatest { (search, artistId, artistName, sortMode) ->
        if (sortMode == LibraryFilter.QUEUE.sortKey) {
            combine(playback.queueTracks, trackSnapshots) { queue, snapshot ->
                val rows = queueBrowseTracks(queue, snapshot.tracks, search)
                LibraryBrowseSnapshot(LibraryScrollScope(search.isNotBlank(), sortMode, null), LibraryTrackSnapshot(rows))
            }
        } else combine(repository.libraryTrackUris(search, artistId, artistName, sortMode), trackSnapshots) { uris, snapshot ->
            val byUri = snapshot.tracks.associateBy(Track::uri)
            LibraryBrowseSnapshot(LibraryScrollScope(search.isNotBlank(), sortMode, artistId), LibraryTrackSnapshot(uris.mapNotNull(byUri::get)))
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)
    val playbackState = playback.state
    /** Media id changes only when the track changes; unlike playbackState this does not
     * invalidate the whole library every 500 ms while the progress clock advances. */
    val currentMediaId = playback.state
        .map { it.currentMediaId }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, null)
    val isPlaying = playback.state
        .map { it.isPlaying }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, false)

    fun setSearchQuery(value: String) { query.value = value }
    fun setLibraryFilter(filter: LibraryFilter) {
        val wasQueue = _libraryFilter.value == LibraryFilter.QUEUE
        val isQueue = filter == LibraryFilter.QUEUE
        if (wasQueue != isQueue) {
            if (wasQueue) { queueQuery = query.value; query.value = libraryQuery }
            else { libraryQuery = query.value; query.value = queueQuery }
        }
        _libraryFilter.value = filter
    }
    fun showQueue() { setLibraryFilter(LibraryFilter.QUEUE) }
    fun playQueuedTrack(track: Track): Boolean = playback.playQueuedTrack(track.uri)
    fun removeFromQueue(track: Track) = playback.removeMediaItem(track.uri)
    fun moveQueuedTrack(track: Track, direction: Int) = playback.moveQueuedTrack(track.uri, direction)
    fun openArtists() { _artistSheetOpen.value = true }
    fun closeArtists() {
        _artistSheetOpen.value = false
        resetArtistUiState()
    }
    fun selectArtist(id: Long?) { _selectedArtistId.value = id }
    fun setArtistQuery(value: String) { _artistUiState.update { it.copy(query = value) } }
    fun setArtistSort(sort: ArtistSortMode) { _artistUiState.update { it.copy(sort = sort) } }
    fun setArtistGrid(grid: Boolean) { _artistUiState.update { it.copy(grid = grid) } }
    fun setArtistAdding(value: Boolean) { _artistUiState.update { it.copy(addingArtist = value) } }
    fun setArtistName(value: String) { _artistUiState.update { it.copy(artistName = value) } }
    private fun resetArtistUiState() {
        _selectedArtistId.value = null
        _artistUiState.value = ArtistUiState()
    }
    fun createArtist(name: String) {
        _artistUiState.value = _artistUiState.value.copy(artistName = "", addingArtist = false)
        scope.launch {
            val artist = repository.createArtist(name)
            if (artist != null) _message.value = "Artist created: ${artist.name}"
        }
    }
    fun deleteArtist(id: Long) {
        scope.launch {
            repository.deleteArtist(id)
            if (_selectedArtistId.value == id) _selectedArtistId.value = null
            _message.value = trNow("Artist deleted; songs were kept")
        }
    }
    fun attachTrackToArtist(track: Track, artistId: Long) {
        scope.launch {
            repository.attachTrackToArtist(track.uri, artistId)
            _message.value = trNow("Song attached to artist")
        }
    }

    fun openMetadataSearch() {
        _metadataResults.value = emptyList()
        _metadataSearchOpen.value = true
    }
    fun openCreateSong() {
        metadataSearchJob?.cancel()
        metadataSearchJob = null
        _metadataSearching.value = false
        _metadataResults.value = emptyList()
        _metadataError.value = null
        _createSongOpen.value = true
    }
    fun closeCreateSong() {
        if (_metadataSaving.value) return
        metadataSearchJob?.cancel()
        metadataSearchJob = null
        _metadataSearching.value = false
        _createSongOpen.value = false
    }
    fun openSourceSearch(sources: Set<MusicSource>, query: String) {
        sourceSearchJob?.cancel()
        _sourceUiState.value = MusicSourceSearchUiState(open = true, initialQuery = query, selectedSources = sources)
    }
    private fun openSourceSearchForTrack(track: Track, title: String, sources: Set<MusicSource>, query: String) {
        sourceSearchJob?.cancel()
        _sourceUiState.value = MusicSourceSearchUiState(
            open = true, targetTrackUri = track.uri, initialQuery = query.ifBlank { title },
            selectedSources = sources, currentUrl = track.sourceUrl.takeIf { track.isAvailable },
        )
    }
    fun closeSourceSearch() {
        sourceSearchJob?.cancel()
        sourceSearchJob = null
        _sourceUiState.update { it.copy(searching = false, open = false) }
    }
    fun searchMusicSources(value: String, sources: Set<MusicSource>) {
        if (value.isBlank() || sources.isEmpty()) return
        sourceSearchJob?.cancel()
        sourceSearchJob = scope.launch {
            _sourceUiState.update { it.copy(searching = true, results = emptyList(), errors = emptyMap()) }
            try {
                val outcome = sourceSearch.search(value.trim(), sources)
                _sourceUiState.update { it.copy(results = outcome.results, errors = outcome.errors) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _message.value = error.message ?: trNow("Music search failed")
            } finally {
                if (sourceSearchJob == coroutineContext[Job]) _sourceUiState.update { it.copy(searching = false) }
            }
        }
    }
    fun importMusicResult(result: MusicSearchResult) {
        val identity = musicIdentity(result.title, result.artist)
        val matchingUri = identity?.let { key -> allTracks.value.firstOrNull { musicIdentity(it.title, it.artist) == key }?.uri }
        runCatching { downloads.enqueueResult(result, _sourceUiState.value.targetTrackUri ?: matchingUri) }
            .onSuccess { id ->
                requestedDownload.value = id
                dismissedDownload.value = null
                _sourceUiState.update { it.copy(open = false) }
                _createSongOpen.value = false
                _downloadSheetOpen.value = true
            }
            .onFailure { _message.value = it.message ?: trNow("Could not import this track") }
    }
    fun closeMetadataSearch() { _metadataSearchOpen.value = false }
    fun searchMetadata(value: String) {
        if (value.isBlank() || _metadataSaving.value) return
        metadataSearchJob?.cancel()
        _metadataSearching.value = true
        _metadataResults.value = emptyList()
        _metadataError.value = null
        metadataSearchJob = scope.launch {
            try {
                _metadataResults.value = repository.searchMetadata(value.trim())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _metadataError.value = error.message ?: trNow("Metadata search failed")
            } finally {
                if (metadataSearchJob == coroutineContext[Job]) _metadataSearching.value = false
            }
        }
    }
    fun saveMetadata(result: MetadataResult) {
        if (_metadataSaving.value) return
        _metadataSaving.value = true
        _metadataError.value = null
        scope.launch {
            try {
                repository.saveMetadata(result)
                _metadataSearchOpen.value = false
                _createSongOpen.value = false
                _message.value = trNow("Saved cover and lyrics. Attach an MP3 from the library later.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _metadataError.value = error.message ?: trNow("Could not save song details")
            } finally {
                _metadataSaving.value = false
            }
        }
    }

    fun saveRecognized(title: String, artist: String) {
        scope.launch {
            val result = runCatching { repository.searchMetadata("$artist $title") }
                .getOrDefault(emptyList()).firstOrNull {
                    it.title.equals(title, ignoreCase = true) && it.artist.contains(artist, ignoreCase = true)
                } ?: MetadataResult(title, artist, "", null)
            runCatching { repository.saveMetadata(result) }
                .onSuccess { _message.value = trNow("Recognized track saved. You can attach its audio later.") }
                .onFailure { _message.value = it.message ?: trNow("Could not save recognized track") }
        }
    }

    private val _libraryProtectionBusy = MutableStateFlow(false)
    val libraryProtectionBusy = _libraryProtectionBusy.asStateFlow()

    private fun libraryOperation(operation: suspend () -> String) {
        if (_libraryProtectionBusy.value) return
        _libraryProtectionBusy.value = true
        scope.launch {
            try { _message.value = operation() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { _message.value = storageMessage(error.message ?: trNow("Library operation failed")) }
            finally { _libraryProtectionBusy.value = false }
        }
    }

    fun exportLibrary(uri: Uri) = libraryOperation {
        val result = repository.exportLibrary(uri)
        "Exported ${result.imported} audio files; ${result.errors.size} failed."
    }

    private val _storageMovePrompt = MutableStateFlow<StorageMovePrompt?>(null)
    val storageMovePrompt = _storageMovePrompt.asStateFlow()

    fun prepareLibraryMove(uri: Uri) = prepareStorageMove(StorageMoveKind.LIBRARY, uri)

    fun prepareSavedFilesMove(uri: Uri) = prepareStorageMove(StorageMoveKind.SAVED, uri)

    fun prepareBackupMove(uri: Uri) = prepareStorageMove(StorageMoveKind.BACKUP, uri)

    fun confirmStorageMove() {
        val prompt = _storageMovePrompt.value ?: return
        _storageMovePrompt.value = null
        libraryOperation { storageMessage(repository.moveStorage(prompt.kind, prompt.uri)) }
    }

    fun cancelStorageMove() {
        _storageMovePrompt.value = null
    }

    private fun prepareStorageMove(kind: StorageMoveKind, uri: Uri) {
        if (_libraryProtectionBusy.value) return
        _libraryProtectionBusy.value = true
        scope.launch {
            try {
                val preview = repository.previewStorageMove(kind, uri)
                _storageMovePrompt.value = StorageMovePrompt(kind, uri, preview.files, preview.bytes)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _message.value = storageMessage(error.message ?: trNow("Library operation failed"))
            } finally {
                _libraryProtectionBusy.value = false
            }
        }
    }

    private val _folderImportProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val folderImportProgress = _folderImportProgress.asStateFlow()

    fun importAudioFolder(uri: Uri) = libraryOperation {
        _folderImportProgress.value = 0 to 0
        try {
            val result = repository.importAudioFolder(uri) { completed, total ->
                _folderImportProgress.value = completed to total
            }
            if (result.imported == 0 && result.skipped == 0 && result.errors.isEmpty()) {
                trNow("No supported audio files in the selected folder")
            } else {
                "Added ${result.imported} tracks · ${result.skipped} duplicates · ${result.errors.size} failed" +
                    (result.errors.firstOrNull()?.let { " · $it" } ?: "")
            }
        } finally { _folderImportProgress.value = null }
    }

    fun musicBackupWarning(): String? = repository.musicBackupWarning()

    fun import(uris: List<Uri>) {
        scope.launch {
            val result = repository.importUris(uris)
            _message.value = when {
                result.errors.isEmpty() -> "Imported ${result.imported} track(s)"
                else -> "Imported ${result.imported}; ${result.errors.size} failed"
            }
        }
    }

    fun play(track: Track) = playback.playTrack(track, allTracks.value.filter(Track::isAvailable).sortedBy { it.sortOrder })
    fun playArtist(tracks: List<Track>, shuffle: Boolean = false) {
        val queue = tracks.filter(Track::isAvailable).let { if (shuffle) it.shuffled() else it }
        queue.firstOrNull()?.let { playback.playTrack(it, queue) }
    }
    fun playNext(track: Track) { _message.value = trNow(if (playback.playNext(track)) "Added to play next" else "Unable to add to queue") }
    fun addToQueue(track: Track) { _message.value = trNow(if (playback.addToQueue(track)) "Added to queue" else "Unable to add to queue") }
    fun remove(track: Track) {
        playback.removeMediaItem(track.uri)
        scope.launch { repository.remove(track.uri); _message.value = trNow("Track removed from library; files kept in Recently removed") }
    }
    fun attachAudio(track: Track, uri: Uri) {
        scope.launch {
            val attached = runCatching { repository.attachAudio(track.uri, uri) }
                .onFailure { _message.value = it.message ?: trNow("Could not attach MP3") }
                .getOrNull()
            if (attached != null) _message.value = "MP3 attached to ${attached.title}"
        }
    }
    fun addLocalAudioVariant(track: Track, uri: Uri) {
        scope.launch {
            runCatching { repository.addLocalAudioVariant(track.uri, uri) }
                .onSuccess { updated ->
                    if (updated != null) {
                        if (_editingTrack.value?.uri == track.uri) _editingTrack.value = updated
                        _message.value = trNow("Audio file added; previous versions are still available")
                    } else _message.value = trNow("Song no longer exists")
                }
                .onFailure { _message.value = it.message ?: trNow("Could not add audio file") }
        }
    }
    fun moveUp(track: Track) = scope.launch {
        reorderMutex.withLock { repository.move(track.uri, -1) }
    }
    fun moveDown(track: Track) = scope.launch {
        reorderMutex.withLock { repository.move(track.uri, 1) }
    }
    fun beginEdit(track: Track) {
        _editingTrack.value = track
        audioVariantsJob?.cancel()
        _audioVariants.value = emptyList()
        audioVariantsJob = scope.launch {
            repository.ensureAudioVariant(track.uri)
            repository.audioVariants(track.uri).collect { _audioVariants.value = it }
        }
    }
    fun cancelEdit() {
        audioVariantsJob?.cancel()
        audioVariantsJob = null
        _audioVariants.value = emptyList()
        _editingTrack.value = null
    }
    fun selectAudioVariant(track: Track, variantId: Long) {
        scope.launch {
            val selected = repository.activateAudioVariant(track.uri, variantId)
            if (selected == null) _message.value = "This audio file is no longer available"
            else {
                _editingTrack.value = selected
                _message.value = trNow("Audio version selected")
            }
        }
    }
    fun deleteAudioVariant(track: Track, variantId: Long) {
        scope.launch {
            val deleted = runCatching { repository.deleteAudioVariant(track.uri, variantId) }
                .onFailure { _message.value = it.message ?: trNow("Could not delete audio file") }
                .getOrDefault(false)
            if (deleted) _message.value = trNow("Audio version removed; original file kept")
        }
    }
    fun chooseOnlineAudio(sources: Set<MusicSource>, query: String) {
        val track = _editingTrack.value ?: return
        openSourceSearchForTrack(track, track.title, sources, query.trim())
    }
    fun saveEdits(title: String, artist: String, lyrics: String, lyricsLrc: String, artwork: ByteArray?, personalSettings: TrackPersonalSettings) {
        val track = _editingTrack.value ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            _message.value = trNow("Title cannot be empty")
            return
        }
        scope.launch {
            applyEdits(track, cleanTitle, artist, lyrics, lyricsLrc, artwork, personalSettings)
            cancelEdit()
            _message.value = trNow("Track updated")
        }
    }
    private suspend fun applyEdits(track: Track, title: String, artist: String, lyrics: String, lyricsLrc: String, artwork: ByteArray?, personalSettings: TrackPersonalSettings) {
        repository.updateMetadata(
            uri = track.uri,
            title = title.trim(),
            artist = artist.trim().ifBlank { trNow("Unknown artist") },
            lyrics = lyrics.trim(),
            lyricsLrc = lyricsLrc.trim(),
            artwork = artwork,
        )
        repository.updatePersonalSettings(track.uri, personalSettings)
    }
    fun togglePlayPause() = playback.togglePlayPause()
    fun openDownload() { _downloadSheetOpen.value = true }
    fun closeDownload() {
        downloadState.value.id?.takeUnless { downloadState.value.isActive }?.let {
            dismissedDownload.value = it
            requestedDownload.value = null
        }
        _downloadSheetOpen.value = false
    }
    fun startDownload(url: String) { enqueueDownload(url) }
    fun startDownloadFromCreate(url: String): Boolean {
        val started = enqueueDownload(url)
        if (started) closeCreateSong()
        return started
    }
    fun addAudioVariantFromLink(track: Track, url: String): Boolean {
        if (_editingTrack.value?.uri != track.uri || downloadState.value.isActive || _downloadSheetOpen.value) return false
        return enqueueDownload(url, track.uri)
    }
    private fun enqueueDownload(url: String, replacementTrackUri: String? = null): Boolean =
        runCatching { downloads.enqueue(url, replacementTrackUri) }
        .onSuccess { id ->
            requestedDownload.value = id
            dismissedDownload.value = null
            _downloadSheetOpen.value = true
        }
        .onFailure { _message.value = it.message ?: trNow("Paste a supported music link") }
        .isSuccess
    fun cancelDownload() { downloadState.value.id?.let(downloads::cancel) }
    fun retryDownload() {
        downloadState.value.normalizedUrl.takeIf(String::isNotBlank)?.let(::startDownload)
    }
    fun clearMessage() { _message.value = null }
    fun showMessage(value: String) { _message.value = value }
}

private fun Track.belongsTo(artist: ArtistEntity): Boolean =
    ArtistNameParser.split(this.artist).any { it.equals(artist.name, ignoreCase = true) }


data class StorageMovePrompt(val kind: StorageMoveKind, val uri: Uri, val files: Int, val bytes: Long)
