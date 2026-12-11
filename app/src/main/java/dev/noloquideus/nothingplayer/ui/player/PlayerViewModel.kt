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
import dev.noloquideus.nothingplayer.lyrics.WhisperModel
import dev.noloquideus.nothingplayer.lyrics.WhisperModelCoordinator
import dev.noloquideus.nothingplayer.lyrics.WhisperModelDownloadState
import dev.noloquideus.nothingplayer.lyrics.WhisperModelStore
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
import kotlinx.coroutines.Job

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
    private val whisperModelStore = WhisperModelStore(context)
    private val whisperModelGeneration = WhisperModelCoordinator(context)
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
    private val _whisperModel = MutableStateFlow(whisperModelStore.selected())
    val whisperModel = _whisperModel.asStateFlow()
    private val _whisperModelInstalled = MutableStateFlow(whisperModelStore.isInstalled(_whisperModel.value))
    val whisperModelInstalled = _whisperModelInstalled.asStateFlow()
    private val _whisperDownload = MutableStateFlow(WhisperModelDownloadState(_whisperModel.value))
    val whisperDownload = _whisperDownload.asStateFlow()
    private var whisperDownloadJob: Job? = null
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
    fun selectWhisperModel(model: WhisperModel) {
        val previousModel = _whisperModel.value
        if (previousModel != model && _whisperDownload.value.running) {
            whisperModelGeneration.cancel(previousModel)
            whisperDownloadJob?.cancel()
        }
        whisperModelStore.select(model)
        _whisperModel.value = model
        _whisperModelInstalled.value = whisperModelStore.isInstalled(model)
        _whisperDownload.value = WhisperModelDownloadState(model)
    }
    fun downloadWhisperModel() {
        val model = _whisperModel.value
        if (whisperModelStore.isInstalled(model)) {
            _whisperModelInstalled.value = true
            _whisperDownload.value = WhisperModelDownloadState(model, progress = 100, downloadedBytes = whisperModelStore.installedBytes(model), totalBytes = whisperModelStore.installedBytes(model))
            return
        }
        whisperDownloadJob?.cancel()
        val id = whisperModelGeneration.enqueue(model)
        whisperDownloadJob = scope.launch {
            _whisperDownload.value = WhisperModelDownloadState(model, running = true)
            whisperModelGeneration.observe(id).collect { info ->
                val progress = WhisperModelCoordinator.progress(info)
                if (progress != null && info != null) _whisperDownload.value = progress.copy(running = !info.state.isFinished)
                if (info == null || !info.state.isFinished) return@collect
                if (info.state == androidx.work.WorkInfo.State.SUCCEEDED) {
                    _whisperModelInstalled.value = whisperModelStore.isInstalled(model)
                    _whisperDownload.value = WhisperModelDownloadState(model, progress = 100, downloadedBytes = whisperModelStore.installedBytes(model), totalBytes = whisperModelStore.installedBytes(model))
                } else {
                    _whisperDownload.value = WhisperModelDownloadState(model, error = info.outputData.getString(dev.noloquideus.nothingplayer.lyrics.WhisperModelDownloadWorker.KEY_ERROR) ?: "Model download failed")
                }
                return@collect
            }
        }
    }
    fun deleteWhisperModel() {
        val model = _whisperModel.value
        whisperDownloadJob?.cancel()
        whisperModelGeneration.cancel(model)
        whisperModelStore.delete(model)
        _whisperModelInstalled.value = false
        _whisperDownload.value = WhisperModelDownloadState(model)
    }
    fun generateLyrics(track: Track?, method: LrcGenerationMethod = _lrcGenerationMethod.value) {
        if (track == null) return
        if (method == LrcGenerationMethod.WHISPER_CPP) {
            if (!_whisperModelInstalled.value) {
                _lyricsError.value = "Сначала скачайте модель Whisper.cpp ниже"
                return
            }
        }
        if (method == LrcGenerationMethod.GROQ && !_groqKeyConfigured.value) {
            _lyricsError.value = "Add your Groq API key to generate synced lyrics"
            return
        }
        scope.launch {
            _lyricsLoading.value = true
            _lyricsError.value = null
            val id = lyricsGeneration.enqueue(track.uri, method, _whisperModel.value)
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
        if (track == null) return
        val isKizaruOverride = LyricDownLyricsRepository.isKizaru99Problems(track.artist, track.title)
        val hasSavedLyrics = track.lyrics.isNotBlank() || track.lyricsLrc.isNotBlank()
        if (!isKizaruOverride && hasSavedLyrics) {
            _lyricsLoading.value = false
            _lyricsError.value = null
            return
        }
        if (_lyricsLoading.value) return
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
