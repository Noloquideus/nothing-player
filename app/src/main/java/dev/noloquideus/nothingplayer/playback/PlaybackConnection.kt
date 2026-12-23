package dev.noloquideus.nothingplayer.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import dev.noloquideus.nothingplayer.data.audioLocationUri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.PlaybackException
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.model.personalSettings
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.radio.RadioStation
import dev.noloquideus.nothingplayer.remote.RemoteTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import dev.noloquideus.nothingplayer.equalizer.applyCorrectionTo
import dev.noloquideus.nothingplayer.equalizer.withStudioImpulse
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.data.AppDatabase
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

data class PlaybackState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val currentIndex: Int = -1,
    val currentMediaId: String? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffleEnabled: Boolean = false,
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null,
    val crossfadeEnabled: Boolean = false,
    val crossfadeDurationMs: Long = 0L,
    val crossfadePreset: CrossfadePreset = CrossfadePreset.EQUAL_POWER,
    val crossfadeOverridden: Boolean = false,
    val radioReconnecting: Boolean = false,
    val playbackError: PlaybackFailure? = null,
    val crossfadeProgress: Float? = null,
    val playWhenReady: Boolean = false,
    val isBuffering: Boolean = false,
)

enum class CrossfadePreset(val title: String) {
    EQUAL_POWER("Equal power"),
    LINEAR("Linear"),
    SMOOTH("Smooth"),
    LONG_BLEND("Long blend"),
    QUICK_CUT("Quick cut"),
}

