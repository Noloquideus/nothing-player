package dev.noloquideus.nothingplayer.ui.remote

import android.net.Uri
import dev.noloquideus.nothingplayer.remote.ImportedAssetStore
import dev.noloquideus.nothingplayer.remote.ImportedTrackContent
import dev.noloquideus.nothingplayer.download.DownloadCoordinator
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.remote.ImportProvider
import dev.noloquideus.nothingplayer.remote.ImportedLibraryStore
import dev.noloquideus.nothingplayer.remote.ImportedPlaylist
import dev.noloquideus.nothingplayer.remote.ImportedMatch
import dev.noloquideus.nothingplayer.remote.LibraryImportClient
import dev.noloquideus.nothingplayer.remote.SpotifyAuthorization
import dev.noloquideus.nothingplayer.remote.exactMatch
import dev.noloquideus.nothingplayer.remote.remoteTrackKey
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext
import dev.noloquideus.nothingplayer.remote.RemoteAccount
import dev.noloquideus.nothingplayer.remote.RemoteMusicRepository
import dev.noloquideus.nothingplayer.remote.RemotePage
import dev.noloquideus.nothingplayer.remote.RemoteTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

data class RemoteMusicState(
    val accounts: List<RemoteAccount> = emptyList(),
    val selectedAccount: String = "audius",
    val query: String = "",
    val tracks: List<RemoteTrack> = emptyList(),
    val loading: Boolean = false,
    val connecting: Boolean = false,
    val hasMore: Boolean = false,
    val error: String? = null,
    val nowPlayingId: String? = null,
    val nowPlayingTrack: RemoteTrack? = null,
    val playing: Boolean = false,
    val playRequested: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val queue: List<RemoteTrack> = emptyList(),
    val repeatMode: Int = 0,
    val shuffle: Boolean = false,
    val playbackError: Boolean = false,
)

data class ImportMatchResult(
    val playlistId: String,
    val index: Int,
    val query: String,
    val candidates: List<RemoteTrack> = emptyList(),
)

data class OnlineLibraryState(
    val playlists: List<ImportedPlaylist> = emptyList(),
    val selectedId: String? = null,
    val preview: List<ImportedPlaylist> = emptyList(),
    val publicPreview: Boolean = false,
    val matchResult: ImportMatchResult? = null,
    val busy: Boolean = false,
    val status: String? = null,
    val error: String? = null,
    val spotifyPending: Boolean = false,
    val batchProgress: Pair<Int, Int>? = null,
)

