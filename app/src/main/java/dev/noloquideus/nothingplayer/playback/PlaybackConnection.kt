package dev.noloquideus.nothingplayer.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import dev.noloquideus.nothingplayer.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val currentIndex: Int = -1,
    val currentMediaId: String? = null,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
)

class PlaybackConnection(context: Context) : AutoCloseable {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()
    val audioSessionId = PlaybackService.audioSessionId
    val serviceIsPlaying = PlaybackService.isPlaying
    private var positionJob: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = publish(player)
    }

    init {
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener({
            runCatching { future.get() }.onSuccess { mediaController ->
                _controller.value = mediaController
                mediaController.addListener(listener)
                publish(mediaController)
                startPositionUpdates()
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun setQueue(tracks: List<Track>) {
        val player = _controller.value ?: return
        val currentUri = player.currentMediaItem?.mediaId
        val items = tracks.filter(Track::isAvailable).map { track ->
            MediaItem.Builder()
                .setMediaId(track.uri)
                .setUri(Uri.parse(track.uri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .build(),
                )
                .build()
        }
        val restoreIndex = items.indexOfFirst { it.mediaId == currentUri }
        player.setMediaItems(items, restoreIndex.coerceAtLeast(0), player.currentPosition)
        player.prepare()
    }

    fun playTrack(track: Track, queue: List<Track>) {
        val player = _controller.value ?: return
        val available = queue.filter(Track::isAvailable)
        setQueue(available)
        val index = available.indexOfFirst { it.uri == track.uri }
        if (index >= 0) {
            player.seekToDefaultPosition(index)
            player.play()
        }
    }

    fun togglePlayPause() = _controller.value?.let { if (it.isPlaying) it.pause() else it.play() } ?: Unit
    fun seekTo(positionMs: Long) = _controller.value?.seekTo(positionMs) ?: Unit
    fun previous() = _controller.value?.seekToPreviousMediaItem() ?: Unit
    fun next() = _controller.value?.seekToNextMediaItem() ?: Unit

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
        _state.value = PlaybackState(
            isConnected = true,
            isPlaying = player.isPlaying,
            currentIndex = player.currentMediaItemIndex.takeIf { player.mediaItemCount > 0 } ?: -1,
            currentMediaId = player.currentMediaItem?.mediaId,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it > 0 } ?: 0L,
        )
    }

    override fun close() {
        positionJob?.cancel()
        _controller.value?.let { controller ->
            controller.removeListener(listener)
            controller.release()
        }
        _controller.value = null
        scope.coroutineContext[Job]?.cancel()
    }
}
