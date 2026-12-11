package dev.noloquideus.nothingplayer.ui.player

import android.content.Context
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.lyrics.GeniusLyricsRepository
import dev.noloquideus.nothingplayer.lyrics.LyricDownLyricsRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsSource
import dev.noloquideus.nothingplayer.lyrics.LyricsSourceSettings
import dev.noloquideus.nothingplayer.lyrics.LyricsGenerationCoordinator
import dev.noloquideus.nothingplayer.lyrics.LrcGenerationMethod
import dev.noloquideus.nothingplayer.lyrics.LrcGenerationSettings
import dev.noloquideus.nothingplayer.settings.ApiKeyStore
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val trackRepository: TrackRepository,
    private val playback: PlaybackConnection,
    private val scope: CoroutineScope,
    context: Context,
) {
    private val lyricsRepository = GeniusLyricsRepository()
    private val lyricDownRepository = LyricDownLyricsRepository()
    private val lyricsSourceSettings = LyricsSourceSettings(context)
    private val apiKeyStore = ApiKeyStore(context)
    private val lyricsGeneration = LyricsGenerationCoordinator(context)
    private val lrcGenerationSettings = LrcGenerationSettings(context)
    private val _lyricsSource = MutableStateFlow(lyricsSourceSettings.selected())
    val lyricsSource = _lyricsSource.asStateFlow()
    private val _lyricsSourceOrder = MutableStateFlow(lyricsSourceSettings.order())
    val lyricsSourceOrder = _lyricsSourceOrder.asStateFlow()
    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading = _lyricsLoading.asStateFlow()
    private val _lyricsError = MutableStateFlow<String?>(null)
    val lyricsError = _lyricsError.asStateFlow()
    private val _groqKeyConfigured = MutableStateFlow(apiKeyStore.get(ApiKeyStore.Provider.GROQ).isNullOrBlank().not())
    val groqKeyConfigured = _groqKeyConfigured.asStateFlow()
    private val _lrcGenerationMethod = MutableStateFlow(lrcGenerationSettings.selected())
    val lrcGenerationMethod = _lrcGenerationMethod.asStateFlow()
    val playbackState = playback.state
    val currentTrack: StateFlow<Track?> = combine(trackRepository.tracks, playback.state) { tracks, state ->
        tracks.firstOrNull { it.uri == state.currentMediaId }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    fun togglePlayPause() = playback.togglePlayPause()
    fun seekTo(positionMs: Long) = playback.seekTo(positionMs)
    fun setPlaybackSpeed(speed: Float) = playback.setPlaybackSpeed(speed)
    fun setPlaybackPitch(pitch: Float) = playback.setPlaybackPitch(pitch)
    fun resetPlaybackParameters() = playback.resetPlaybackParameters()
    fun saveGroqApiKey(value: String) {
        apiKeyStore.set(ApiKeyStore.Provider.GROQ, value)
        _groqKeyConfigured.value = apiKeyStore.get(ApiKeyStore.Provider.GROQ).isNullOrBlank().not()
    }
    fun clearGroqApiKey() {
        apiKeyStore.clear(ApiKeyStore.Provider.GROQ)
        _groqKeyConfigured.value = false
    }
    fun selectLrcGenerationMethod(method: LrcGenerationMethod) {
        lrcGenerationSettings.select(method)
        _lrcGenerationMethod.value = method
    }
    fun generateLyrics(track: Track?, method: LrcGenerationMethod = _lrcGenerationMethod.value) {
        if (track == null) return
        if (method == LrcGenerationMethod.WHISPER_CPP) {
            _lyricsError.value = "Whisper.cpp выбрано, но офлайн-модель ещё не установлена на телефоне"
            return
        }
        if (!_groqKeyConfigured.value) {
            _lyricsError.value = "Add your Groq API key to generate synced lyrics"
            return
        }
        scope.launch {
            _lyricsLoading.value = true
            _lyricsError.value = null
            val id = lyricsGeneration.enqueue(track.uri)
            lyricsGeneration.observe(id).collect { info ->
                if (info == null || !info.state.isFinished) return@collect
                if (info.state == androidx.work.WorkInfo.State.SUCCEEDED) {
                    _lyricsError.value = null
                } else {
                    _lyricsError.value = info.outputData.getString(dev.noloquideus.nothingplayer.lyrics.GenerateLyricsWorker.KEY_ERROR) ?: "Lyrics generation failed"
                }
                _lyricsLoading.value = false
                return@collect
            }
        }
    }
    fun setLoopStart() = playback.setLoopStart()
    fun setLoopEnd() = playback.setLoopEnd()
    fun clearLoop() = playback.clearLoop()
    fun setCrossfadeEnabled(enabled: Boolean) = playback.setCrossfadeEnabled(enabled)
    fun setCrossfadeDuration(seconds: Int) = playback.setCrossfadeDuration(seconds)
    fun selectLyricsSource(source: LyricsSource) {
        lyricsSourceSettings.select(source)
        _lyricsSource.value = source
    }
    fun setLyricsSourceOrder(order: List<LyricsSource>) {
        lyricsSourceSettings.setOrder(order)
        _lyricsSourceOrder.value = order
    }
    fun previous() = playback.previous()
    fun next() = playback.next()
    fun cycleRepeatMode() = playback.cycleRepeatMode()
    fun fetchLyricsIfMissing(track: Track?) {
        if (track == null || _lyricsLoading.value) return
        val isKizaruOverride = LyricDownLyricsRepository.isKizaru99Problems(track.artist, track.title)
        if (!isKizaruOverride && track.lyrics.isNotBlank()) return
        scope.launch {
            _lyricsLoading.value = true
            _lyricsError.value = null
            runCatching {
                val source = _lyricsSource.value
                if (source != LyricsSource.AUTO && source != LyricsSource.LRCLIB) {
                    error("${source.title} пока требует отдельной авторизации")
                }
                if (isKizaruOverride) {
                    lyricDownRepository.fetchKizaru99Problems()
                } else {
                    lyricsRepository.search("${track.artist} ${track.title}").firstOrNull()?.let { lyricsRepository.fetch(it) } ?: error("Lyrics not found")
                }
            }
                .onSuccess { trackRepository.updateLyrics(track.uri, it) }
                .onFailure { _lyricsError.value = it.message ?: "Lyrics unavailable" }
            _lyricsLoading.value = false
        }
    }
}
