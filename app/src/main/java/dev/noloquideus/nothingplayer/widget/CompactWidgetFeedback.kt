package dev.noloquideus.nothingplayer.widget

import android.content.Context
import android.os.SystemClock
import dev.noloquideus.nothingplayer.R

/** Per-instance transient feedback; main-thread access only. */
internal object CompactWidgetFeedback {
    private data class Entry(val icon: Int, val expiresAt: Long)
    private val entries = mutableMapOf<Int, Entry>()

    fun icon(id: Int): Int? {
        val entry = entries[id] ?: return null
        if (SystemClock.elapsedRealtime() >= entry.expiresAt) {
            entries.remove(id)
            return null
        }
        return entry.icon
    }

    fun show(context: Context, id: Int, playing: Boolean): Long {
        val expiry = SystemClock.elapsedRealtime() + 900L
        entries[id] = Entry(if (playing) R.drawable.widget_feedback_play else R.drawable.widget_feedback_pause, expiry)
        MusicControlWidgetProvider.refresh(context)
        return expiry
    }

    fun clear(context: Context, id: Int, expiry: Long) {
        if (entries[id]?.expiresAt == expiry) {
            entries.remove(id)
            MusicControlWidgetProvider.refresh(context)
        }
    }
}