class RemoteMusicViewModel(
    private val repository: RemoteMusicRepository,
    private val importedLibrary: ImportedLibraryStore,
    private val importClient: LibraryImportClient,
    private val playback: PlaybackConnection,
    private val scope: CoroutineScope,
    private val assets: ImportedAssetStore,
    private val downloads: DownloadCoordinator,
) {
    private val _state = MutableStateFlow(RemoteMusicState(accounts = repository.accounts))
    val state: StateFlow<RemoteMusicState> = _state.asStateFlow()
    private var request: Job? = null
    private var loaded = false
    private val _library = MutableStateFlow(OnlineLibraryState())
    val library: StateFlow<OnlineLibraryState> = _library.asStateFlow()
    private var libraryJob: Job? = null
    private var spotifyAuth: SpotifyAuthorization? = null
    private var remoteQueue = emptyList<RemoteTrack>()
    private var browseRequestGeneration = 0L
    private val attemptedMatches = mutableMapOf<Pair<String, String>, MutableSet<Int>>()

    init {
        scope.launch {
            playback.state.collect { player ->
                val current = remoteQueue.firstOrNull { "remote:${it.accountId}:${it.id}" == player.currentMediaId }
                _state.update { it.copy(
                    nowPlayingId = player.currentMediaId, nowPlayingTrack = current,
                    playing = current != null && player.isPlaying, playRequested = current != null && player.playWhenReady,
                    buffering = current != null && player.isBuffering, positionMs = if (current != null) player.positionMs else 0,
                    durationMs = if (current != null) player.durationMs.takeIf { it > 0 } ?: current.durationMs else 0L,
                    queue = if (current != null) remoteQueue else emptyList(),
                    repeatMode = player.repeatMode, shuffle = player.shuffleEnabled,
                    playbackError = current != null && player.playbackError != null,
                ) }
            }
        }
    }

    fun load() {
        if (loaded) return
        loaded = true
        refresh()
        scope.launch {
            try { val playlists = importedLibrary.read(); _library.update { it.copy(playlists = playlists) } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { _library.update { it.copy(error = "Could not read the imported library.") } }
        }
    }

    fun selectAccount(id: String) {
        if (_state.value.selectedAccount == id) return
        _state.update { it.copy(selectedAccount = id, tracks = emptyList(), hasMore = false, error = null) }
        refresh()
    }

    fun setQuery(value: String) {
        _state.update { it.copy(query = value, tracks = emptyList(), hasMore = false, error = null, loading = true) }
        browseRequestGeneration++
        request?.cancel()
        request = scope.launch { delay(350); fetch(0) }
    }

    fun refresh() {
        browseRequestGeneration++
        request?.cancel()
        request = scope.launch { fetch(0) }
    }

    fun loadMore() {
        val snapshot = _state.value
        if (snapshot.loading || !snapshot.hasMore) return
        browseRequestGeneration++
        request?.cancel()
        request = scope.launch { fetch(snapshot.tracks.size) }
    }

    private suspend fun fetch(offset: Int) {
        val snapshot = _state.value
        val generation = browseRequestGeneration
        _state.update { it.copy(loading = true, error = null) }
        try {
            val page: RemotePage = repository.tracks(snapshot.selectedAccount, snapshot.query, offset)
            if (generation != browseRequestGeneration || _state.value.selectedAccount != snapshot.selectedAccount || _state.value.query != snapshot.query) return
            _state.update { it.copy(tracks = if (offset == 0) page.tracks else it.tracks + page.tracks, hasMore = page.hasMore, loading = false) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (generation == browseRequestGeneration) _state.update { it.copy(loading = false, error = failure.message ?: trNow("Could not load music")) }
        }
    }

    fun connectSubsonic(server: String, username: String, passwordOrKey: String, apiKey: Boolean) {
        scope.launch {
            _state.update { it.copy(connecting = true, error = null) }
            try {
                val account = repository.connectSubsonic(server, username, passwordOrKey, apiKey)
                _state.update { it.copy(accounts = repository.accounts, selectedAccount = account.id, tracks = emptyList(), connecting = false) }
                refresh()
            } catch (failure: Exception) {
                _state.update { it.copy(connecting = false, error = failure.message ?: trNow("Could not connect")) }
            }
        }
    }

    fun connectJellyfin(server: String, username: String, password: String) {
        scope.launch {
            _state.update { it.copy(connecting = true, error = null) }
            try {
                val account = repository.connectJellyfin(server, username, password)
                _state.update { it.copy(accounts = repository.accounts, selectedAccount = account.id, tracks = emptyList(), connecting = false) }
                refresh()
            } catch (failure: Exception) {
                _state.update { it.copy(connecting = false, error = failure.message ?: trNow("Could not connect")) }
            }
        }
    }

    fun connectJamendo(clientId: String) = connect { repository.connectJamendo(clientId) }
    fun connectPlex(server: String, token: String) = connect { repository.connectPlex(server, token) }
    fun connectWebDav(server: String, username: String, password: String) = connect { repository.connectWebDav(server, username, password) }
    fun connectSoundCloud(clientId: String, clientSecret: String) = connect { repository.connectSoundCloud(clientId, clientSecret) }
    fun connectInternetArchive() = connect { repository.connectInternetArchive() }

    private fun connect(action: suspend () -> RemoteAccount) {
        scope.launch {
            _state.update { it.copy(connecting = true, error = null) }
            try {
                val account = action()
                _state.update { it.copy(accounts = repository.accounts, selectedAccount = account.id, tracks = emptyList(), connecting = false) }
                refresh()
            } catch (failure: Exception) {
                _state.update { it.copy(connecting = false, error = failure.message ?: trNow("Could not connect")) }
            }
        }
    }

    fun setAudiusKey(key: String) {
        scope.launch {
            try {
                repository.saveAudiusKey(key)
                _state.update { it.copy(accounts = repository.accounts, selectedAccount = repository.accounts.first { account -> account.service.name == "AUDIUS" }.id) }
                refresh()
            } catch (failure: Exception) {
                _state.update { it.copy(error = failure.message ?: trNow("Could not save API key")) }
            }
        }
    }

    fun removeAccount(id: String) {
        repository.remove(id)
        _state.update { it.copy(accounts = repository.accounts, selectedAccount = "audius", tracks = emptyList()) }
        refresh()
    }

    fun play(track: RemoteTrack) = playQueue(track, _state.value.tracks.ifEmpty { listOf(track) })
    fun playQueue(track: RemoteTrack, queue: List<RemoteTrack>) {
        if (!playback.state.value.isConnected) {
            _state.update { it.copy(error = "Playback service is not connected yet.") }
            return
        }
        remoteQueue = queue.takeIf { it.any { item -> item.id == track.id && item.accountId == track.accountId } } ?: listOf(track)
        _state.update { it.copy(nowPlayingTrack = track, queue = remoteQueue) }
        playback.playRemoteTrack(track, remoteQueue)
    }
    fun togglePlayback() = playback.togglePlayPause()
    fun next() = playback.next()
    fun previous() = playback.previous()
    fun seek(positionMs: Long) = playback.seekTo(positionMs)
    fun shuffle() = playback.toggleShuffle()
    fun repeat() = playback.cycleRepeatMode()

    private fun runLibraryWork(action: suspend () -> Unit) {
        if (_library.value.busy) return
        _library.update { it.copy(busy = true, error = null, status = null, batchProgress = null) }
        libraryJob = scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                // Parsing/network errors can contain private metadata or URLs. Only show explicitly safe messages.
                val message = when (e) {
                    is dev.noloquideus.nothingplayer.remote.ImportHttpException -> e.message
                    is kotlinx.serialization.SerializationException, is org.xml.sax.SAXException -> "Could not read the library export. Check its format."
                    is java.io.IOException -> "Could not read your export or reach the online service."
                    is IllegalArgumentException, is IllegalStateException -> e.message?.takeIf { !it.contains("://") && !it.contains("://", true) }?.take(240)
                    else -> null
                } ?: "Import or matching failed. Please try again."
                _library.update { it.copy(error = message) }
            }
            finally { _library.update { it.copy(busy = false, batchProgress = null) } }
        }
    }

    fun cancelLibraryWork() {
        libraryJob?.cancel()
        spotifyAuth = null
        _library.update { it.copy(spotifyPending = false, status = "Cancelled") }
    }

    fun prepareImport(provider: ImportProvider, uri: Uri, youtubeKey: String = "") = runLibraryWork {
        var playlists = importedLibrary.parse(provider, uri)
        if (provider == ImportProvider.YOUTUBE && youtubeKey.isNotBlank()) {
            try { playlists = importClient.enrichYouTube(playlists, youtubeKey) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { _library.update { it.copy(status = "Some video titles could not be fetched; the original IDs are preserved.") } }
        }
        _library.update { it.copy(preview = playlists) }
    }

    fun importPasted(provider: ImportProvider, name: String, text: String) = runLibraryWork {
        val playlists = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            dev.noloquideus.nothingplayer.remote.ImportedLibraryParser.parsePasted(provider, name, text)
        }
        _library.update { it.copy(preview = playlists) }
    }

    fun importPublicPlaylist(provider: ImportProvider, link: String) = runLibraryWork {
        val playlist = dev.noloquideus.nothingplayer.remote.PublicPlaylistClient().importPlaylist(provider, link)
        _library.update { it.copy(preview = listOf(playlist), publicPreview = true,
            status = "Only tracks visible on the public page are included; the list may be incomplete.") }
    }

    fun importYouTubePlaylist(link: String, key: String) = runLibraryWork {
        val playlist = importClient.importYouTubePlaylist(link, key)
        _library.update { it.copy(preview = listOf(playlist)) }
    }

    fun beginSpotifyImport(clientId: String, packageName: String): String? {
        if (_library.value.busy) return null
        return try {
            val auth = importClient.spotifyAuthorization(clientId.trim(), packageName)
            spotifyAuth = auth
            _library.update { it.copy(spotifyPending = true, error = null, status = "Continue in your browser and approve read-only library access.") }
            auth.url
        } catch (e: Exception) {
            _library.update { it.copy(error = e.message ?: "Could not start Spotify sign-in.") }
            null
        }
    }
    fun completeSpotifyImport(uri: Uri) {
        val auth = spotifyAuth ?: return
        val code = try { importClient.validateCallback(auth, uri.toString()) }
        catch (e: Exception) {
            spotifyAuth = null
            _library.update { it.copy(spotifyPending = false, error = e.message ?: "Spotify sign-in could not be verified.") }
            return
        }
        spotifyAuth = null
        _library.update { it.copy(spotifyPending = false) }
        runLibraryWork {
            val result = importClient.importSpotify(auth, code)
            _library.update { it.copy(preview = result.playlists, status = if (result.skippedPlaylists > 0) "${result.skippedPlaylists} followed or inaccessible playlists were skipped." else null) }
        }
    }

    fun dismissPreview() { if (!_library.value.busy) _library.update { it.copy(preview = emptyList(), publicPreview = false, status = null) } }
    fun saveImport(autoEnrich: Boolean = true) = runLibraryWork {
        val preview = _library.value.preview
        if (preview.isEmpty()) return@runLibraryWork
        val saved = importedLibrary.add(preview)
        _library.update { old -> old.copy(playlists = saved, preview = emptyList(), publicPreview = false, selectedId = preview.first().id, status = "Library imported.") }
        if (autoEnrich) {
            var remaining = 25
            for (item in preview) {
                if (remaining <= 0) break
                remaining -= enrich(item.id, remaining)
            }
        }
    }
    fun selectPlaylist(id: String?) { _library.update { it.copy(selectedId = id, matchResult = null, error = null, status = null) } }
    fun deletePlaylist(id: String) = runLibraryWork {
        val saved = importedLibrary.remove(id)
        assets.remove(id)
        attemptedMatches.keys.removeAll { it.first == id }
        _library.update { it.copy(playlists = saved, selectedId = if (it.selectedId == id) null else it.selectedId) }
    }

    fun openMatch(playlistId: String, index: Int) {
        val item = _library.value.playlists.firstOrNull { it.id == playlistId }?.songs?.getOrNull(index) ?: return
        _library.update { it.copy(matchResult = ImportMatchResult(playlistId, index, item.searchQuery), error = null, status = null) }
        if (item.searchQuery.isNotBlank()) searchMatch(item.searchQuery)
    }
    fun closeMatch() { if (!_library.value.busy) _library.update { it.copy(matchResult = null, error = null) } }
    fun searchMatch(query: String) {
        val current = _library.value.matchResult ?: return
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val account = _state.value.selectedAccount
        runLibraryWork {
            _library.update { it.copy(matchResult = current.copy(query = trimmed, candidates = emptyList())) }
            val candidates = repository.tracks(account, trimmed, 0, 30).tracks
            _library.update { it.copy(matchResult = current.copy(query = trimmed, candidates = candidates)) }
        }
    }
    fun selectMatch(track: RemoteTrack, play: Boolean) = runLibraryWork {
        val result = _library.value.matchResult ?: return@runLibraryWork
        val saved = importedLibrary.setMatch(result.playlistId, result.index, track.toMatch())
        _library.update { it.copy(playlists = saved, matchResult = null, status = "Track matched.") }
        if (play) playQueue(track, listOf(track))
    }
    fun clearMatch(playlistId: String, index: Int) = runLibraryWork {
        val saved = importedLibrary.setMatch(playlistId, index, null)
        _library.update { it.copy(playlists = saved) }
    }

    fun enrichNext(playlistId: String) = runLibraryWork { enrich(playlistId, 25) }
    internal suspend fun readContent(playlistId: String, index: Int): ImportedTrackContent? = assets.read(playlistId, index)

    private suspend fun enrich(playlistId: String, limit: Int): Int {
        val playlist = _library.value.playlists.firstOrNull { it.id == playlistId } ?: return 0
        val pending = playlist.songs.withIndex().filter { it.value.assets == null && it.value.title.isNotBlank() && it.value.artist.isNotBlank() }.take(limit)
        if (pending.isEmpty()) {
            _library.update { it.copy(status = "All identifiable tracks have been checked. Use manual matching for the rest.") }
            return 0
        }
        // Selected source first; other enabled providers are fallbacks. Downloads have independent eligibility.
        val accountIds = (listOf(_state.value.selectedAccount, "audius") + repository.accounts.map { it.id }).distinct()
        val failedAccounts = mutableSetOf<String>()
        val completed = mutableMapOf<Int, dev.noloquideus.nothingplayer.remote.ImportedSong>()
        var checked = 0
        try {
            for ((progress, entry) in pending.withIndex()) {
                coroutineContext.ensureActive()
                _library.update { it.copy(batchProgress = progress to pending.size) }
                val original = entry.value
                val local = assets.findLocal(original)
                var match = original.match
                var downloadable = original.downloadMatch
                var publicArtworkUrl: String? = null
                for (account in accountIds) {
                    if (account in failedAccounts || (match != null && (downloadable != null || local != null))) continue
                    // Only sources with an official public download endpoint need a secondary search.
                    if (match != null && account != "audius" && repository.accounts.firstOrNull { it.id == account }?.service !in
                        listOf(dev.noloquideus.nothingplayer.remote.RemoteService.AUDIUS, dev.noloquideus.nothingplayer.remote.RemoteService.JAMENDO)) continue
                    val candidates = try { repository.tracks(account, original.searchQuery, 0, 25).tracks }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { failedAccounts += account; continue }
                    val exact = exactMatch(original, candidates)
                    if (match == null && exact != null) match = exact.toMatch()
                    if (publicArtworkUrl == null && (account == "audius" || repository.accounts.firstOrNull { it.id == account }?.service in
                        listOf(dev.noloquideus.nothingplayer.remote.RemoteService.AUDIUS, dev.noloquideus.nothingplayer.remote.RemoteService.JAMENDO))) publicArtworkUrl = exact?.artworkUrl
                    if (downloadable == null && exact?.downloadAllowed == true) downloadable = exact.toMatch()
                    delay(150)
                }
                val content = assets.enrich(playlistId, entry.index, original, local, publicArtworkUrl)
                completed[entry.index] = original.copy(match = match, downloadMatch = downloadable, assets = content)
                checked++
                // Checkpoint small batches so cancelling retains already completed songs.
                if (completed.size >= 5) {
                    val saved = importedLibrary.setEnriched(playlistId, completed)
                    _library.update { it.copy(playlists = saved) }
                    completed.clear()
                }
            }
        } finally {
            if (completed.isNotEmpty()) kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                val saved = importedLibrary.setEnriched(playlistId, completed)
                _library.update { it.copy(playlists = saved) }
            }
        }
        _library.update { it.copy(status = "Track audio, covers and lyrics checked: " + checked + "/" + pending.size,
            error = if (failedAccounts.isNotEmpty()) "Some sources did not respond. Manual matching remains available." else null) }
        return checked
    }

    fun saveOffline(playlistId: String, index: Int) = runLibraryWork {
        val song = _library.value.playlists.firstOrNull { it.id == playlistId }?.songs?.getOrNull(index) ?: return@runLibraryWork
        if (assets.findLocal(song) != null) {
            _library.update { it.copy(status = "Audio is already in your library.") }
            return@runLibraryWork
        }
        val match = song.downloadMatch ?: error("No authorized downloadable version was found.")
        val track = resolve(match)?.takeIf { it.downloadAllowed } ?: error("The artist has not enabled public downloads.")
        downloads.enqueueAuthorizedRemote(track)
        _library.update { it.copy(status = "Download queued. See Downloads for progress.") }
    }

    /** Explicit bounded batch; never substitutes a similarly named song by a different artist. */
    fun matchNext(playlistId: String) = runLibraryWork {
        val playlist = _library.value.playlists.firstOrNull { it.id == playlistId } ?: return@runLibraryWork
        val account = _state.value.selectedAccount
        val attempted = attemptedMatches.getOrPut(playlistId to account) { mutableSetOf() }
        val pending = playlist.songs.withIndex().filter { it.index !in attempted && it.value.match == null && it.value.title.isNotBlank() && it.value.artist.isNotBlank() }.take(25)
        if (pending.isEmpty()) {
            _library.update { it.copy(status = "No more untried tracks with title and artist in this source. You can search manually or switch sources.") }
            return@runLibraryWork
        }
        val matches = mutableMapOf<Int, ImportedMatch>()
        val completed = mutableListOf<Int>()
        var sourceFailed = false
        for ((progress, entry) in pending.withIndex()) {
            coroutineContext.ensureActive()
            _library.update { it.copy(batchProgress = progress to pending.size) }
            val candidates = try { repository.tracks(account, entry.value.searchQuery, 0, 20).tracks }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { sourceFailed = true; break }
            exactMatch(entry.value, candidates)?.let { matches[entry.index] = it.toMatch() }
            completed += entry.index
            delay(180)
        }
        val saved = importedLibrary.setMatches(playlistId, matches)
        attempted.addAll(completed)
        _library.update { it.copy(playlists = saved, status = "${matches.size} of ${completed.size} checked tracks matched. Other tracks remain available for manual search.", error = if (sourceFailed) "The source stopped responding. Retry the remaining tracks later." else null) }
    }

    private fun RemoteTrack.toMatch() = ImportedMatch(accountId, remoteTrackKey(id), title, artist)
    private suspend fun resolve(match: ImportedMatch): RemoteTrack? {
        val queries = listOf(listOf(match.title, match.artist).joinToString(" ").trim(), match.title).distinct()
        for (query in queries) {
            val result = repository.tracks(match.accountId, query, 0, 50).tracks
                .firstOrNull { remoteTrackKey(it.id) == match.trackKey && it.accountId == match.accountId }
            if (result != null) return result
        }
        return null
    }

    fun playImported(playlistId: String, index: Int) {
        val item = _library.value.playlists.firstOrNull { it.id == playlistId }?.songs?.getOrNull(index) ?: return
        val match = item.match
        if (match == null && item.assets?.localUri == null) { openMatch(playlistId, index); return }
        runLibraryWork {
            val local = assets.findLocal(item)
            if (local != null) {
                playback.playTrack(local, listOf(local))
                return@runLibraryWork
            }
            if (match == null) {
                _library.update { it.copy(error = "The local file is no longer available. Search for another source.") }
                return@runLibraryWork
            }
            val track = resolve(match)
            if (track != null) playQueue(track, listOf(track))
            else _library.update { it.copy(error = "The saved online match is no longer available. Search for another source.") }
        }
    }
    fun playMatchedPlaylist(playlistId: String) = runLibraryWork {
        val playlist = _library.value.playlists.firstOrNull { it.id == playlistId } ?: return@runLibraryWork
        val matches = playlist.songs.mapNotNull { it.match }.take(100)
        require(matches.isNotEmpty()) { "Match tracks to an available source first." }
        val resolved = mutableListOf<RemoteTrack>()
        val failedAccounts = mutableSetOf<String>()
        for ((index, match) in matches.withIndex()) {
            coroutineContext.ensureActive()
            _library.update { it.copy(batchProgress = index to matches.size) }
            if (match.accountId in failedAccounts) continue
            try { resolve(match)?.let { resolved += it } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { failedAccounts += match.accountId }
            delay(180)
        }
        require(resolved.isNotEmpty()) { "No saved matches are currently available." }
        playQueue(resolved.first(), resolved)
        _library.update { it.copy(status = "${resolved.size} of ${matches.size} matched tracks queued (up to 100).") }
    }
}
