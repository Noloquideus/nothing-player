package dev.noloquideus.nothingplayer.playback

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.LibraryResult
import com.google.common.util.concurrent.Futures
import androidx.media3.common.MediaItem
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.equalizer.EqualizerController
import dev.noloquideus.nothingplayer.equalizer.ParametricEqAudioProcessor
import dev.noloquideus.nothingplayer.equalizer.NativeRealtimeAudioProcessor
import dev.noloquideus.nothingplayer.equalizer.NativeRealtimeDspRouter
import dev.noloquideus.nothingplayer.equalizer.DspPerformanceMonitor
import dev.noloquideus.nothingplayer.equalizer.PcmOwnerCoordinator
import dev.noloquideus.nothingplayer.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class PlaybackService : MediaLibraryService() {
    private lateinit var player: ExoPlayer
    private var mediaSession: MediaLibraryService.MediaLibrarySession? = null
    private val equalizer = EqualizerController()
    private val smartGainProcessor = SmartGainAudioProcessor()
    private val smartGainSafety = SmartGainSafetyController()
    @Volatile private var gainMediaId: String? = null
    @Volatile private var gainProtectedConfiguration: dev.noloquideus.nothingplayer.equalizer.EqualizerSettings? = null
    private fun localGainTrack(id: String?) = id != null && !id.startsWith("radio:") && !id.startsWith("remote:")
    private lateinit var pureAudio: PureAudioController
    private val parametricEq = ParametricEqAudioProcessor()
    private val nativeRouter = NativeRealtimeDspRouter()
    private val nativeDsp = NativeRealtimeAudioProcessor(nativeRouter)
    private val runtime get() = (application as NothingPlayerApplication).playbackRuntime
    private lateinit var audioManager: AudioManager
    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = reapplyAudioEffects()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = reapplyAudioEffects()
    }
    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var widgetJob: Job? = null
    private var errorMediaId: String? = null
    private var errorAttempts = 0
    private lateinit var playbackPreferences: dev.noloquideus.nothingplayer.settings.PlaybackPreferences
    private val playbackPreferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == dev.noloquideus.nothingplayer.settings.PlaybackPreferences.PAUSE_ON_DISCONNECT && ::player.isInitialized) {
            player.setHandleAudioBecomingNoisy(playbackPreferences.pauseOnDisconnect())
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        pureAudio = PureAudioController(this, runtime)
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)
        playbackPreferences = dev.noloquideus.nothingplayer.settings.PlaybackPreferences(this)
        playbackPreferences.register(playbackPreferenceListener)
        smartGainProcessor.gainProvider = { rate ->
            val id = gainMediaId
            if (!localGainTrack(id)) SmartGainCommand.OFF else smartGainSafety.command(
                runtime.smartGainForMediaId(id), runtime.smartGainSettings, runtime.equalizerSettings.value,
                nativeRouter.gainConfiguration(), rate, PureAudioState.isBypassed,
            )
        }
        smartGainProcessor.onCommandProcessed = { gainProtectedConfiguration = it.protectedConfiguration }
        smartGainProcessor.onLiveGain = runtime::publishSmartGainLive
        nativeRouter.settingsReadyForAudio = { requested ->
            !localGainTrack(gainMediaId) || runtime.smartGainSettings.mode == SmartGainMode.OFF ||
                !runtime.smartGainSettings.autoHeadroom || PureAudioState.isBypassed || gainProtectedConfiguration == requested
        }
        parametricEq.onInputMetrics = runtime::publishInputSignalMetrics
        nativeDsp.onOutputMetrics = runtime::publishSignalMetrics
        nativeDsp.outputGainReductionDb = { nativeDsp.engineGainReductionDb() }
        widgetScope.launch {
            runtime.signalMonitoring.collect { enabled ->
                parametricEq.signalMonitoringEnabled = enabled
                nativeDsp.signalMonitoringEnabled = enabled
            }
        }
        equalizer.setParametricProcessor(parametricEq)
        player = ExoPlayer.Builder(this)
            .setRenderersFactory(PureAudioRenderersFactory(this, pureAudio, smartGainProcessor, parametricEq, nativeDsp))
            .build().also { exoPlayer ->
            SignalPathTracker.attach(exoPlayer, nativeRouter::signalPathSnapshot)
            exoPlayer.pauseAtEndOfMediaItems = false
            exoPlayer.skipSilenceEnabled = false
            exoPlayer.setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true,
            )
            exoPlayer.setHandleAudioBecomingNoisy(dev.noloquideus.nothingplayer.settings.PlaybackPreferences(this).pauseOnDisconnect())
            exoPlayer.addAnalyticsListener(object : AnalyticsListener {
                override fun onAudioUnderrun(
                    eventTime: AnalyticsListener.EventTime,
                    bufferSize: Int,
                    bufferSizeMs: Long,
                    elapsedSinceLastFeedMs: Long,
                ) {
                    DspPerformanceMonitor.recordUnderrun()
                }
            })
            exoPlayer.addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                    gainMediaId = mediaItem?.mediaId
                    gainProtectedConfiguration = null
                    runtime.publishSmartGainLive(SmartGainLiveState())
                    errorMediaId = null
                    errorAttempts = 0
                }
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    runtime.setAudioSessionId(audioSessionId)
                    if (!PureAudioState.suppressCrossfade) equalizer.attach(audioSessionId, runtime.equalizerSettings.value)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    runtime.setPlaying(isPlaying)
                    if (!isPlaying) runtime.setAudioSessionId(exoPlayer.audioSessionId)
                }

                override fun onPlayerError(error: PlaybackException) {
                    val mediaId = exoPlayer.currentMediaItem?.mediaId
                    if (errorMediaId != mediaId) {
                        errorMediaId = mediaId
                        errorAttempts = 0
                    }
                    errorAttempts++
                    if (errorAttempts > 3) {
                        // Persistent failure on this item: skip to the next and reset.
                        errorMediaId = null
                        errorAttempts = 0
                        if (exoPlayer.hasNextMediaItem()) {
                            exoPlayer.seekToNextMediaItem()
                            exoPlayer.prepare()
                            exoPlayer.play()
                        } else {
                            exoPlayer.pause()
                        }
                        return
                    }
                    // Backed-off retry on the same item.
                    widgetScope.launch {
                        delay(1_000L * errorAttempts)
                        if (!widgetScope.isActive) return@launch
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                }

                override fun onEvents(player: Player, events: Player.Events) {
                    // Only refresh widgets on meaningful state changes, not every ExoPlayer event
                    // (position ticks are handled by the periodic progress loop).
                    val meaningful = events.contains(Player.EVENT_IS_PLAYING_CHANGED) ||
                        events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED) ||
                        events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) ||
                        events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED)
                    if (meaningful) WidgetUpdater.publish(this@PlaybackService, player)
                }
            })
        }
        pureAudio.bind(player) { bypass ->
            gainProtectedConfiguration = null
            if (bypass) equalizer.suspendSystemEffects()
            else equalizer.attach(player.audioSessionId, runtime.equalizerSettings.value)
        }
        val sessionActivity = PendingIntent.getActivity(this, 4001, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        mediaSession = MediaLibraryService.MediaLibrarySession.Builder(this, player, object : MediaLibraryService.MediaLibrarySession.Callback {
            override fun onGetLibraryRoot(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                params: MediaLibraryService.LibraryParams?,
            ) = Futures.immediateFuture(
                LibraryResult.ofItem(
                    MediaItem.Builder()
                        .setMediaId(ROOT_ID)
                        .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle("Nothing Player").setIsBrowsable(true).setIsPlayable(false).build())
                        .build(),
                    params,
                ),
            )

            override fun onGetChildren(
                session: MediaLibraryService.MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                parentId: String,
                page: Int,
                pageSize: Int,
                params: MediaLibraryService.LibraryParams?,
            ) = Futures.immediateFuture(
                LibraryResult.ofItemList(
                    if (parentId == ROOT_ID) {

                        val total = player.mediaItemCount

                        val from = (page.coerceAtLeast(0) * pageSize.coerceAtLeast(1)).coerceIn(0, total)

                        val to = (from + pageSize).coerceAtMost(total)

                        (from until to).map { player.getMediaItemAt(it) }

                    } else emptyList(),

                    params,

                ),
            )
        })
            .setSessionActivity(sessionActivity)
            .setId("nothing-player-wear")
            .build()
        widgetScope.launch { runtime.pauseAtEnd.collect { player.pauseAtEndOfMediaItems = it } }
        PcmOwnerCoordinator.setListener {
            widgetScope.launch { if (!PureAudioState.suppressCrossfade) equalizer.apply(runtime.equalizerSettings.value) }
        }
        widgetScope.launch { runtime.equalizerSettings.collect {
            gainProtectedConfiguration = null
            nativeDsp.setSettings(it)
            if (!PureAudioState.suppressCrossfade) equalizer.apply(it)
        } }
        widgetJob = widgetScope.launch {
            while (isActive) {
                delay(2_000L)
                if (player.isPlaying) WidgetUpdater.publish(this@PlaybackService, player)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibraryService.MediaLibrarySession? = mediaSession

    override fun onDestroy() {
        widgetJob?.cancel()
        widgetScope.cancel()
        WidgetUpdater.stopped(this)
        runtime.serviceStopped()
        PcmOwnerCoordinator.setListener(null)
        equalizer.release()
        nativeDsp.reset()
        audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        if (::playbackPreferences.isInitialized) playbackPreferences.unregister(playbackPreferenceListener)
        mediaSession?.release()
        mediaSession = null
        pureAudio.close()
        SignalPathTracker.detach(player)
        player.release()
        super.onDestroy()
    }

    private fun reapplyAudioEffects() {
        if (::pureAudio.isInitialized) pureAudio.onOutputChanged()
        if (!::player.isInitialized || PureAudioState.suppressCrossfade) return
        val session = player.audioSessionId.takeIf { it > 0 } ?: return
        equalizer.attach(session, runtime.equalizerSettings.value)
    }

    companion object {
        private const val ROOT_ID = "library"
    }
}