class PlaybackConnection(
    context: Context,
    private val runtime: PlaybackRuntime,
    private val deviceProfileProvider: () -> dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfile? = { null },
    private val baseEqualizerProvider: () -> EqualizerSettings = { runtime.baseEqualizerSettings.value },
) : AutoCloseable {
    private val appContext = context.applicationContext
    private val resumePrefs = appContext.getSharedPreferences("playback_resume", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()
    private val _activeAlbumId = MutableStateFlow(resumePrefs.getLong(KEY_ALBUM_ID, -1L).takeIf { it > 0L })
    val activeAlbumId: StateFlow<Long?> = _activeAlbumId.asStateFlow()
    private val _queueTracks = MutableStateFlow<List<Track>>(emptyList())
    /** The editable queue currently mirrored by the Media3 player. */
    val queueTracks: StateFlow<List<Track>> = _queueTracks.asStateFlow()
    // Track.equals intentionally omits the audio identity. Smart Gain must not
    // retain a measurement after replacing the underlying audio with a variant.
    private data class SmartGainQueue(val tracks: List<Track>, val hashes: Map<String, String>)
    private val smartGainQueue = MutableStateFlow(SmartGainQueue(emptyList(), emptyMap()))

    private fun updateQueueTracks(tracks: List<Track>) {
        val oldHashes = smartGainQueue.value.hashes
        val hashes = tracks.associate { it.uri to AudioDnaRepository.sourceHash(it) }
        if (hashes != oldHashes) {
            val oldPlans = runtime.smartGainPlans.value
            val safe = oldPlans.filterKeys { oldHashes[it] != null && oldHashes[it] == hashes[it] }
            runtime.setSmartGainPlans(if (smartGainPreferences.settings.value.mode == SmartGainMode.ALBUM) emptyMap() else safe)
        }
        smartGainQueue.value = SmartGainQueue(tracks, hashes)
        _queueTracks.value = tracks
    }
    val audioSessionId = runtime.audioSessionId
    val serviceIsPlaying = runtime.isPlaying
    private var positionJob: Job? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var persistedMediaId: String? = null
    private var persistedPosition = -1L
    private var persistedPlaying = false
    private var persistedRepeatMode = Player.REPEAT_MODE_OFF
    private var loopStartMs: Long? = null
    private var loopEndMs: Long? = null
    private var crossfadeEnabled = resumePrefs.getBoolean(KEY_CROSSFADE_ENABLED, false)
    private var crossfadeDurationMs = resumePrefs.getLong(KEY_CROSSFADE_DURATION, 4_000L).coerceIn(1_000L, 12_000L)
    private var crossfadePreset = resumePrefs.getString(KEY_CROSSFADE_PRESET, CrossfadePreset.EQUAL_POWER.name)
        ?.let { runCatching { CrossfadePreset.valueOf(it) }.getOrNull() } ?: CrossfadePreset.EQUAL_POWER
    private var trackCrossfades: Map<String, CrossfadeConfig> = emptyMap()
    /** EQ profiles already resolved for the active queue, including playlist overrides. */
    private var trackEqualizers: Map<String, EqualizerSettings?> = emptyMap()
    private var previousMediaId: String? = null
    private var radioRetryJob: Job? = null
    private var radioRetryAttempt = 0
    private var playbackError: PlaybackFailure? = null
    private var failedMediaId: String? = null
    private val crossfadeController = CrossfadeController(
        appContext = appContext,
        runtime = runtime,
        scope = scope,
        playerProvider = { _controller.value },
        configProvider = ::effectiveCrossfade,
        presetProvider = { crossfadePreset },
        equalizerProvider = { trackEqualizers },
        deviceProfileProvider = deviceProfileProvider,
        baseEqualizerProvider = baseEqualizerProvider,
        baseVolumeProvider = ::baseVolume,
    )

    val smartGainPreferences = SmartGainPreferences(appContext)
    private val _smartGainResult = MutableStateFlow(SmartGainResult())
    val smartGainResult: StateFlow<SmartGainResult> = _smartGainResult.asStateFlow()
    val smartGainLive = runtime.smartGainLive
    val smartGainOutputMetrics = runtime.signalMetrics

    private data class GainPlanInput(
        val settings: SmartGainSettings,
        val queue: SmartGainQueue,
        val collection: Set<String>?,
        val profiles: List<AudioDnaEntity>,
        val currentSettings: EqualizerSettings,
        val globalSettings: EqualizerSettings,
    )

    init {
        runtime.setSmartGainPreferences(smartGainPreferences.settings.value)
        scope.launch {
            val db = AppDatabase.get(appContext)
            val albumMembers = combine(_activeAlbumId, db.albumDao().observeAllTracks()) { id, members ->
                id?.let { active -> members.filter { it.albumId == active }.map { it.trackUri }.toSet() }
            }
            val eqSnapshots = combine(runtime.equalizerSettings, runtime.globalEqualizerSettings) { eq, global -> eq to global }
            combine(smartGainPreferences.settings, smartGainQueue, albumMembers,
                db.audioDnaDao().observeAll(), eqSnapshots
            ) { settings, queue, members, profiles, eq ->
                GainPlanInput(settings, queue, members, profiles, eq.first, eq.second)
            }.collectLatest { input ->
                if (input.settings.mode == SmartGainMode.OFF || input.queue.tracks.isEmpty()) {
                    runtime.setSmartGainPlans(emptyMap())
                    updateSmartGainResult(_controller.value?.currentMediaItem?.mediaId)
                    return@collectLatest
                }
                val device = deviceProfileProvider()
                val base = input.globalSettings
                val plans = withContext(Dispatchers.Default) {
                    SmartGainPlanner.plans(
                        input.settings, input.queue.tracks, input.profiles,
                        input.collection != null && input.collection.isNotEmpty() && input.collection == input.queue.hashes.keys,
                    ) { track ->
                        val trackBase = track.personalSettings().equalizer ?: base
                        (device?.applyCorrectionTo(trackBase) ?: trackBase).withStudioImpulse()
                    }
                }
                if (smartGainQueue.value == input.queue && smartGainPreferences.settings.value == input.settings &&
                    runtime.equalizerSettings.value == input.currentSettings && runtime.globalEqualizerSettings.value == base &&
                    deviceProfileProvider() == device) {
                    runtime.setSmartGainPlans(plans)
                    updateSmartGainResult(_controller.value?.currentMediaItem?.mediaId)
                }
            }
        }
    }

    private fun updateSmartGainResult(id: String?) {
        val settings = smartGainPreferences.settings.value
        _smartGainResult.value = when {
            settings.mode == SmartGainMode.OFF || PureAudioState.isBypassed -> SmartGainResult()
            id == null -> SmartGainResult(source = SmartGainSource.UNMEASURED)
            else -> runtime.smartGainForMediaId(id).takeUnless { it.source == SmartGainSource.OFF } ?: SmartGainResult(source = SmartGainSource.UNMEASURED)
        }
    }

    fun setSmartGainSettings(value: SmartGainSettings) {
        smartGainPreferences.set(value)
        runtime.setSmartGainPreferences(smartGainPreferences.settings.value)
        if (value.mode == SmartGainMode.OFF) runtime.setSmartGainPlans(emptyMap())
        updateSmartGainResult(_controller.value?.currentMediaItem?.mediaId)
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (player.isPlaying && failedMediaId == player.currentMediaItem?.mediaId) {
                playbackError = null
                failedMediaId = null
            }
            publish(player)
        }
        override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
            val player = _controller.value ?: return
            if (failedMediaId != null && previousMediaId == failedMediaId && mediaItem?.mediaId != failedMediaId) {
                playbackError = PlaybackFailure.TRACK_SKIPPED
                failedMediaId = null
            } else if (failedMediaId == null) {
                playbackError = null
            }
            previousMediaId = mediaItem?.mediaId
            if (crossfadeController.consumeSuppressTransitionFade())
            else player.volume = baseVolume(mediaItem?.mediaId)
            publish(player)
        }
        override fun onPlayerError(error: PlaybackException) {
            crossfadeController.cancel()
            val player = _controller.value ?: return
            runtime.setPauseAtEnd(false)
            player.volume = baseVolume(player.currentMediaItem?.mediaId)
            playbackError = PlaybackFailure.from(error)
            failedMediaId = player.currentMediaItem?.mediaId
            if (player.currentMediaItem?.mediaId?.startsWith(RADIO_MEDIA_PREFIX) == true) scheduleRadioReconnect(player)
            publish(player)
        }
    }

    fun connect() {
        if (_controller.value != null || controllerFuture != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { mediaController ->
                controllerFuture = null
                _controller.value = mediaController
                mediaController.addListener(listener)
                previousMediaId = mediaController.currentMediaItem?.mediaId
                publish(mediaController)
                startPositionUpdates()
            }.onFailure { controllerFuture = null }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun setQueue(tracks: List<Track>, force: Boolean = false, albumId: Long? = null) {
        crossfadeController.cancel()
        if (!force && albumId != _activeAlbumId.value) return
        if (force) setActiveAlbum(albumId)
        trackCrossfades = tracks.associate { track ->
            track.uri to CrossfadeConfig(track.crossfadeEnabled, track.crossfadeDurationMs)
        }
        trackEqualizers = tracks.associate { track ->
            track.uri to track.personalSettings().equalizer
        }
        val player = _controller.value ?: return
        runtime.setPauseAtEnd(false)
        val currentUri = player.currentMediaItem?.mediaId
        if (!force && (currentUri?.startsWith(RADIO_MEDIA_PREFIX) == true || currentUri?.startsWith(REMOTE_MEDIA_PREFIX) == true)) return
        val savedUri = resumePrefs.getString(KEY_MEDIA_ID, null)
        val items = tracks.filter(Track::isAvailable).map { track ->
            MediaItem.Builder()
                .setMediaId(track.uri)
                .setUri(audioLocationUri(track.uri, track.localFilePath))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .apply {
                            track.artwork?.let {
                                setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                            }
                        }
                        .build(),
                )
                .build()
        }
        updateQueueTracks(tracks.filter(Track::isAvailable))
        val existing = (0 until player.mediaItemCount).map(player::getMediaItemAt)
        if (items.map(MediaItem::mediaId).toSet() == existing.map(MediaItem::mediaId).toSet()) {
            val savedPosition = player.currentPosition.coerceAtLeast(0L)
            val wasPlaying = player.isPlaying
            var currentAudioChanged = false
            items.forEachIndexed { targetIndex, item ->
                val currentIndex = (0 until player.mediaItemCount).firstOrNull { player.getMediaItemAt(it).mediaId == item.mediaId }
                if (currentIndex != null && currentIndex != targetIndex) player.moveMediaItem(currentIndex, targetIndex)
            }
            items.forEachIndexed { index, item ->
                val old = player.getMediaItemAt(index)
                if (old.mediaMetadata != item.mediaMetadata || old.localConfiguration?.uri != item.localConfiguration?.uri) {
                    if (old.mediaId == currentUri && old.localConfiguration?.uri != item.localConfiguration?.uri) currentAudioChanged = true
                    player.replaceMediaItem(index, item)
                }
            }
            if (currentAudioChanged) {
                val currentIndex = items.indexOfFirst { it.mediaId == currentUri }
                if (currentIndex >= 0) {
                    player.seekTo(currentIndex, savedPosition)
                    if (wasPlaying) player.play()
                }
            }
            return
        }
        val savedIndex = items.indexOfFirst { it.mediaId == savedUri }
        val restoreIndex = items.indexOfFirst { it.mediaId == currentUri }.takeIf { it >= 0 } ?: savedIndex
        val restoredSameTrack = currentUri != null || savedIndex >= 0
        val playbackPreferences = dev.noloquideus.nothingplayer.settings.PlaybackPreferences(appContext)
        val restorePosition = when {
            currentUri != null -> player.currentPosition
            restoredSameTrack && playbackPreferences.rememberPosition() -> resumePrefs.getLong(KEY_POSITION, 0L)
            else -> 0L
        }
        player.setMediaItems(items, restoreIndex.coerceAtLeast(0), restorePosition)
        player.repeatMode = resumePrefs.getInt(KEY_REPEAT, Player.REPEAT_MODE_OFF)
        player.shuffleModeEnabled = resumePrefs.getBoolean(KEY_SHUFFLE, false)
        player.setPlaybackParameters(
            PlaybackParameters(
                resumePrefs.getFloat(KEY_SPEED, 1f).coerceIn(0.5f, 2f),
                resumePrefs.getFloat(KEY_PITCH, 1f).coerceIn(0.7071f, 1.4142f),
            ),
        )
        player.prepare()
        if (currentUri == null && restoredSameTrack && playbackPreferences.resumeAfterRestart() && resumePrefs.getBoolean(KEY_PLAYING, false) && audioOutputReady()) player.play()
    }

    fun playTrack(track: Track, queue: List<Track>) {
        val player = _controller.value ?: return
        val available = queue.filter(Track::isAvailable)
        setQueue(available, force = true, albumId = null)
        val index = available.indexOfFirst { it.uri == track.uri }
        if (index >= 0) {
            player.seekToDefaultPosition(index)
            player.play()
        }
    }

    fun playAlbumTrack(albumId: Long, track: Track, queue: List<Track>) {
        val player = _controller.value ?: return
        val available = queue.filter(Track::isAvailable)
        setQueue(available, force = true, albumId = albumId)
        val index = available.indexOfFirst { it.uri == track.uri }
        if (index >= 0) {
            player.seekToDefaultPosition(index)
            player.play()
        }
    }

    fun playRadio(station: RadioStation, resolvedUrl: String) {
        crossfadeController.cancel()
        val player = _controller.value ?: return
        setActiveAlbum(null)
        updateQueueTracks(emptyList())
        val mediaId = "$RADIO_MEDIA_PREFIX${station.stationUuid}"
        val current = player.currentMediaItem
        if (current?.mediaId == mediaId && current.localConfiguration?.uri?.toString() == resolvedUrl) {
            radioRetryJob?.cancel()
            radioRetryJob = null
            radioRetryAttempt = 0
            player.play()
            return
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(station.cleanName)
            .setArtist(listOfNotNull(station.country, station.codec).joinToString(" · "))
            .setIsPlayable(true)
            .apply {
                station.favicon?.let { setArtworkUri(Uri.parse(it)) }
            }
            .build()
        player.setMediaItem(
            MediaItem.Builder()
                .setMediaId(mediaId)
                .setUri(Uri.parse(resolvedUrl))
                .setMediaMetadata(metadata)
                .build(),
        )
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.prepare()
        player.play()
    }

    fun playRemoteTrack(track: RemoteTrack, queue: List<RemoteTrack>) {
        crossfadeController.cancel()
        val player = _controller.value ?: return
        setActiveAlbum(null)
        updateQueueTracks(emptyList())
        val items = queue.map { item ->
            MediaItem.Builder()
                .setMediaId("$REMOTE_MEDIA_PREFIX${item.accountId}:${item.id}")
                .setUri(Uri.parse(item.streamUrl))
                .setMediaMetadata(MediaMetadata.Builder()
                    .setTitle(item.title).setArtist(item.artist).setAlbumTitle(item.album)
                    .apply { item.artworkUrl?.let { setArtworkUri(Uri.parse(it)) } }
                    .build())
                .build()
        }
        val index = queue.indexOfFirst { it.accountId == track.accountId && it.id == track.id }
        if (index < 0) return
        player.setMediaItems(items, index, 0L)
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.prepare()
        player.play()
    }

    fun togglePlayPause() = _controller.value?.let {
        if (it.playWhenReady) { crossfadeController.cancel(); it.pause() } else it.play()
    } ?: Unit
    fun seekTo(positionMs: Long) {
        crossfadeController.cancel()
        _controller.value?.seekTo(positionMs)
    }
    fun setLoopStart() {
        val player = _controller.value ?: return
        loopStartMs = player.currentPosition.coerceAtLeast(0L)
        if (loopEndMs != null && loopEndMs!! <= loopStartMs!!) loopEndMs = null
        publish(player)
    }
    fun setLoopEnd() {
        val player = _controller.value ?: return
        val start = loopStartMs ?: return
        val end = player.currentPosition.coerceAtLeast(0L)
        if (end > start) loopEndMs = end else loopEndMs = null
        publish(player)
    }
    fun clearLoop() {
        loopStartMs = null
        loopEndMs = null
        _controller.value?.let(::publish)
    }
    fun setCrossfadeEnabled(enabled: Boolean) {
        crossfadeEnabled = enabled
        resumePrefs.edit().putBoolean(KEY_CROSSFADE_ENABLED, enabled).apply()
        if (!effectiveCrossfade(_controller.value?.currentMediaItem?.mediaId).enabled) {
            crossfadeController.cancel()
            _controller.value?.let { it.volume = baseVolume(it.currentMediaItem?.mediaId) }
        }
        _controller.value?.let(::publish)
    }
    fun setCrossfadeDuration(seconds: Int) {
        crossfadeDurationMs = (seconds * 1_000L).coerceIn(1_000L, 12_000L)
        resumePrefs.edit().putLong(KEY_CROSSFADE_DURATION, crossfadeDurationMs).apply()
        _controller.value?.let(::publish)
    }
    fun setCrossfadePreset(preset: CrossfadePreset) {
        crossfadePreset = preset
        resumePrefs.edit().putString(KEY_CROSSFADE_PRESET, preset.name).apply()
        _controller.value?.let(::publish)
    }
    fun setPlaybackSpeed(speed: Float) = setPlaybackParameters(speed = speed)
    fun setPlaybackPitch(pitch: Float) = setPlaybackParameters(pitch = pitch)
    fun resetPlaybackParameters() = setPlaybackParameters(speed = 1f, pitch = 1f)
    fun previous() { crossfadeController.cancel(); _controller.value?.seekToPreviousMediaItem() }
    fun next() { crossfadeController.cancel(); _controller.value?.seekToNextMediaItem() }
    fun playNext(track: Track) {
        val player = _controller.value ?: return
        val source = (0 until player.mediaItemCount).firstOrNull { player.getMediaItemAt(it).mediaId == track.uri } ?: return
        val current = player.currentMediaItemIndex
        if (source != current && current >= 0) {
            val target = (current + 1).coerceAtMost(player.mediaItemCount - 1)
            player.moveMediaItem(source, target)
            updateQueueTracks(_queueTracks.value.toMutableList().apply { add(target, removeAt(indexOfFirst { it.uri == track.uri })) })
        }
    }
    fun addToQueue(track: Track) {
        val player = _controller.value ?: return
        if ((0 until player.mediaItemCount).any { player.getMediaItemAt(it).mediaId == track.uri }) return
        player.addMediaItem(mediaItem(track))
        updateQueueTracks(_queueTracks.value + track)
    }
    fun setRepeatMode(mode: Int) {
        _controller.value?.let { player ->
            player.repeatMode = mode
            publish(player)
        }
    }


    fun cycleRepeatMode() {
        _controller.value?.let { player ->
            player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            publish(player)
        }
    }

    fun toggleShuffle() {
        _controller.value?.let { player ->
            player.shuffleModeEnabled = !player.shuffleModeEnabled
            resumePrefs.edit().putBoolean(KEY_SHUFFLE, player.shuffleModeEnabled).apply()
            publish(player)
        }
    }

    fun removeMediaItem(mediaId: String) {
        val player = _controller.value ?: return
        val index = (0 until player.mediaItemCount).indexOfFirst { player.getMediaItemAt(it).mediaId == mediaId }
        if (index >= 0) {
            player.removeMediaItem(index)
            updateQueueTracks(_queueTracks.value.filterNot { it.uri == mediaId })
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        val player = _controller.value ?: return
        val queue = _queueTracks.value
        if (from !in queue.indices || to !in queue.indices || from == to) return
        player.moveMediaItem(from, to)
        updateQueueTracks(queue.toMutableList().apply { add(to, removeAt(from)) })
    }

    private fun startPositionUpdates() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (isActive) {
                _controller.value?.let(::publish)
                delay(500)
            }
        }
    }

    private fun publish(player: Player) {
        if (player.isPlaying) {
            radioRetryJob?.cancel()
            radioRetryJob = null
            radioRetryAttempt = 0
        }
        crossfadeController.maybeStart(player)
        val loopEnd = loopEndMs
        if (loopStartMs != null && loopEnd != null && player.currentPosition >= loopEnd) {
            player.seekTo(loopStartMs!!)
        }
        val mediaId = player.currentMediaItem?.mediaId
        updateSmartGainResult(mediaId)
        val resolvedCrossfade = effectiveCrossfade(mediaId)
        val position = player.currentPosition.coerceAtLeast(0L)
        if (mediaId != null && (mediaId != persistedMediaId || abs(position - persistedPosition) >= 1_000L || player.isPlaying != persistedPlaying || player.repeatMode != persistedRepeatMode)) {
            resumePrefs.edit()
                .putString(KEY_MEDIA_ID, mediaId)
                .putLong(KEY_POSITION, position)
                .putBoolean(KEY_PLAYING, player.isPlaying)
                .putInt(KEY_REPEAT, player.repeatMode)
                .apply()
            persistedMediaId = mediaId
            persistedPosition = position
            persistedPlaying = player.isPlaying
            persistedRepeatMode = player.repeatMode
        }
        _state.value = PlaybackState(
            isConnected = true,
            isPlaying = player.isPlaying,
            currentIndex = player.currentMediaItemIndex.takeIf { player.mediaItemCount > 0 } ?: -1,
            currentMediaId = player.currentMediaItem?.mediaId,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it > 0 } ?: 0L,
            repeatMode = player.repeatMode,
            shuffleEnabled = player.shuffleModeEnabled,
            speed = player.playbackParameters.speed,
            pitch = player.playbackParameters.pitch,
            loopStartMs = loopStartMs,
            loopEndMs = loopEndMs,
            crossfadeEnabled = resolvedCrossfade.enabled,
            crossfadeDurationMs = resolvedCrossfade.durationMs,
            crossfadePreset = crossfadePreset,
            crossfadeOverridden = resolvedCrossfade.overridden,
            crossfadeProgress = crossfadeController.visualProgress,
            radioReconnecting = radioRetryJob?.isActive == true,
            playbackError = playbackError,
            playWhenReady = player.playWhenReady,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
        )
    }

    private fun scheduleRadioReconnect(player: MediaController) {
        if (radioRetryJob?.isActive == true || radioRetryAttempt >= MAX_RADIO_RETRIES) return
        radioRetryJob = scope.launch {
            radioRetryAttempt += 1
            delay((radioRetryAttempt * 1_500L).coerceAtMost(6_000L))
            if (player.currentMediaItem?.mediaId?.startsWith(RADIO_MEDIA_PREFIX) != true) return@launch
            player.prepare()
            player.play()
            radioRetryJob = null
            publish(player)
        }
    }

    private fun effectiveCrossfade(mediaId: String?): ResolvedCrossfade {
        val override = mediaId?.let(trackCrossfades::get)
        return ResolvedCrossfade(
            enabled = !PureAudioState.suppressCrossfade && (override?.enabled ?: crossfadeEnabled),
            durationMs = (override?.durationMs ?: crossfadeDurationMs).coerceIn(1_000L, 12_000L),
            overridden = override?.enabled != null,
        )
    }

    /** Keep the decoded signal at the player's original level.
     * ReplayGain is deliberately not applied implicitly: it can reduce a loud
     * local track by several dB before the user has chosen a normalization mode.
     */
    private fun baseVolume(mediaId: String?): Float = 1f

    private fun setActiveAlbum(albumId: Long?) {
        if (_activeAlbumId.value == albumId) return
        if (smartGainPreferences.settings.value.mode == SmartGainMode.ALBUM) runtime.setSmartGainPlans(emptyMap())
        _activeAlbumId.value = albumId
        resumePrefs.edit().putLong(KEY_ALBUM_ID, albumId ?: -1L).apply()
    }

    private fun setPlaybackParameters(speed: Float? = null, pitch: Float? = null) {
        val player = _controller.value ?: return
        val current = player.playbackParameters
        val next = PlaybackParameters(
            (speed ?: current.speed).coerceIn(0.5f, 2f),
            (pitch ?: current.pitch).coerceIn(0.7071f, 1.4142f),
        )
        player.setPlaybackParameters(next)
        resumePrefs.edit()
            .putFloat(KEY_SPEED, next.speed)
            .putFloat(KEY_PITCH, next.pitch)
            .apply()
        publish(player)
    }

    override fun close() {
        disconnect()
        scope.coroutineContext[Job]?.cancel()
    }

    fun disconnect() {
        crossfadeController.close()
        controllerFuture?.cancel(true)
        controllerFuture = null
        radioRetryJob?.cancel()
        radioRetryJob = null
        radioRetryAttempt = 0
        positionJob?.cancel()
        positionJob = null
        _controller.value?.let { controller ->
            controller.removeListener(listener)
            controller.release()
        }
        _controller.value = null
        previousMediaId = null
        playbackError = null
        failedMediaId = null
        _state.value = _state.value.copy(isConnected = false)
    }

    private fun audioOutputReady(): Boolean {
        val audio = appContext.getSystemService(android.media.AudioManager::class.java) ?: return false
        if (audio.mode == android.media.AudioManager.MODE_IN_CALL || audio.mode == android.media.AudioManager.MODE_IN_COMMUNICATION) return false
        return audio.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).isNotEmpty()
    }


    private fun mediaItem(track: Track): MediaItem = MediaItem.Builder()
        .setMediaId(track.uri)
        .setUri(audioLocationUri(track.uri, track.localFilePath))
        .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).apply {
            track.artwork?.let { setArtworkData(it, MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
        }.build()).build()

    private companion object {
        const val RADIO_MEDIA_PREFIX = "radio:"
        const val REMOTE_MEDIA_PREFIX = "remote:"
        const val KEY_MEDIA_ID = "media_id"
        const val KEY_POSITION = "position_ms"
        const val KEY_PLAYING = "playing"
        const val KEY_REPEAT = "repeat_mode"
        const val KEY_SHUFFLE = "shuffle_enabled"
        const val KEY_SPEED = "playback_speed"
        const val KEY_PITCH = "playback_pitch"
        const val KEY_CROSSFADE_ENABLED = "crossfade_enabled"
        const val KEY_CROSSFADE_DURATION = "crossfade_duration_ms"
        const val KEY_CROSSFADE_PRESET = "crossfade_preset"
        const val KEY_ALBUM_ID = "active_album_id"
        const val MAX_RADIO_RETRIES = 4
    }
}
