package dev.noloquideus.nothingplayer.ui.radio

import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.radio.RadioBrowserRepository
import dev.noloquideus.nothingplayer.radio.RadioFavoritesRepository
import dev.noloquideus.nothingplayer.radio.RadioStation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RadioTab { FOR_YOU, POPULAR, COUNTRIES, GENRES }

data class RadioUiState(
    val tab: RadioTab = RadioTab.FOR_YOU,
    val query: String = "",
    val country: String? = null,
    val genre: String? = null,
    val featured: List<RadioStation> = emptyList(),
    val stations: List<RadioStation> = emptyList(),
    val favorites: List<RadioStation> = emptyList(),
    val loading: Boolean = false,
    val resolvingStation: String? = null,
    val activeStation: String? = null,
    val playing: Boolean = false,
    val error: String? = null,
)

class RadioViewModel(
    private val repository: RadioBrowserRepository,
    private val favoritesRepository: RadioFavoritesRepository,
    private val playback: PlaybackConnection,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow(RadioUiState())
    val uiState: StateFlow<RadioUiState> = _uiState.asStateFlow()
    private var requestJob: Job? = null
    private var loaded = false

    init {
        scope.launch {
            favoritesRepository.favorites.collect { favorites ->
                _uiState.update { it.copy(favorites = favorites) }
            }
        }
        scope.launch {
            playback.state.collect { playbackState ->
                val mediaId = playbackState.currentMediaId?.takeIf { it.startsWith(RADIO_PREFIX) }
                _uiState.update {
                    it.copy(
                        activeStation = mediaId?.removePrefix(RADIO_PREFIX),
                        playing = mediaId != null && playbackState.isPlaying,
                    )
                }
            }
        }
    }

    fun load() {
        if (loaded) return
        loaded = true
        loadStations(featured = true)
    }

    fun setQuery(value: String) {
        _uiState.update { it.copy(query = value, error = null) }
        requestJob?.cancel()
        requestJob = scope.launch {
            delay(350)
            _uiState.update { it.copy(loading = true, error = null) }
            fetchStations(featured = value.isBlank() && _uiState.value.country == null && _uiState.value.genre == null)
        }
    }

    fun selectTab(tab: RadioTab) {
        _uiState.update { it.copy(tab = tab, error = null) }
        when (tab) {
            RadioTab.FOR_YOU, RadioTab.POPULAR -> loadStations(featured = true)
            RadioTab.COUNTRIES, RadioTab.GENRES -> Unit
        }
    }

    fun selectCountry(country: String?) {
        _uiState.update { it.copy(country = country, genre = null, tab = RadioTab.COUNTRIES, error = null) }
        loadStations()
    }

    fun selectGenre(genre: String?) {
        _uiState.update { it.copy(genre = genre, country = null, tab = RadioTab.GENRES, error = null) }
        loadStations()
    }

    fun toggleFavorite(station: RadioStation) {
        scope.launch { favoritesRepository.toggle(station) }
    }

    fun play(station: RadioStation) {
        scope.launch {
            _uiState.update { it.copy(resolvingStation = station.stationUuid, error = null) }
            repository.resolveStream(station)
                .onSuccess { url -> playback.playRadio(station, url) }
                .onFailure { error -> _uiState.update { it.copy(error = error.message ?: "Unable to play this station") } }
            _uiState.update { it.copy(resolvingStation = null) }
        }
    }

    fun togglePlayPause() = playback.togglePlayPause()

    fun clearError() = _uiState.update { it.copy(error = null) }

    private fun loadStations(featured: Boolean = false) {
        requestJob?.cancel()
        requestJob = scope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            fetchStations(featured)
        }
    }

    private suspend fun fetchStations(featured: Boolean) {
        val state = _uiState.value
        val result = if (featured) repository.featured() else repository.search(
            name = state.query,
            country = state.country,
            tag = state.genre,
        )
        result
            .onSuccess { stations ->
                _uiState.update {
                    it.copy(
                        featured = if (featured) stations else it.featured,
                        stations = stations,
                        loading = false,
                        error = null,
                    )
                }
            }
            .onFailure { error ->
                if (error is CancellationException) throw error
                _uiState.update { it.copy(loading = false, error = error.message ?: "Radio Browser is unavailable") }
            }
    }

    private companion object {
        const val RADIO_PREFIX = "radio:"
    }
}
