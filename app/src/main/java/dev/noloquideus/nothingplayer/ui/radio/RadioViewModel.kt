package dev.noloquideus.nothingplayer.ui.radio

import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.radio.RadioFavoritesRepository
import dev.noloquideus.nothingplayer.radio.RadioStation
import dev.noloquideus.nothingplayer.radio.RadioSource
import dev.noloquideus.nothingplayer.radio.RadioSourcesRepository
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

enum class RadioTab { FOR_YOU, POPULAR, COUNTRIES, GENRES }
enum class RadioQuality { AUTO, HIGH, LOW }

data class RadioUiState(
    val source: RadioSource = RadioSource.RADIO_BROWSER,
    val tab: RadioTab = RadioTab.FOR_YOU,
    val query: String = "",
    val country: String? = null,
    val genre: String? = null,
    val featured: List<RadioStation> = emptyList(),
    val stations: List<RadioStation> = emptyList(),
    val recommendations: List<RadioStation> = emptyList(),
    val favorites: List<RadioStation> = emptyList(),
    val loading: Boolean = false,
    val resolvingStation: String? = null,
    val activeStation: String? = null,
    val playing: Boolean = false,
    val radioReconnecting: Boolean = false,
    val error: String? = null,
)

class RadioViewModel(
    private val repository: RadioSourcesRepository,
    private val favoritesRepository: RadioFavoritesRepository,
    private val playback: PlaybackConnection,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow(RadioUiState())
    val uiState: StateFlow<RadioUiState> = _uiState.asStateFlow()
    private var requestJob: Job? = null
    private var recommendationJob: Job? = null
    private var recommendationKey: String? = null
    private var loaded = false

    init {
        scope.launch {
            favoritesRepository.favorites.collect { favorites ->
                _uiState.update { it.copy(favorites = favorites) }
                val key = favorites.take(3).joinToString("|") { "${it.stationUuid}:${it.country}:${it.cleanTags.firstOrNull()}" }
                if (key != recommendationKey) {
                    recommendationKey = key
                    recommendationJob?.cancel()
                    recommendationJob = scope.launch { loadRecommendations(favorites) }
                }
            }
        }
        scope.launch {
            playback.state.collect { playbackState ->
                val mediaId = playbackState.currentMediaId?.takeIf { it.startsWith(RADIO_PREFIX) }
                _uiState.update {
                    it.copy(
                        activeStation = mediaId?.removePrefix(RADIO_PREFIX),
                        playing = mediaId != null && playbackState.isPlaying,
                        radioReconnecting = mediaId != null && playbackState.radioReconnecting,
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

    fun selectSource(source: RadioSource) {
        if (_uiState.value.source == source) return
        _uiState.update {
            it.copy(
                source = source,
                featured = emptyList(),
                stations = emptyList(),
                recommendations = emptyList(),
                error = null,
            )
        }
        loadStations(featured = true)
    }

    fun setQuery(value: String) {
        _uiState.update {
            it.copy(
                query = value,
                featured = emptyList(),
                stations = emptyList(),
                error = null,
            )
        }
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
        _uiState.update {
            it.copy(
                country = country,
                genre = null,
                tab = RadioTab.COUNTRIES,
                featured = emptyList(),
                stations = emptyList(),
                error = null,
            )
        }
        loadStations()
    }

    fun selectGenre(genre: String?) {
        _uiState.update {
            it.copy(
                genre = genre,
                country = null,
                tab = RadioTab.GENRES,
                featured = emptyList(),
                stations = emptyList(),
                error = null,
            )
        }
        loadStations()
    }

    fun toggleFavorite(station: RadioStation) {
        scope.launch { favoritesRepository.toggle(station) }
    }

    fun play(station: RadioStation, quality: RadioQuality = RadioQuality.AUTO) {
        scope.launch {
            val selected = selectQuality(station, quality)
            _uiState.update { it.copy(resolvingStation = selected.stationUuid, error = null) }
            repository.resolveStream(selected)
                .onSuccess { url -> playback.playRadio(selected, url) }
                .onFailure { error -> _uiState.update { it.copy(error = error.message ?: trNow("Unable to play this station")) } }
            _uiState.update { it.copy(resolvingStation = null) }
        }
    }

    fun playRandom() {
        val candidates = (_uiState.value.stations + _uiState.value.featured + _uiState.value.recommendations)
            .distinctBy { it.stationUuid }
        candidates.randomOrNull()?.let(::play)
    }

    fun addCustomStation(name: String, url: String, country: String?, frequency: String?) {
        val normalizedUrl = url.trim()
        if (!normalizedUrl.startsWith("http://") && !normalizedUrl.startsWith("https://")) {
            _uiState.update { it.copy(error = trNow("Stream URL must start with http:// or https://")) }
            return
        }
        val station = RadioStation.custom(name, normalizedUrl, country, frequency)
        scope.launch {
            favoritesRepository.save(station)
            play(station)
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
        val result = when {
            featured && state.source == RadioSource.ALL -> repository.featuredAll()
            !featured && state.source == RadioSource.ALL -> repository.searchAll(
                query = state.query,
                country = state.country,
                genre = state.genre,
            )
            featured -> repository.featured(state.source)
            else -> repository.search(
                source = state.source,
                query = state.query,
                country = state.country,
                genre = state.genre,
            )
        }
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
                _uiState.update { it.copy(loading = false, error = error.message ?: trNow("Radio Browser is unavailable")) }
            }
    }

    private suspend fun loadRecommendations(favorites: List<RadioStation>) {
        val reference = favorites.firstOrNull { !it.isCustom }
        if (reference == null) {
            _uiState.update { it.copy(recommendations = emptyList()) }
            return
        }
        if (_uiState.value.source != RadioSource.RADIO_BROWSER && _uiState.value.source != RadioSource.ONLINE_RADIOS) return
        val tag = reference.cleanTags.firstOrNull()
        val result = repository.search(source = _uiState.value.source, query = "", country = reference.country, genre = tag, limit = 20)
        result.onSuccess { stations ->
            _uiState.update { it.copy(recommendations = stations.filterNot { station -> station.stationUuid == reference.stationUuid }) }
        }
    }

    private suspend fun selectQuality(station: RadioStation, quality: RadioQuality): RadioStation {
        if (quality == RadioQuality.AUTO) return station
        val candidates = repository.variants(station).getOrDefault(listOf(station))
        return when (quality) {
            RadioQuality.HIGH -> candidates.maxByOrNull { it.bitrate ?: 0 } ?: station
            RadioQuality.LOW -> candidates.minByOrNull { it.bitrate ?: Int.MAX_VALUE } ?: station
            RadioQuality.AUTO -> station
        }
    }

    private companion object {
        const val RADIO_PREFIX = "radio:"
    }
}
