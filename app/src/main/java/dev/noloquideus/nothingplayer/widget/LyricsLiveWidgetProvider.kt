package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.media3.common.Player
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.data.AppDatabase
import dev.noloquideus.nothingplayer.lyrics.LrcLine
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicLong

/**
 * Show saved, timed lyrics for the actual Media3 position (including seeks and playback speed).
 * This widget does not start playback, fetch network lyrics, or run its own timer; the service's
 * existing widget clock supplies updates. No per-tick artwork decode or database access.
 */
class LyricsLiveWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        refresh(context, force = true) { pending.finish() }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    private data class Snapshot(
        val mediaId: String,
        val title: String,
        val artist: String,
        val playing: Boolean,
        val buffering: Boolean,
        val position: Long,
        val duration: Long,
    )

    private data class CachedLyrics(
        val mediaId: String,
        val lines: List<LrcLine>,
        val hasPlainText: Boolean,
        val loadedAt: Long,
    )

    private data class Frame(
        val header: String,
        val track: String,
        val current: String,
        val upcoming: String,
        val clock: String,
        val progress: Int,
    )

    companion object {
        private const val CACHE_TTL_MS = 15_000L
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val renderLock = Mutex()
        private val generation = AtomicLong()
        @Volatile private var latest: Snapshot? = null
        private var cachedLyrics: CachedLyrics? = null
        private var lastFrame: Frame? = null
        private var lastIds = intArrayOf()

        fun hasWidgets(context: Context): Boolean =
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, LyricsLiveWidgetProvider::class.java)).isNotEmpty()

        /** Must run on the player's application looper, just like WidgetStateStore.update. */
        fun publish(context: Context, player: Player) {
            if (!hasWidgets(context)) {
                latest = null
                return
            }
            val item = player.currentMediaItem
            latest = Snapshot(
                item?.mediaId.orEmpty(),
                player.mediaMetadata.title?.toString().orEmpty(),
                player.mediaMetadata.artist?.toString().orEmpty(),
                player.isPlaying,
                player.playWhenReady && player.playbackState == Player.STATE_BUFFERING,
                player.currentPosition.coerceAtLeast(0L),
                player.duration.coerceAtLeast(0L),
            )
            refresh(context)
        }

        fun stopped(context: Context) {
            latest = latest?.copy(playing = false, buffering = false)
            if (hasWidgets(context)) refresh(context)
        }

        /**
         * Runs also when the widget is added while paused or after reboot. The persisted state is
         * a cold snapshot, never presented as live playing until the service publishes a new one.
         */
        fun refresh(context: Context, force: Boolean = false, finish: () -> Unit = {}) {
            val app = context.applicationContext
            val sequence = generation.incrementAndGet()
            scope.launch {
                try {
                    renderLock.withLock {
                        if (sequence != generation.get()) return@withLock
                        val manager = AppWidgetManager.getInstance(app)
                        val ids = manager.getAppWidgetIds(ComponentName(app, LyricsLiveWidgetProvider::class.java))
                        if (ids.isEmpty()) {
                            cachedLyrics = null
                            lastFrame = null
                            lastIds = intArrayOf()
                            return@withLock
                        }
                        val state = latest ?: readColdSnapshot(app)
                        val lyrics = lyricsFor(app, state, force)
                        if (sequence != generation.get()) return@withLock
                        val frame = frame(app, state, lyrics)
                        // Skip useless updates while paused or when both text and progress are unchanged.
                        if (!force && frame == lastFrame && ids.contentEquals(lastIds)) return@withLock
                        val views = RemoteViews(app.packageName, R.layout.widget_lyrics_live)
                        views.setTextViewText(R.id.lyrics_live_header, frame.header)
                        views.setTextViewText(R.id.lyrics_live_track, frame.track)
                        views.setTextViewText(R.id.lyrics_live_current, frame.current)
                        views.setTextViewText(R.id.lyrics_live_next, frame.upcoming)
                        views.setTextViewText(R.id.lyrics_live_clock, frame.clock)
                        views.setProgressBar(R.id.lyrics_live_progress, 1000, frame.progress, false)
                        views.setOnClickPendingIntent(
                            R.id.lyrics_live_root,
                            PendingIntent.getActivity(app, 0,
                                Intent(app, MainActivity::class.java)
                                    .setAction("dev.noloquideus.nothingplayer.widget.OPEN_LYRICS")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE),
                        )
                        manager.updateAppWidget(ids, views)
                        lastFrame = frame
                        lastIds = ids
                    }
                } catch (error: Exception) {
                    android.util.Log.w("LyricsLiveWidget", "Could not render lyrics", error)
                } finally {
                    finish()
                }
            }
        }

        private fun readColdSnapshot(context: Context): Snapshot {
            val saved = WidgetStateStore(context).snapshot()
            val state = Snapshot(saved.mediaId, saved.title, saved.artist, false, false, saved.positionMs, saved.durationMs)
            saved.artwork?.recycle()
            return state
        }

        private suspend fun lyricsFor(context: Context, state: Snapshot, force: Boolean): CachedLyrics {
            val now = SystemClock.elapsedRealtime()
            cachedLyrics?.takeIf {
                it.mediaId == state.mediaId && !force && now - it.loadedAt < CACHE_TTL_MS
            }?.let { return it }

            // Media IDs for local playback are canonical library URIs. Remote/radio IDs are not
            // library keys and have no reliable synchronized-lyrics mapping; never show an unrelated
            // same-title song or fabricate an LRC for them.
            val track = if (state.mediaId.isNotBlank() && !state.mediaId.startsWith("remote:") &&
                !state.mediaId.startsWith("radio:")) {
                runCatching { AppDatabase.get(context).trackDao().getByUri(state.mediaId) }
                    .getOrNull()?.takeIf { it.deletedAt == null }
            } else null
            val raw = track?.let { it.lyricsLrc.ifBlank { it.lyrics } }.orEmpty()
            val parsed = LrcParser.parse(raw).takeIf { lines -> lines.any { it.text.isNotBlank() } }.orEmpty()
            return CachedLyrics(state.mediaId, parsed, !track?.lyrics.isNullOrBlank(), now)
                .also { cachedLyrics = it }
        }

        private fun frame(context: Context, state: Snapshot, lyrics: CachedLyrics): Frame {
            val cue = selectLyricsLiveCue(lyrics.lines, state.position)
            val playbackHeader = context.getString(when {
                state.playing -> R.string.widget_lyrics_live_playing
                state.buffering -> R.string.widget_lyrics_live_buffering
                else -> R.string.widget_lyrics_live_paused
            })
            val (header, current, upcoming) = when {
                state.mediaId.isBlank() -> Triple(
                    context.getString(R.string.widget_lyrics_live_title),
                    context.getString(R.string.widget_lyrics_live_empty),
                    context.getString(R.string.widget_lyrics_live_open_player),
                )
                lyrics.lines.isEmpty() -> Triple(
                    playbackHeader,
                    context.getString(if (lyrics.hasPlainText) R.string.widget_lyrics_live_untimed else R.string.widget_lyrics_live_unavailable),
                    context.getString(R.string.widget_lyrics_live_add_lrc),
                )
                else -> Triple(
                    playbackHeader,
                    cue.current ?: context.getString(if (cue.beforeFirst) R.string.widget_lyrics_live_intro else R.string.widget_lyrics_live_instrumental),
                    cue.next.orEmpty(),
                )
            }
            val track = listOf(state.title, state.artist).filter(String::isNotBlank).joinToString(" · ")
            val clock = if (state.duration > 0) "${formatLyricsClock(state.position)} / ${formatLyricsClock(state.duration)}"
            else if (state.mediaId.isNotBlank()) formatLyricsClock(state.position) else "—"
            return Frame(
                header, track, current, upcoming,
                clock, lyricsLiveProgress(state.position, state.duration),
            )
        }
    }
}

/** Blank timed cues are meaningful (instrumental breaks), not grounds for stale lyrics. */
internal data class LyricsLiveCue(val current: String?, val next: String?, val beforeFirst: Boolean)

internal fun selectLyricsLiveCue(lines: List<LrcLine>, positionMs: Long): LyricsLiveCue {
    val index = LrcParser.lineAt(lines, positionMs.coerceAtLeast(0L))
    val current = lines.getOrNull(index)?.text?.trim()?.takeIf(String::isNotEmpty)
    val next = (index + 1 until lines.size).asSequence()
        .map { lines[it].text.trim() }.firstOrNull(String::isNotEmpty)
    return LyricsLiveCue(current, next, index < 0 && lines.isNotEmpty())
}

internal fun lyricsLiveProgress(positionMs: Long, durationMs: Long): Int =
    if (durationMs <= 0L) 0 else (positionMs.coerceIn(0L, durationMs).toDouble() / durationMs * 1000).toInt()

private fun formatLyricsClock(value: Long): String {
    val seconds = value.coerceAtLeast(0L) / 1000L
    return "${seconds / 60L}:${(seconds % 60L).toString().padStart(2, '0')}"
}