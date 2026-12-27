package dev.noloquideus.nothingplayer

import android.app.Application
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.data.AlbumRepository
import dev.noloquideus.nothingplayer.glyph.AudioReactiveEngine
import dev.noloquideus.nothingplayer.glyph.GlyphController
import dev.noloquideus.nothingplayer.glyph.GlyphCoordinator
import dev.noloquideus.nothingplayer.glyph.GlyphSettingsRepository
import dev.noloquideus.nothingplayer.glyph.GlyphPresetRepository
import dev.noloquideus.nothingplayer.radio.RadioBrowserRepository
import dev.noloquideus.nothingplayer.radio.RadioCustomStationsRepository
import dev.noloquideus.nothingplayer.radio.RadioSourcesRepository
import dev.noloquideus.nothingplayer.remote.RemoteMusicRepository
import dev.noloquideus.nothingplayer.ui.remote.RemoteMusicViewModel
import dev.noloquideus.nothingplayer.download.DownloadCoordinator
import dev.noloquideus.nothingplayer.download.EmbeddedYtDlp
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsRepository
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfileRepository
import dev.noloquideus.nothingplayer.equalizer.applyCorrectionTo
import dev.noloquideus.nothingplayer.equalizer.ConvolutionStudio
import dev.noloquideus.nothingplayer.equalizer.withStudioImpulse
import dev.noloquideus.nothingplayer.model.personalSettings
import dev.noloquideus.nothingplayer.playback.PlaybackService
import dev.noloquideus.nothingplayer.playback.PlaybackRuntime
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.library.LibraryViewModel
import dev.noloquideus.nothingplayer.ui.library.AlbumViewModel
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.radio.RadioViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import dev.noloquideus.nothingplayer.data.storageMessage
import dev.noloquideus.nothingplayer.update.AppUpdateController
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository

class NothingPlayerApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var container: AppContainer
    val playbackRuntime = PlaybackRuntime()
    val recognitionRepository get() = container.recognitionRepository
    var activityVisible: Boolean = false
    private var startedActivityCount = 0


    fun markActivityStarted() {
        startedActivityCount += 1
        activityVisible = true
    }


    fun markActivityStopped(): Boolean {
        startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
        if (startedActivityCount > 0) return false
        activityVisible = false
        return true
    }

    lateinit var trackRepository: TrackRepository
        private set
    lateinit var albumRepository: AlbumRepository
        private set
    lateinit var albumViewModel: AlbumViewModel
        private set
    lateinit var playback: PlaybackConnection
        private set
    lateinit var glyphSettings: GlyphSettingsRepository
        private set
    lateinit var glyphPresets: GlyphPresetRepository
        private set
    lateinit var glyphCoordinator: GlyphCoordinator
        private set
    lateinit var downloadCoordinator: DownloadCoordinator
        private set
    lateinit var libraryViewModel: LibraryViewModel
        private set
    lateinit var playerViewModel: PlayerViewModel
        private set
    lateinit var glyphViewModel: GlyphViewModel
        private set
    lateinit var equalizerSettings: EqualizerSettingsRepository
        private set
    lateinit var audioDeviceProfiles: AudioDeviceProfileRepository
        private set
    lateinit var equalizerViewModel: EqualizerViewModel
        private set
    lateinit var radioViewModel: RadioViewModel
        private set
    lateinit var remoteMusicViewModel: RemoteMusicViewModel
        private set
    lateinit var progressBarSettings: ProgressBarSettingsRepository
        private set
    lateinit var audioDnaRepository: AudioDnaRepository
        private set

    override fun onCreate() {
        super.onCreate()
        dev.noloquideus.nothingplayer.settings.AppLanguageStore.load(this)
        dev.noloquideus.nothingplayer.settings.UiText.load(this)
        container = AppContainer(this, playbackRuntime)
        applicationScope.launch { ConvolutionStudio.initialize(this@NothingPlayerApplication) }
        trackRepository = container.trackRepository
        albumRepository = container.albumRepository
        downloadCoordinator = container.downloadCoordinator
        playback = container.playback
        glyphSettings = container.glyphSettings
        glyphPresets = container.glyphPresets
        equalizerSettings = container.equalizerSettings
        audioDeviceProfiles = container.audioDeviceProfiles
        equalizerViewModel = EqualizerViewModel(equalizerSettings, playbackRuntime.signalMetrics, playbackRuntime.inputSignalMetrics, playbackRuntime.isPlaying, playbackRuntime.equalizerSettings, applicationScope)
        radioViewModel = RadioViewModel(
            repository = container.radioSources,
            customStationsRepository = container.radioCustomStations,
            playback = playback,
            scope = applicationScope,
        )
        remoteMusicViewModel = RemoteMusicViewModel(container.remoteMusic, container.importedLibrary, container.libraryImportClient, playback, applicationScope, container.importedAssets, container.downloadCoordinator)
        progressBarSettings = container.progressBarSettings
        audioDnaRepository = AudioDnaRepository(this)
        glyphCoordinator = GlyphCoordinator(
            context = this,
            scope = applicationScope,
            audioSessionId = playback.audioSessionId,
            isPlaying = playback.serviceIsPlaying,
            settingsRepository = glyphSettings,
            customPresets = glyphPresets.presets,
            engine = AudioReactiveEngine(),
            controller = container.glyphDevice,
        )
        libraryViewModel = LibraryViewModel(trackRepository, playback, downloadCoordinator, applicationScope, glyphPresets, equalizerSettings,
            container.musicSourceSearch, getSharedPreferences("library_scroll_positions", MODE_PRIVATE))
        albumViewModel = AlbumViewModel(albumRepository, trackRepository, playback, applicationScope, AudioDnaRepository(this))
        playerViewModel = PlayerViewModel(trackRepository, albumRepository, playback, applicationScope, this, container.lyricsLookup)
        glyphViewModel = GlyphViewModel(glyphSettings, glyphPresets, glyphCoordinator, applicationScope)

        applicationScope.launch {
            val recovery = runCatching { trackRepository.recoverStorageMove() }
            recovery.exceptionOrNull()?.message?.let { libraryViewModel.showMessage(storageMessage(it)) }
            if (trackRepository.storageMovePending()) return@launch
            runCatching { trackRepository.reconcileStorage() }
            val taskSignals = audioDnaRepository.analysisTasks
                .map { tasks -> tasks.map { it.trackUri to it.taskStatus() } }
                .distinctUntilChanged()
            combine(trackRepository.tracks, taskSignals) { tracks, _ -> tracks }
                .collect { tracks -> runCatching { audioDnaRepository.scheduleAutomatic(tracks) } }
        }
        AppUpdateController.start(this)
        applicationScope.launch { trackRepository.refreshArtistLinks() }
        applicationScope.launch {
            var timeline = dev.noloquideus.nothingplayer.data.ListeningTimelineTracker()
            var generation = trackRepository.listeningGeneration
            playback.state.collect { state ->
                if (generation != trackRepository.listeningGeneration) {
                    timeline = dev.noloquideus.nothingplayer.data.ListeningTimelineTracker()
                    generation = trackRepository.listeningGeneration
                }
                val id = state.currentMediaId?.takeUnless { it.startsWith("radio:") || it.startsWith("remote:") }
                val update = timeline.observe(dev.noloquideus.nothingplayer.data.ListeningObservation(
                    trackUri = id,
                    isPlaying = state.isPlaying,
                    monotonicMs = android.os.SystemClock.elapsedRealtime(),
                    wallMs = System.currentTimeMillis(),
                    zone = java.time.ZoneId.systemDefault(),
                ))
                try {
                    if (update.time.isNotEmpty() || update.start != null) trackRepository.saveListeningUpdate(update, generation)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // A storage failure should not stop future listening observations.
                    android.util.Log.w("ListeningStats", "Could not save listening history", error)
                }
            }
        }
        // Wait for Room's first snapshot before deciding whether a restored album still exists.
        val albumRows = albumRepository.memberships
        val albumList = albumRepository.albums
        val queueTracks = trackRepository.tracks.distinctUntilChangedBy { tracks ->
            tracks.map { track -> listOf(
                track.uri, track.title, track.artist, track.artwork?.contentHashCode(), track.isAvailable,
                track.localFilePath, track.sortOrder, track.glyphMode, track.glyphIntensity,
                track.glyphCustomPresetId, track.eqEnabled, track.eqPreset, track.eqGains,
                track.crossfadeEnabled, track.crossfadeDurationMs,
            ) }
        }
        combine(queueTracks, albumRows, albumList, playback.controller, playback.activeAlbumId) { tracks, members, albums, controller, albumId ->
            QueueSnapshot(tracks, members, albums, controller != null, albumId)
        }.collectIn(applicationScope) { snapshot ->
            if (snapshot.connected) {
                val albumId = snapshot.albumId
                when {
                    albumId == null -> playback.setQueue(snapshot.tracks)
                    snapshot.albums.none { it.id == albumId } -> playback.setQueue(snapshot.tracks, force = true, albumId = null)
                    else -> playback.setQueue(
                        snapshot.members.asSequence().filter { it.albumId == albumId }.sortedBy { it.sortOrder }
                            .mapNotNull { member -> snapshot.tracks.firstOrNull { it.uri == member.trackUri }?.let(member::applyTo) }.toList(),
                        albumId = albumId,
                        catalog = snapshot.tracks,
                    )
                }
            }
        }
        val effectiveTrack = combine(trackRepository.tracks, albumRows, playback.state, playback.activeAlbumId) { tracks, members, state, albumId ->
            tracks.firstOrNull { it.uri == state.currentMediaId }?.let { track ->
                members.firstOrNull { it.albumId == albumId && it.trackUri == track.uri }?.applyTo(track) ?: track
            }
        }
        effectiveTrack
            .distinctUntilChangedBy { track ->
                track?.let { listOf(it.uri, it.glyphMode, it.glyphIntensity, it.glyphCustomPresetId) }
            }
            .collectIn(applicationScope) { track ->
                glyphCoordinator.setTrackOverride(track?.glyphMode, track?.glyphIntensity, track?.glyphCustomPresetId)
                if (track != null) glyphCoordinator.triggerTrackEvent()
            }
        combine(effectiveTrack, equalizerSettings.settings, audioDeviceProfiles.activeProfile, ConvolutionStudio.state) { track, global, device, convolution ->
            val base = track?.personalSettings()?.equalizer ?: global
            playbackRuntime.setGlobalEqualizer(global)
            playbackRuntime.setBaseEqualizer(base)
            (device?.applyCorrectionTo(base) ?: base).withStudioImpulse(convolution.impulse)
        }.distinctUntilChangedBy { it }
            .collectIn(applicationScope, playbackRuntime::applyEqualizer)
        dev.noloquideus.nothingplayer.widget.DspQuickWidgetProvider.observe(this, applicationScope)
    }

    private data class QueueSnapshot(
        val tracks: List<dev.noloquideus.nothingplayer.model.Track>,
        val members: List<dev.noloquideus.nothingplayer.data.AlbumTrackEntity>,
        val albums: List<dev.noloquideus.nothingplayer.data.AlbumEntity>,
        val connected: Boolean,
        val albumId: Long?,
    )

    fun refreshLibrary() {
        applicationScope.launch { trackRepository.refreshAvailability() }
    }

}

private fun <T> kotlinx.coroutines.flow.Flow<T>.collectIn(
    scope: CoroutineScope,
    collector: suspend (T) -> Unit,
) = scope.launch { collect(collector) }
