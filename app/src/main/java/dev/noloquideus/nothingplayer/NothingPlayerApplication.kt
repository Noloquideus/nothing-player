package dev.noloquideus.nothingplayer

import android.app.Application
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.glyph.AudioReactiveEngine
import dev.noloquideus.nothingplayer.glyph.GlyphController
import dev.noloquideus.nothingplayer.glyph.GlyphCoordinator
import dev.noloquideus.nothingplayer.glyph.GlyphSettingsRepository
import dev.noloquideus.nothingplayer.glyph.GlyphPresetRepository
import dev.noloquideus.nothingplayer.radio.RadioBrowserRepository
import dev.noloquideus.nothingplayer.radio.RadioFavoritesRepository
import dev.noloquideus.nothingplayer.radio.RadioSourcesRepository
import dev.noloquideus.nothingplayer.download.DownloadCoordinator
import dev.noloquideus.nothingplayer.download.EmbeddedYtDlp
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsRepository
import dev.noloquideus.nothingplayer.ui.glyph.GlyphViewModel
import dev.noloquideus.nothingplayer.ui.library.LibraryViewModel
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.equalizer.EqualizerViewModel
import dev.noloquideus.nothingplayer.ui.radio.RadioViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch

class NothingPlayerApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var trackRepository: TrackRepository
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
    lateinit var equalizerViewModel: EqualizerViewModel
        private set
    lateinit var radioViewModel: RadioViewModel
        private set

    override fun onCreate() {
        super.onCreate()
        trackRepository = TrackRepository(this)
        downloadCoordinator = DownloadCoordinator(this)
        applicationScope.launch(Dispatchers.IO) { EmbeddedYtDlp.initialize(this@NothingPlayerApplication) }
        playback = PlaybackConnection(this)
        glyphSettings = GlyphSettingsRepository(this)
        glyphPresets = GlyphPresetRepository(this)
        equalizerSettings = EqualizerSettingsRepository(this)
        equalizerViewModel = EqualizerViewModel(equalizerSettings, applicationScope)
        radioViewModel = RadioViewModel(
            repository = RadioSourcesRepository(RadioBrowserRepository()),
            favoritesRepository = RadioFavoritesRepository(this),
            playback = playback,
            scope = applicationScope,
        )
        glyphCoordinator = GlyphCoordinator(
            context = this,
            scope = applicationScope,
            audioSessionId = playback.audioSessionId,
            isPlaying = playback.serviceIsPlaying,
            settingsRepository = glyphSettings,
            customPresets = glyphPresets.presets,
            engine = AudioReactiveEngine(),
            controller = GlyphController(this),
        )
        libraryViewModel = LibraryViewModel(trackRepository, playback, downloadCoordinator, applicationScope)
        playerViewModel = PlayerViewModel(trackRepository, playback, applicationScope, this)
        glyphViewModel = GlyphViewModel(glyphSettings, glyphPresets, glyphCoordinator, applicationScope)

        applicationScope.launch { trackRepository.refreshAvailability() }
        applicationScope.launch { trackRepository.refreshArtistLinks() }
        combine(trackRepository.tracks, playback.controller) { tracks, controller -> tracks to controller }
            .collectIn(applicationScope) { (tracks, controller) ->
                if (controller != null) playback.setQueue(tracks)
            }
        combine(trackRepository.tracks, playback.state) { tracks, state -> tracks.firstOrNull { it.uri == state.currentMediaId } }
            .distinctUntilChangedBy { track ->
                track?.let { listOf(it.uri, it.glyphMode, it.glyphIntensity, it.glyphEnabled) }
            }
            .collectIn(applicationScope) { track ->
                glyphCoordinator.setTrackOverride(track?.glyphMode, track?.glyphIntensity, track?.glyphEnabled)
                if (track != null) glyphCoordinator.triggerTrackEvent()
            }
    }

    fun refreshLibrary() {
        applicationScope.launch { trackRepository.refreshAvailability() }
    }
}

private fun <T> kotlinx.coroutines.flow.Flow<T>.collectIn(
    scope: CoroutineScope,
    collector: suspend (T) -> Unit,
) = scope.launch { collect(collector) }
