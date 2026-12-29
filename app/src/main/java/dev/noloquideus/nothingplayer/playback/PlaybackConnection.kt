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
        syncTrackSettings(tracks)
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
    private var previousMediaId: String? = null
    private var playbackError: PlaybackFailure? = null
    private var failedMediaId: String? = null
    private var explicitQueueIds: List<String>? = readSavedQueueOrder()

    private fun readSavedQueueOrder(): List<String>? = resumePrefs.getString(KEY_QUEUE_IDS, null)?.let { raw ->
        runCatching { org.json.JSONArray(raw).let { values -> List(values.length()) { values.getString(it) } } }.getOrNull()
    }

    private fun rememberQueueOrder(tracks: List<Track>) {
        val ids = tracks.map(Track::uri)
        if (explicitQueueIds == ids) return
        explicitQueueIds = ids
        resumePrefs.edit().putString(KEY_QUEUE_IDS, org.json.JSONArray(ids).toString()).apply()
    }

    private fun cancelOverlap() { runtime.cancelCrossfade?.invoke() }

    private fun syncTrackSettings(tracks: List<Track>) {
        runtime.trackCrossfades = tracks.associate { it.uri to CrossfadeConfig(it.crossfadeEnabled, it.crossfadeDurationMs) }
        runtime.trackEqualizers = tracks.associate { it.uri to it.personalSettings().equalizer }
    }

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
        runtime.crossfadeEnabled = resumePrefs.getBoolean(KEY_CROSSFADE_ENABLED, false)
        runtime.crossfadeDurationMs = resumePrefs.getLong(KEY_CROSSFADE_DURATION, 4_000L).coerceIn(1_000L, 12_000L)
        runtime.crossfadePreset = resumePrefs.getString(KEY_CROSSFADE_PRESET, CrossfadePreset.EQUAL_POWER.name)
            ?.let { runCatching { CrossfadePreset.valueOf(it) }.getOrNull() } ?: CrossfadePreset.EQUAL_POWER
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
            publish(player)
        }
        override fun onPlayerError(error: PlaybackException) {
            val player = _controller.value ?: return
            playbackError = PlaybackFailure.from(error)
            failedMediaId = player.currentMediaItem?.mediaId
            publish(player)
        }
    }

    fun connect() {
        if (_controller.value != null || controllerFuture != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).setListener(object : MediaController.Listener {
            override fun onDisconnected(controller: MediaController) {
                // Ignore callbacks from an explicitly released previous connection.
                if (_controller.value !== controller) return
                positionJob?.cancel()
                positionJob = null
                _controller.value = null
                _state.value = _state.value.copy(isConnected = false, isPlaying = false, playWhenReady = false, isBuffering = false)
                // Re-establish UI control if the service died. The service owns playback policy.
                scope.launch {
                    delay(500L)
                    if ((appContext as? dev.noloquideus.nothingplayer.NothingPlayerApplication)?.activityVisible == true || runtime.isPlaying.value) connect()
                }
            }
        }).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { mediaController ->
                if (controllerFuture !== future) {
                    mediaController.release()
                    return@onSuccess
                }
                controllerFuture = null
                _controller.value = mediaController
                mediaController.addListener(listener)
                previousMediaId = mediaController.currentMediaItem?.mediaId
                publish(mediaController)
                startPositionUpdates()
            }.onFailure { if (controllerFuture === future) controllerFuture = null }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun setQueue(tracks: List<Track>, force: Boolean = false, albumId: Long? = null, catalog: List<Track> = tracks) {
        if (!force && albumId != _activeAlbumId.value) return
        val player = _controller.value ?: return
        val currentUri = player.currentMediaItem?.mediaId
        if (!force && (currentUri?.startsWith(RADIO_MEDIA_PREFIX) == true || currentUri?.startsWith(REMOTE_MEDIA_PREFIX) == true)) return
        val available = tracks.filter(Track::isAvailable).distinctBy(Track::uri)
        val selected = if (force) available else reconcileQueueOrder(explicitQueueIds, available, catalog)
        // Preserve the saved intent across transient availability changes; only explicit edits change membership.
        if (force) rememberQueueOrder(selected)
        if (force) {
            runtime.pendingPlayNext = null
            setActiveAlbum(albumId)
        }
        val savedUri = resumePrefs.getString(KEY_MEDIA_ID, null)
        val items = selected.map(::mediaItem)
        val existing = (0 until player.mediaItemCount).map(player::getMediaItemAt)
        val existingIds = existing.map(MediaItem::mediaId)
        val desiredIds = items.map(MediaItem::mediaId)
        updateQueueTracks(selected)
        // Metadata and reorder edits preserve the actual current Media3 item, position and focus.
        if (desiredIds.size == existingIds.size && desiredIds.toSet() == existingIds.toSet()) {
            val savedPosition = player.currentPosition.coerceAtLeast(0L)
            val wasPlaying = player.playWhenReady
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
                cancelOverlap()
                val currentIndex = desiredIds.indexOfFirst { it == currentUri }
                if (currentIndex >= 0) {
                    player.seekTo(currentIndex, savedPosition)
                    if (wasPlaying) player.play()
                }
            }
            return
        }
        cancelOverlap()
        if (items.isEmpty()) {
            player.pause()
            player.clearMediaItems()
            return
        }
        val savedIndex = desiredIds.indexOfFirst { it == savedUri }
        val currentIndex = desiredIds.indexOfFirst { it == currentUri }
        val restoreIndex = when {
            currentIndex >= 0 -> currentIndex
            currentUri != null -> player.currentMediaItemIndex.coerceIn(0, items.lastIndex)
            savedIndex >= 0 -> savedIndex
            else -> 0
        }
        val playbackPreferences = dev.noloquideus.nothingplayer.settings.PlaybackPreferences(appContext)
        val restorePosition = queueRestorePosition(currentUri, savedUri, desiredIds[restoreIndex],
            player.currentPosition, resumePrefs.getLong(KEY_POSITION, 0L), playbackPreferences.rememberPosition())
        player.setMediaItems(items, restoreIndex, restorePosition)
        if (currentUri == null) {
            player.repeatMode = resumePrefs.getInt(KEY_REPEAT, Player.REPEAT_MODE_OFF)
            player.shuffleModeEnabled = resumePrefs.getBoolean(KEY_SHUFFLE, false)
            player.setPlaybackParameters(PlaybackParameters(
                resumePrefs.getFloat(KEY_SPEED, 1f).coerceIn(0.5f, 2f),
                resumePrefs.getFloat(KEY_PITCH, 1f).coerceIn(0.7071f, 1.4142f),
            ))
        }
        player.prepare()
        if (currentUri == null && savedIndex >= 0 && playbackPreferences.resumeAfterRestart() &&
            resumePrefs.getBoolean(KEY_PLAYING, false) && audioOutputReady()) player.play()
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

    /** Generated queue styles already define an order; don't shuffle a second time. */
    fun playOrderedQueue(track: Track, queue: List<Track>) {
        val player = _controller.value ?: return
        if (queue.none { it.uri == track.uri && it.isAvailable }) return
        if (player.shuffleModeEnabled) toggleShuffle()
        playTrack(track, queue)
    }

    /** Select an existing media item without replacing its queue, album or position. */
    fun playQueuedTrack(mediaId: String): Boolean {
        val player = _controller.value ?: return false
        if (!hasEditableQueue(player)) return false
        val index = _queueTracks.value.indexOfFirst { it.uri == mediaId && it.isAvailable }
        if (index < 0) return false
        if (player.currentMediaItemIndex != index || player.playbackState == Player.STATE_ENDED) {
            cancelOverlap()
            player.seekToDefaultPosition(index)
        }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
        return true
    }

    fun moveQueuedTrack(mediaId: String, direction: Int) {
        val index = _queueTracks.value.indexOfFirst { it.uri == mediaId }
        if (index >= 0) moveQueueItem(index, index + direction)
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
        cancelOverlap()
        val player = _controller.value ?: return
        runtime.pendingPlayNext = null
        setActiveAlbum(null)
        updateQueueTracks(emptyList())
        val mediaId = "$RADIO_MEDIA_PREFIX${station.stationUuid}"
        val current = player.currentMediaItem
        if (current?.mediaId == mediaId && current.localConfiguration?.uri?.toString() == resolvedUrl) {
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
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
        cancelOverlap()
        val player = _controller.value ?: return
        runtime.pendingPlayNext = null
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
        if (it.playWhenReady) { cancelOverlap(); it.pause() }
        else { if (it.playbackState == Player.STATE_IDLE) it.prepare(); it.play() }
    } ?: Unit
    fun seekTo(positionMs: Long) {
        cancelOverlap()
        _controller.value?.seekTo(positionMs)
    }
    fun setLoopStart() {
        val player = _controller.value ?: return
        if (!player.isCurrentMediaItemSeekable) return
        runtime.playLoop = runtime.playLoop.setStart(player.currentMediaItem?.mediaId, player.currentPosition)
        if (runtime.playLoop.isActiveFor(player.currentMediaItem?.mediaId)) cancelOverlap()
        publish(player)
    }
    fun setLoopEnd() {
        val player = _controller.value ?: return
        if (!player.isCurrentMediaItemSeekable) return
        runtime.playLoop = runtime.playLoop.setEnd(player.currentMediaItem?.mediaId, player.currentPosition)
        if (runtime.playLoop.isActiveFor(player.currentMediaItem?.mediaId)) cancelOverlap()
        publish(player)
    }
    fun clearLoop() {
        runtime.playLoop = TrackLoop()
        _controller.value?.let(::publish)
    }
    fun setCrossfadeEnabled(enabled: Boolean) {
        runtime.crossfadeEnabled = enabled
        resumePrefs.edit().putBoolean(KEY_CROSSFADE_ENABLED, enabled).apply()
        if (!runtime.effectiveCrossfade(_controller.value?.currentMediaItem?.mediaId).enabled) cancelOverlap()
        _controller.value?.let(::publish)
    }
    fun setCrossfadeDuration(seconds: Int) {
        val duration = (seconds * 1_000L).coerceIn(1_000L, 12_000L)
        runtime.crossfadeDurationMs = duration
        resumePrefs.edit().putLong(KEY_CROSSFADE_DURATION, duration).apply()
        cancelOverlap()
        _controller.value?.let(::publish)
    }
    fun setCrossfadePreset(preset: CrossfadePreset) {
        runtime.crossfadePreset = preset
        resumePrefs.edit().putString(KEY_CROSSFADE_PRESET, preset.name).apply()
        _controller.value?.let(::publish)
    }
    fun setPlaybackSpeed(speed: Float) = setPlaybackParameters(speed = speed)
    fun setPlaybackPitch(pitch: Float) = setPlaybackParameters(pitch = pitch)
    fun resetPlaybackParameters() = setPlaybackParameters(speed = 1f, pitch = 1f)
    fun previous() { cancelOverlap(); _controller.value?.seekToPreviousMediaItem() }
    fun next() { cancelOverlap(); _controller.value?.seekToNextMediaItem() }
    /** Returns false rather than claiming success for an unavailable track or a disconnected player. */
    fun playNext(track: Track): Boolean {
        val player = _controller.value ?: return false
        if (!track.isAvailable || !hasEditableQueue(player)) return false
        val queue = _queueTracks.value
        if (queue.isEmpty()) return addToQueue(track)
        val current = player.currentMediaItemIndex
        val source = queue.indexOfFirst { it.uri == track.uri }
        if (current !in queue.indices || source == current) return false
        val target = playNextInsertIndex(current, source)
        cancelOverlap()
        val updated = queue.toMutableList()
        if (source >= 0) {
            player.moveMediaItem(source, target)
            updated.add(target, updated.removeAt(source))
        } else {
            player.addMediaItem(target, mediaItem(track))
            updated.add(target, track)
        }
        // The service sets a custom shuffled traversal after the Media3 mutation arrives.
        if (player.shuffleModeEnabled) runtime.pendingPlayNext = PendingPlayNext(
            currentMediaId = queue[current].uri, nextMediaId = track.uri, expectedOrder = updated.map(Track::uri))
        rememberQueueOrder(updated)
        updateQueueTracks(updated)
        return true
    }
    fun addToQueue(track: Track): Boolean {
        val player = _controller.value ?: return false
        if (!track.isAvailable || !hasEditableQueue(player)) return false
        if ((0 until player.mediaItemCount).any { player.getMediaItemAt(it).mediaId == track.uri }) return false
        runtime.pendingPlayNext = null
        player.addMediaItem(mediaItem(track))
        val updated = _queueTracks.value + track
        rememberQueueOrder(updated)
        updateQueueTracks(updated)
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        return true
    }
    private fun hasEditableQueue(player: Player): Boolean = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId } == _queueTracks.value.map(Track::uri)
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
            if (!hasEditableQueue(player)) return
            runtime.pendingPlayNext = null
            cancelOverlap()
            if (player.mediaItemCount == 1) player.pause()
            player.removeMediaItem(index)
            val updated = _queueTracks.value.filterNot { it.uri == mediaId }
            rememberQueueOrder(updated)
            updateQueueTracks(updated)
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        val player = _controller.value ?: return
        val queue = _queueTracks.value
        if (from !in queue.indices || to !in queue.indices || from == to) return
        if (!hasEditableQueue(player)) return
        runtime.pendingPlayNext = null
        cancelOverlap()
        player.moveMediaItem(from, to)
        val updated = queue.toMutableList().apply { add(to, removeAt(from)) }
        rememberQueueOrder(updated)
        updateQueueTracks(updated)
    }

    private fun startPositionUpdates() {
        positionJob?.cancel()
        positionJob = scope.launch {
            while (isActive) {
                val player = _controller.value
                player?.let(::publish)
                delay(if (player?.playWhenReady == true || player?.playbackState == Player.STATE_BUFFERING) 500L else 2_500L)
            }
        }
    }

    private fun publish(player: Player) {
        val mediaId = player.currentMediaItem?.mediaId
        updateSmartGainResult(mediaId)
        val resolvedCrossfade = runtime.effectiveCrossfade(mediaId)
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
            loopStartMs = runtime.playLoop.startMs.takeIf { runtime.playLoop.mediaId == mediaId },
            loopEndMs = runtime.playLoop.endMs.takeIf { runtime.playLoop.mediaId == mediaId },
            crossfadeEnabled = resolvedCrossfade.enabled,
            crossfadeDurationMs = resolvedCrossfade.durationMs,
            crossfadePreset = runtime.crossfadePreset,
            crossfadeOverridden = resolvedCrossfade.overridden,
            crossfadeProgress = runtime.crossfadeProgress,
            radioReconnecting = runtime.radioReconnecting,
            playbackError = playbackError,
            playWhenReady = player.playWhenReady,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
        )
    }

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
        // Clear ownership before release; an intentional release must not trigger reconnect.
        val oldController = _controller.value
        _controller.value = null
        controllerFuture?.cancel(true)
        controllerFuture = null
        positionJob?.cancel()
        positionJob = null
        oldController?.let { controller ->
            controller.removeListener(listener)
            controller.release()
        }
        _controller.value = null
        previousMediaId = null
        playbackError = null
        failedMediaId = null
        _state.value = _state.value.copy(isConnected = false, isPlaying = false, playWhenReady = false, isBuffering = false)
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
        const val KEY_QUEUE_IDS = "queue_ids"
    }
}
