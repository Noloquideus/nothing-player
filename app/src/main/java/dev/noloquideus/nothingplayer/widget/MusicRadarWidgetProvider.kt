package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.NothingPlayerApplication
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull

/** A small local-library discovery tool. Only explicit taps may request playback. */
class MusicRadarWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it, context.getString(R.string.widget_music_radar_idle)) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TRACK && intent.action != ACTION_ALBUM) {
            super.onReceive(context, intent)
            return
        }
        val app = context.applicationContext as NothingPlayerApplication
        val manager = AppWidgetManager.getInstance(app)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id !in manager.getAppWidgetIds(ComponentName(app, MusicRadarWidgetProvider::class.java))) return
        // Drop overlapping requests rather than accumulating receiver deadlines on rapid taps.
        if (!pressLock.tryLock()) return
        val pending = goAsync()
        val chooseAlbum = intent.action == ACTION_ALBUM
        CoroutineScope(Dispatchers.Main.immediate).launch {
            try {
                update(app, manager, id, app.getString(R.string.widget_music_radar_scanning))
                val result = withTimeoutOrNull(8_000L) { selectAndPlay(app, chooseAlbum) }
                    ?: app.getString(R.string.widget_music_radar_retry)
                update(app, manager, id, result)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("MusicRadarWidget", "Could not choose local audio", error)
                update(app, manager, id, app.getString(R.string.widget_music_radar_retry))
            } finally {
                pressLock.unlock()
                pending.finish()
            }
        }
    }

    private suspend fun selectAndPlay(app: NothingPlayerApplication, chooseAlbum: Boolean): String {
        val repository = app.trackRepository
        if (repository.storageMovePending()) return app.getString(R.string.widget_music_radar_storage_busy)
        val playback = app.playback
        val tracks = MusicRadarSelection.localTracks(repository.tracks.first())
        if (tracks.isEmpty()) return app.getString(R.string.widget_music_radar_empty_tracks)

        val queue: List<Track>
        val seed: Track
        val album: RadarAlbum?
        if (chooseAlbum) {
            val albumRepository = app.albumRepository
            val albums = MusicRadarSelection.albumQueues(albumRepository.albums.first(), albumRepository.memberships.first(), tracks)
            // Pick an album uniformly, not a track (which would bias toward larger albums).
            var selectedAlbum: RadarAlbum? = null
            for (candidate in MusicRadarSelection.randomOrder(albums) { it.id == playback.activeAlbumId.value }) {
                val verifiedQueue = candidate.tracks.filter { repository.isTrackAudioAvailable(it) }
                if (verifiedQueue.isNotEmpty()) {
                    selectedAlbum = candidate.copy(tracks = verifiedQueue)
                    break
                }
            }
            album = selectedAlbum ?: return app.getString(R.string.widget_music_radar_empty_albums)
            queue = album.tracks
            seed = queue.first()
        } else {
            album = null
            // Check actual audio readability, not just the cached Room isAvailable flag.
            // Failed candidates are removed from the queue for this tap; library rows stay untouched.
            val failed = mutableSetOf<String>()
            var selected: Track? = null
            for (candidate in MusicRadarSelection.randomOrder(tracks) { it.uri == playback.state.value.currentMediaId }) {
                if (repository.isTrackAudioAvailable(candidate)) { selected = candidate; break }
                failed += candidate.uri
            }
            seed = selected ?: return app.getString(R.string.widget_music_radar_empty_tracks)
            queue = tracks.filterNot { it.uri in failed }
        }
        if (repository.storageMovePending()) return app.getString(R.string.widget_music_radar_storage_busy)
        playback.connect()
        playback.controller.first { it != null }
        // Existing playback API preserves track settings, active album, playback preferences and queue persistence.
        if (album != null) playback.playAlbumTrack(album.id, seed, queue) else playback.playTrack(seed, queue)
        val outcome = playback.state.first { state ->
            state.currentMediaId == seed.uri && (state.isPlaying || state.playWhenReady || state.playbackError != null)
        }
        if (outcome.playbackError != null) return app.getString(R.string.widget_music_radar_retry)
        return (album?.title ?: seed.title).ifBlank { app.getString(R.string.widget_music_radar_queued) }
    }

    private fun update(context: Context, manager: AppWidgetManager, id: Int, status: String) {
        val views = RemoteViews(context.packageName, R.layout.widget_music_radar)
        views.setTextViewText(R.id.music_radar_status, status)
        views.setOnClickPendingIntent(R.id.music_radar_track, action(context, ACTION_TRACK, id))
        views.setOnClickPendingIntent(R.id.music_radar_album, action(context, ACTION_ALBUM, id))
        manager.updateAppWidget(id, views)
    }

    private fun action(context: Context, action: String, id: Int) = PendingIntent.getBroadcast(
        context, id, Intent(context, MusicRadarWidgetProvider::class.java).setAction(action)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        private val pressLock = Mutex()
        private const val ACTION_TRACK = "dev.noloquideus.nothingplayer.widget.RADAR_TRACK"
        private const val ACTION_ALBUM = "dev.noloquideus.nothingplayer.widget.RADAR_ALBUM"
    }
}