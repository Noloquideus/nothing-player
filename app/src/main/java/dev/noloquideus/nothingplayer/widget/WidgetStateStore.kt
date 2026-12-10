package dev.noloquideus.nothingplayer.widget

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackState

class WidgetStateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun update(state: PlaybackState, track: Track?) {
        prefs.edit()
            .putString(KEY_TITLE, track?.title.orEmpty())
            .putString(KEY_ARTIST, track?.artist.orEmpty())
            .putBoolean(KEY_PLAYING, state.isPlaying)
            .putLong(KEY_POSITION, state.positionMs)
            .putLong(KEY_DURATION, state.durationMs)
            .putString(KEY_ARTWORK, track?.artwork?.let { Base64.encodeToString(it, Base64.NO_WRAP) })
            .apply()
    }

    fun snapshot() = Snapshot(
        title = prefs.getString(KEY_TITLE, null).orEmpty(),
        artist = prefs.getString(KEY_ARTIST, null).orEmpty(),
        playing = prefs.getBoolean(KEY_PLAYING, false),
        positionMs = prefs.getLong(KEY_POSITION, 0L),
        durationMs = prefs.getLong(KEY_DURATION, 0L),
        artwork = prefs.getString(KEY_ARTWORK, null)?.let { runCatching { BitmapFactory.decodeByteArray(Base64.decode(it, Base64.NO_WRAP), 0, Base64.decode(it, Base64.NO_WRAP).size) }.getOrNull() },
    )

    data class Snapshot(val title: String, val artist: String, val playing: Boolean, val positionMs: Long, val durationMs: Long, val artwork: android.graphics.Bitmap?)
    private companion object {
        const val PREFS = "widget_state"
        const val KEY_TITLE = "title"
        const val KEY_ARTIST = "artist"
        const val KEY_PLAYING = "playing"
        const val KEY_POSITION = "position"
        const val KEY_DURATION = "duration"
        const val KEY_ARTWORK = "artwork"
    }
}
