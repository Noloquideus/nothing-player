package dev.noloquideus.nothingplayer.ui.remote

import dev.noloquideus.nothingplayer.playback.PlaybackConnection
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
)

class RemoteMusicViewModel(
    private val repository: RemoteMusicRepository,
    private val playback: PlaybackConnection,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(RemoteMusicState(accounts = repository.accounts))
    val state: StateFlow<RemoteMusicState> = _state.asStateFlow()
    private var request: Job? = null
    private var loaded = false

    init {
        scope.launch {
            playback.state.collect { player ->
                _state.update { it.copy(nowPlayingId = player.currentMediaId, playing = player.isPlaying) }
            }
        }
    }

    fun load() {
        if (loaded) return
        loaded = true
        refresh()
    }

    fun selectAccount(id: String) {
        if (_state.value.selectedAccount == id) return
        _state.update { it.copy(selectedAccount = id, tracks = emptyList(), hasMore = false, error = null) }
        refresh()
    }

    fun setQuery(value: String) {
        _state.update { it.copy(query = value, tracks = emptyList(), hasMore = false, error = null) }
        request?.cancel()
        request = scope.launch { delay(350); fetch(0) }
    }

    fun refresh() {
        request?.cancel()
        request = scope.launch { fetch(0) }
    }

    fun loadMore() {
        val snapshot = _state.value
        if (snapshot.loading || !snapshot.hasMore) return
        request?.cancel()
        request = scope.launch { fetch(snapshot.tracks.size) }
    }

    private suspend fun fetch(offset: Int) {
        val snapshot = _state.value
        _state.update { it.copy(loading = true, error = null) }
        try {
            val page: RemotePage = repository.tracks(snapshot.selectedAccount, snapshot.query, offset)
            if (_state.value.selectedAccount != snapshot.selectedAccount || _state.value.query != snapshot.query) return
            _state.update { it.copy(tracks = if (offset == 0) page.tracks else it.tracks + page.tracks, hasMore = page.hasMore, loading = false) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            _state.update { it.copy(loading = false, error = failure.message ?: trNow("Could not load music")) }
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

    fun play(track: RemoteTrack) {
        _state.update { it.copy(nowPlayingTrack = track) }
        playback.playRemoteTrack(track, _state.value.tracks)
    }
    fun togglePlayback() = playback.togglePlayPause()
    fun next() = playback.next()
}
