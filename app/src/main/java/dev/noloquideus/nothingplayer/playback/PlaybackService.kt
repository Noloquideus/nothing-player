package dev.noloquideus.nothingplayer.playback

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource
import androidx.media3.common.MediaItem
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.LibraryResult
import com.google.common.util.concurrent.Futures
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
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.distinctUntilChanged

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
    private lateinit var crossfade: CrossfadeController
    private var playbackClock: Job? = null
    private var retryJob: Job? = null
    private val retryPolicy = PlaybackRetryPolicy()
    private var internalSkip = false
    private fun cancelRetry(reset: Boolean = true) {
        retryJob?.cancel()
        retryJob = null
        runtime.radioReconnecting = false
        if (reset) retryPolicy.reset()
    }

    private fun recoverPlayback(exo: ExoPlayer, error: PlaybackException) {
        if (!::crossfade.isInitialized) return
        crossfade.cancel()
        cancelRetry(reset = false)
        val expected = exo.currentMediaItem ?: return
        if (!exo.playWhenReady) return
        val radio = expected.mediaId.startsWith("radio:")
        val httpCode = generateSequence(error.cause) { it.cause }.take(8)
            .filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.responseCode
        val permanent = PlaybackFailure.from(error) == PlaybackFailure.UNSUPPORTED_AUDIO ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NO_PERMISSION || httpCode in setOf(401, 403, 404, 410)
        val action = retryPolicy.failure(expected.mediaId, radio, permanent)
        runtime.radioReconnecting = radio && action.retry
        retryJob = widgetScope.launch {
            delay(action.delayMs)
            if (!isActive) return@launch
            retryJob = null
            runtime.radioReconnecting = false
            if (!exo.playWhenReady || exo.currentMediaItem != expected || exo.playbackState != Player.STATE_IDLE) return@launch
            if (action.retry) {
                // No explicit play command: honor current playWhenReady and focus policy.
                exo.prepare()
            } else {
                val nextIndex = exo.nextMediaItemIndex
                val next = if (nextIndex in 0 until exo.mediaItemCount) exo.getMediaItemAt(nextIndex).mediaId else null
                if (!radio && retryPolicy.canSkipTo(next)) {
                    internalSkip = true
                    try {
                        exo.seekToDefaultPosition(nextIndex)
                        exo.prepare()
                    } finally { internalSkip = false }
                } else exo.pause()
            }
        }
    }
    private lateinit var playbackPreferences: dev.noloquideus.nothingplayer.settings.PlaybackPreferences
    private val playbackPreferenceListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == dev.noloquideus.nothingplayer.settings.PlaybackPreferences.PAUSE_ON_DISCONNECT && ::player.isInitialized) {
            player.setHandleAudioBecomingNoisy(playbackPreferences.pauseOnDisconnect())
        }
    }

    private fun applyPendingPlayNext() {
        val request = runtime.pendingPlayNext ?: return
        if (!player.shuffleModeEnabled || player.currentMediaItem?.mediaId != request.currentMediaId || request.expired()) {
            runtime.pendingPlayNext = null
            return
        }
        val ids = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }
        if (ids != request.expectedOrder) return
        runtime.pendingPlayNext = null
        val timeline = player.currentTimeline
        val currentIndex = ids.indexOf(request.currentMediaId)
        val nextIndex = ids.indexOf(request.nextMediaId)
        val traversal = ArrayList<Int>(ids.size)
        var index = timeline.getFirstWindowIndex(true)
        while (index != C.INDEX_UNSET && traversal.size < ids.size) {
            traversal.add(index)
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true)
        }
        if (traversal.size == ids.size && traversal.distinct().size == ids.size) {
            val promoted = promoteShuffledNext(traversal, currentIndex, nextIndex)
            player.setShuffleOrder(ShuffleOrder.DefaultShuffleOrder(promoted.toIntArray(), System.nanoTime()))
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        pureAudio = PureAudioController(this, runtime)
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, Handler(Looper.getMainLooper()))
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
            exoPlayer.setWakeMode(C.WAKE_MODE_LOCAL)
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
                    cancelRetry(reset = !internalSkip)
                    runtime.playLoop = runtime.playLoop.transition(mediaItem?.mediaId)
                    if (::crossfade.isInitialized) crossfade.onMediaItemTransition(exoPlayer, mediaItem, reason)
                }
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    runtime.setAudioSessionId(audioSessionId)
                    if (!PureAudioState.suppressCrossfade) equalizer.attach(audioSessionId, runtime.equalizerSettings.value)
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    runtime.setPlaying(isPlaying)
                    if (!isPlaying) runtime.setAudioSessionId(exoPlayer.audioSessionId)
                    else cancelRetry()
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (!playWhenReady) {
                        cancelRetry()
                        if (::crossfade.isInitialized) crossfade.cancel()
                    }
                }

                override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                    if (playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE && ::crossfade.isInitialized) {
                        // The primary owns Android focus; don't leave an independently audible overlap
                        // when Media3 suppresses playback for transient focus loss.
                        crossfade.cancel()
                    }
                }

                override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                    if (reason == Player.DISCONTINUITY_REASON_SEEK && !internalSkip) {
                        cancelRetry()
                        if (::crossfade.isInitialized) crossfade.cancel()
                    }
                }

                override fun onPlayerError(error: PlaybackException) = recoverPlayback(exoPlayer, error)

                override fun onEvents(player: Player, events: Player.Events) {
                    if (::crossfade.isInitialized && events.contains(Player.EVENT_TIMELINE_CHANGED)) applyPendingPlayNext()
                    // Only refresh widgets on meaningful state changes, not every ExoPlayer event
                    // (position ticks are handled by the periodic progress loop).
                    val meaningful = events.contains(Player.EVENT_IS_PLAYING_CHANGED) ||
                        events.contains(Player.EVENT_PLAY_WHEN_READY_CHANGED) ||
                        events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) ||
                        events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED) ||
                        events.contains(Player.EVENT_POSITION_DISCONTINUITY) ||
                        events.contains(Player.EVENT_MEDIA_METADATA_CHANGED)
                    if (meaningful) WidgetUpdater.publish(this@PlaybackService, player, force = true, refreshArtwork = events.contains(Player.EVENT_MEDIA_METADATA_CHANGED))
                }
            })
        }
        crossfade = CrossfadeController(
            appContext = applicationContext,
            runtime = runtime,
            scope = widgetScope,
            playerProvider = { player },
            configProvider = runtime::effectiveCrossfade,
            presetProvider = { runtime.crossfadePreset },
            equalizerProvider = { runtime.trackEqualizers },
            deviceProfileProvider = { (application as NothingPlayerApplication).audioDeviceProfiles.activeProfile.value },
            baseEqualizerProvider = { runtime.globalEqualizerSettings.value },
            baseVolumeProvider = { 1f },
        )
        runtime.cancelCrossfade = crossfade::cancel
        widgetScope.launch {
            SignalPathTracker.routeChanges
                .map { SignalPathTracker.currentOutputDevices().map { device -> Triple(device.id, device.type, device.address) }.toSet() }
                .filter { it.isNotEmpty() }.distinctUntilChanged().drop(1)
                .collect { crossfade.cancel() }
        }
        playbackClock = widgetScope.launch {
            while (isActive) {
                applyPendingPlayNext()
                if (player.isPlaying) {
                    if (!player.isCurrentMediaItemSeekable && runtime.playLoop.isActiveFor(player.currentMediaItem?.mediaId)) {
                        runtime.playLoop = TrackLoop()
                    }
                    val loopTarget = runtime.playLoop.seekTarget(player.currentMediaItem?.mediaId, player.currentPosition)
                    if (loopTarget != null) {
                        crossfade.cancel()
                        player.seekTo(loopTarget)
                    } else crossfade.maybeStart(player)
                }
                delay(if (player.isPlaying) 50L else 250L)
            }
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
        PcmOwnerCoordinator.setListener {
            widgetScope.launch { if (!PureAudioState.suppressCrossfade) equalizer.apply(runtime.equalizerSettings.value) }
        }
        widgetScope.launch { runtime.equalizerSettings.collect {
            gainProtectedConfiguration = null
            nativeDsp.setSettings(it)
            if (!PureAudioState.suppressCrossfade) equalizer.apply(it)
        } }
        widgetJob = widgetScope.launch {
            var fullTick = false
            while (isActive) {
                delay(1_000L)
                fullTick = !fullTick
                if (player.isPlaying) {
                    if (fullTick) WidgetUpdater.publish(this@PlaybackService, player)
                    else dev.noloquideus.nothingplayer.widget.LyricsLiveWidgetProvider.publish(this@PlaybackService, player)
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibraryService.MediaLibrarySession? = mediaSession

    override fun onDestroy() {
        widgetJob?.cancel()
        playbackClock?.cancel()
        cancelRetry()
        if (::crossfade.isInitialized) crossfade.close()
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
        if (::crossfade.isInitialized) crossfade.cancel()
        if (!::player.isInitialized || PureAudioState.suppressCrossfade) return
        val session = player.audioSessionId.takeIf { it > 0 } ?: return
        equalizer.attach(session, runtime.equalizerSettings.value)
    }

    companion object {
        private const val ROOT_ID = "library"
    }
}
