package dev.noloquideus.nothingplayer

import android.content.Context
import dev.noloquideus.nothingplayer.data.TrackRepository
import dev.noloquideus.nothingplayer.data.TrackRepositoryDependencies
import dev.noloquideus.nothingplayer.download.MusicSourceSearchRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsLookupRepository
import dev.noloquideus.nothingplayer.glyph.GlyphController
import dev.noloquideus.nothingplayer.glyph.GlyphSettingsRepository
import dev.noloquideus.nothingplayer.glyph.GlyphPresetRepository
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsRepository
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfileRepository
import dev.noloquideus.nothingplayer.data.AlbumRepository
import dev.noloquideus.nothingplayer.download.DownloadCoordinator
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.playback.PlaybackRuntime
import dev.noloquideus.nothingplayer.radio.RadioBrowserRepository
import dev.noloquideus.nothingplayer.radio.RadioCustomStationsRepository
import dev.noloquideus.nothingplayer.radio.RadioSourcesRepository
import dev.noloquideus.nothingplayer.remote.RemoteMusicRepository
import dev.noloquideus.nothingplayer.recognition.RecognitionRepository
import dev.noloquideus.nothingplayer.progress.ProgressBarSettingsRepository

/** Small manual composition root. New feature dependencies should be added here, not created in UI. */
class AppContainer(context: Context, runtime: PlaybackRuntime) {
    private val appContext = context.applicationContext
    val trackRepositoryDependencies = TrackRepositoryDependencies.create(appContext)
    val trackRepository = TrackRepository(appContext, trackRepositoryDependencies.trackDao, trackRepositoryDependencies)
    val musicSourceSearch by lazy { MusicSourceSearchRepository() }
    val lyricsLookup by lazy { LyricsLookupRepository(context = appContext) }
    val glyphDevice by lazy { GlyphController(appContext) }
    val albumRepository by lazy { AlbumRepository(appContext) }
    val downloadCoordinator by lazy { DownloadCoordinator(appContext) }
    val playback by lazy {
        PlaybackConnection(
            appContext,
            runtime,
            deviceProfileProvider = { audioDeviceProfiles.activeProfile.value },
            baseEqualizerProvider = { runtime.globalEqualizerSettings.value },
        )
    }
    val glyphSettings by lazy { GlyphSettingsRepository(appContext) }
    val glyphPresets by lazy { GlyphPresetRepository(appContext) }
    val equalizerSettings by lazy { EqualizerSettingsRepository(appContext) }
    val audioDeviceProfiles by lazy { AudioDeviceProfileRepository(appContext) }
    val radioSources by lazy { RadioSourcesRepository(RadioBrowserRepository()) }
    val radioCustomStations by lazy { RadioCustomStationsRepository(appContext) }
    val remoteMusic by lazy { RemoteMusicRepository(appContext) }
    val importedLibrary by lazy { dev.noloquideus.nothingplayer.remote.ImportedLibraryStore(appContext) }
    val importedAssets by lazy { dev.noloquideus.nothingplayer.remote.ImportedAssetStore(appContext, trackRepositoryDependencies, trackRepository) }
    val libraryImportClient by lazy { dev.noloquideus.nothingplayer.remote.LibraryImportClient() }
    val recognitionRepository by lazy { RecognitionRepository(appContext) }
    val progressBarSettings by lazy { ProgressBarSettingsRepository(appContext) }
}
