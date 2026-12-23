package dev.noloquideus.nothingplayer.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.media3.common.Player
import java.io.ByteArrayOutputStream

class WidgetStateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun update(player: Player, refreshArtwork: Boolean = false) {
        playingInProcess = player.isPlaying
        val item = player.currentMediaItem
        val metadata = if (item != null) player.mediaMetadata else null
        val title = (metadata?.title ?: item?.mediaMetadata?.title)?.toString().orEmpty()
        val artist = (metadata?.artist ?: item?.mediaMetadata?.artist)?.toString().orEmpty()
        val mediaId = item?.mediaId.orEmpty()
        val artworkChanged = prefs.getString(KEY_MEDIA_ID, null) != mediaId ||
            prefs.getString(KEY_TITLE, null) != title || prefs.getString(KEY_ARTIST, null) != artist
        val edit = prefs.edit()
            .putString(KEY_MEDIA_ID, mediaId)
            .putString(KEY_TITLE, title)
            .putString(KEY_ARTIST, artist)
            .putBoolean(KEY_PLAYING, player.isPlaying)
            .putLong(KEY_POSITION, player.currentPosition.coerceAtLeast(0L))
            .putLong(KEY_DURATION, player.duration.coerceAtLeast(0L))
        if (artworkChanged || refreshArtwork) edit.putString(KEY_ARTWORK, (metadata?.artworkData ?: item?.mediaMetadata?.artworkData)?.let(::smallArtwork))
        edit.apply()
    }

    fun setStopped() { playingInProcess = false; prefs.edit().putBoolean(KEY_PLAYING, false).apply() }

    fun snapshot(includeArtwork: Boolean = true): Snapshot {
        val encoded = prefs.getString(KEY_ARTWORK, null)
        val artwork = encoded?.takeIf { includeArtwork }?.let {
            runCatching {
                val bytes = Base64.decode(it, Base64.NO_WRAP)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
        return Snapshot(
            mediaId = prefs.getString(KEY_MEDIA_ID, null).orEmpty(),
            title = prefs.getString(KEY_TITLE, null).orEmpty(),
            artist = prefs.getString(KEY_ARTIST, null).orEmpty(),
            playing = playingInProcess && prefs.getBoolean(KEY_PLAYING, false),
            positionMs = prefs.getLong(KEY_POSITION, 0L),
            durationMs = prefs.getLong(KEY_DURATION, 0L),
            artwork = artwork,
            artworkRevision = encoded?.hashCode(),
        )
    }

    data class Snapshot(val mediaId: String, val title: String, val artist: String, val playing: Boolean, val positionMs: Long, val durationMs: Long, val artwork: Bitmap?, val artworkRevision: Int? = null)

    private fun smallArtwork(bytes: ByteArray): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 256) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return@runCatching null
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 78, output)
        bitmap.recycle()
        Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    private companion object {
        // A persisted playing flag is not proof of a surviving playback service after process death.
        @Volatile private var playingInProcess = false
        const val PREFS = "widget_state"
        const val KEY_MEDIA_ID = "media_id"
        const val KEY_TITLE = "title"
        const val KEY_ARTIST = "artist"
        const val KEY_PLAYING = "playing"
        const val KEY_POSITION = "position"
        const val KEY_DURATION = "duration"
        const val KEY_ARTWORK = "artwork"
    }
}
