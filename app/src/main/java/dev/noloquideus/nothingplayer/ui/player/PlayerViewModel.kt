package dev.noloquideus.nothingplayer.ui.player

import android.content.Context
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.data.AlbumRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import kotlin.math.abs
import dev.noloquideus.nothingplayer.lyrics.LyricDownLyricsRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsSource
import dev.noloquideus.nothingplayer.lyrics.LyricsSourceSettings
import dev.noloquideus.nothingplayer.lyrics.LyricsKind
import dev.noloquideus.nothingplayer.lyrics.LyricsLookupRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsLookup
import dev.noloquideus.nothingplayer.lyrics.LyricsMatch
import dev.noloquideus.nothingplayer.lyrics.LrcParser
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
import kotlinx.coroutines.flow.first
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.settings.trNow

class PlayerViewModel(
    private val trackRepository: TrackRepository,
    albumRepository: AlbumRepository,
    private val playback: PlaybackConnection,
    private val scope: CoroutineScope,
    context: Context,
    private val lyricsProviders: LyricsLookup,
) {
    private val audioDnaRepository = AudioDnaRepository(context)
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
    private val _lyricsMatches = MutableStateFlow<List<LyricsMatch>>(emptyList())
    val lyricsMatches = _lyricsMatches.asStateFlow()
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
    val currentTrack: StateFlow<Track?> = combine(trackRepository.tracks, albumRepository.memberships, playback.state, playback.activeAlbumId) { tracks, members, state, albumId ->
        tracks.firstOrNull { it.uri == state.currentMediaId }?.let { track ->
            members.firstOrNull { it.albumId == albumId && it.trackUri == track.uri }?.applyTo(track) ?: track
        }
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
                    _whisperDownload.value = WhisperModelDownloadState(model, error = info.outputData.getString(dev.noloquideus.nothingplayer.lyrics.WhisperModelDownloadWorker.KEY_ERROR) ?: trNow("Model download failed"))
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
                _lyricsError.value = trNow("Download the Whisper.cpp model below first")
                return
            }
        }
        if (method == LrcGenerationMethod.GROQ && !_groqKeyConfigured.value) {
            _lyricsError.value = trNow("Add your Groq API key to generate synced lyrics")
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
                    _lyricsError.value = info.outputData.getString(dev.noloquideus.nothingplayer.lyrics.GenerateLyricsWorker.KEY_ERROR) ?: trNow("Lyrics generation failed")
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
    fun setCrossfadePreset(preset: dev.noloquideus.nothingplayer.playback.CrossfadePreset) = playback.setCrossfadePreset(preset)
    fun selectLyricsSource(source: LyricsSource) {
        lyricsSourceSettings.select(source)
        _lyricsSource.value = source
    }
    fun searchLyrics(track: Track?, kind: LyricsKind, source: LyricsSource = _lyricsSource.value, title: String = track?.title.orEmpty(), artist: String = track?.artist.orEmpty()) {
        if (track == null || _lyricsLoading.value) return
        scope.launch {
            _lyricsLoading.value = true
            _lyricsError.value = null
            _lyricsMatches.value = emptyList()
            runCatching { lyricsProviders.searchReport(title.trim(), artist.trim(), kind, listOf(source), track.durationMs) }
                .onSuccess { report ->
                    if (currentTrack.value?.uri != track.uri) return@onSuccess
                    _lyricsMatches.value = report.matches
                    val counts = report.counts.entries.joinToString { "${it.key.title}: ${it.value}" }
                    val unavailable = report.failedSources.takeIf { it.isNotEmpty() }?.joinToString { it.title }
                    _lyricsError.value = when {
                        unavailable != null -> "Unavailable: $unavailable. $counts"
                        report.matches.isEmpty() -> "No matching lyrics. $counts"
                        else -> null
                    }
                }
                .onFailure { _lyricsError.value = it.message ?: trNow("Lyrics search failed") }
            _lyricsLoading.value = false
        }
    }
    fun applyLyricsMatch(track: Track?, kind: LyricsKind, match: LyricsMatch) {
        if (track == null) return
        scope.launch {
            trackRepository.updateFoundLyrics(track.uri, kind, match)
            _lyricsMatches.value = emptyList()
            _lyricsError.value = null
        }
    }
    fun clearLyricsMatches() { _lyricsMatches.value = emptyList() }
    fun setLyricsSourceOrder(order: List<LyricsSource>) {
        lyricsSourceSettings.setOrder(order)
        _lyricsSourceOrder.value = order
    }
    fun previous() = playback.previous()
    fun next() = playback.next()
    fun cycleRepeatMode() = playback.cycleRepeatMode()
    fun toggleShuffle() = playback.toggleShuffle()
    fun startRandomQueue() {
        scope.launch {
            val queue = trackRepository.tracks.first().filter(Track::isAvailable).shuffled()
            queue.firstOrNull()?.let { playback.playOrderedQueue(it, queue) }
        }
    }
    fun startOriginalQueue() {
        scope.launch {
            val queue = trackRepository.tracks.first().filter(Track::isAvailable).sortedBy { it.sortOrder }
            queue.firstOrNull()?.let { playback.playOrderedQueue(it, queue) }
        }
    }
    fun startDiscoveryQueue() {
        scope.launch {
            val discoveryQueue = trackRepository.tracks.first()
                .filter(Track::isAvailable)
                .sortedWith(
                    compareBy<Track> { it.playCount }
                        .thenBy { it.lastPlayedAt ?: Long.MIN_VALUE }
                        .thenBy { it.sortOrder },
                )
            discoveryQueue.firstOrNull()?.let { playback.playOrderedQueue(it, discoveryQueue) }
        }
    }
    fun startDnaQueue() {
        scope.launch {
            val tracks = trackRepository.tracks.first()
            val seedTrack = currentTrack.value ?: return@launch
            val profiles = audioDnaRepository.allProfiles.first()
            val seed = profiles.firstOrNull { it.trackUri == seedTrack.uri && it.sourceHash == AudioDnaRepository.sourceHash(seedTrack) }
                ?: return@launch
            val queue = AudioDnaRepository.queueByDna(seed, tracks, profiles)
            if (queue.size > 1) playback.playOrderedQueue(queue.first(), queue)
        }
    }
    fun startHarmonyQueue() {
        scope.launch {
            val tracks = trackRepository.tracks.first()
            val seedTrack = currentTrack.value ?: return@launch
            val profiles = audioDnaRepository.allProfiles.first()
            val seed = profiles.firstOrNull { it.trackUri == seedTrack.uri && it.sourceHash == AudioDnaRepository.sourceHash(seedTrack) }
                ?: return@launch
            val queue = AudioDnaRepository.queueByHarmony(seed, tracks, profiles)
            if (queue.size > 1) playback.playOrderedQueue(queue.first(), queue)
        }
    }
    fun startCustomDnaQueue(target: List<Int>, targetBpm: Int?) {
        scope.launch {
            val tracks = trackRepository.tracks.first().filter(Track::isAvailable)
            val profiles = audioDnaRepository.allProfiles.first().associateBy { it.trackUri }
            if (target.size < 6) return@launch
            val queue = tracks.mapNotNull { track ->
                val profile = profiles[track.uri] ?: return@mapNotNull null
                val traitDistance = listOf(profile.energy, profile.bass, profile.brightness, profile.atmospheric, profile.dynamic, profile.rhythmic)
                    .zip(target.take(6)).sumOf { (actual, desired) -> abs(actual - desired).toDouble() } / 6.0
                val bpmDistance = if (targetBpm == null || profile.bpm <= 0) 0.0 else abs(profile.bpm - targetBpm).toDouble() / 2.0
                track to (traitDistance + bpmDistance)
            }.sortedBy { it.second }.take(CUSTOM_QUEUE_LIMIT).map { it.first }
            queue.firstOrNull()?.let { playback.playOrderedQueue(it, queue) }
        }
    }
    fun fetchLyricsIfMissing(track: Track?) {
        if (track == null) return
        if (track.lyrics.isNotBlank() && track.lyricsLrc.isNotBlank()) {
            _lyricsLoading.value = false
            _lyricsError.value = null
            return
        }
        if (_lyricsLoading.value) return
        scope.launch {
            _lyricsLoading.value = true
            _lyricsError.value = null
            runCatching {
                val synced = if (track.lyricsLrc.isBlank()) lyricsProviders.first(track.title, track.artist, LyricsKind.SYNCED, track.durationMs) else null
                val plain = if (track.lyrics.isBlank()) lyricsProviders.first(track.title, track.artist, LyricsKind.PLAIN, track.durationMs) else null
                val fallbackLrc = if (track.lyricsLrc.isBlank() && synced == null && LyricDownLyricsRepository.isKizaru99Problems(track.artist, track.title))
                    runCatching { lyricDownRepository.fetchKizaru99Problems() }.getOrNull().orEmpty() else ""
                val lrc = synced?.lrc.orEmpty().ifBlank { fallbackLrc }
                val text = plain?.plain.orEmpty().ifBlank { synced?.plain.orEmpty() }.ifBlank {
                    LrcParser.parse(fallbackLrc).joinToString("\n") { it.text }
                }
                if (lrc.isBlank() && text.isBlank()) error(trNow("Lyrics not found"))
                LyricsMatch(track.title, track.artist, synced?.source ?: plain?.source ?: LyricsSource.AUTO, text, lrc)
            }
                .onSuccess { trackRepository.fillMissingLyrics(track.uri, it) }
                .onFailure { _lyricsError.value = it.message ?: trNow("Lyrics unavailable") }
            _lyricsLoading.value = false
        }
    }

    private companion object {
        const val CUSTOM_QUEUE_LIMIT = 250
    }
}
