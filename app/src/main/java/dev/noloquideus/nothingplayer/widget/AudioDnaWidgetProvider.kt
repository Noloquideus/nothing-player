package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

/** Small, read-only snapshot of the current track's persisted Audio DNA profile. */
class AudioDnaWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val state = WidgetStateStore(context).snapshot()
                val profile = state.mediaId.takeIf { it.isNotBlank() }?.let { AppDatabase.get(context).audioDnaDao().get(it) }
                ids.forEach { id -> update(context, manager, id, state, profile) }
            } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    private fun update(context: Context, manager: AppWidgetManager, id: Int, state: WidgetStateStore.Snapshot, profile: dev.noloquideus.nothingplayer.dna.AudioDnaEntity?) {
        val options = manager.getAppWidgetOptions(id)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val expanded = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) >= 280 && height >= 140
        val layout = if (expanded) R.layout.widget_audio_dna_expanded else R.layout.widget_audio_dna_compact
        val views = RemoteViews(context.packageName, layout)
        if (!expanded) {
            val showDetails = height >= 125
            views.setViewVisibility(R.id.dna_track_artist, if (showDetails) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.dna_traits_row, if (showDetails) View.VISIBLE else View.GONE)
        }
        views.setTextViewText(R.id.dna_track_title, state.title.ifBlank { context.getString(R.string.app_name) })
        views.setTextViewText(R.id.dna_track_artist, state.artist.ifBlank { context.getString(R.string.widget_empty_artist) })
        if (profile == null) {
            views.setTextViewText(R.id.dna_status, "OPEN TRACK TO ANALYZE")
            views.setTextViewText(R.id.dna_bpm, "BPM —")
            views.setTextViewText(R.id.dna_key, "KEY —")
            views.setTextViewText(R.id.dna_lufs, "LUFS —")
            views.setTextViewText(R.id.dna_energy, "ENERGY —")
            views.setTextViewText(R.id.dna_bass, "BASS —")
            views.setTextViewText(R.id.dna_glyph, "GLYPH —")
        } else {
            val bpm = if (profile.bpm > 0 && profile.bpmConfidence >= 0.15f) profile.bpm.toString() else "Unknown"
            val key = if (profile.musicalKey.isBlank() || profile.keyConfidence < 0.10f) "Unknown" else profile.musicalKey
            val lufs = profile.integratedLufsMeasured?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
            val glyph = when {
                profile.bass >= 70 -> "BASS PULSE"
                profile.energy >= 70 -> "BEAT"
                else -> "WAVE"
            }
            views.setTextViewText(R.id.dna_status, "ANALYSIS v${profile.analysisVersion}")
            views.setTextViewText(R.id.dna_bpm, "BPM $bpm")
            views.setTextViewText(R.id.dna_key, "KEY $key")
            views.setTextViewText(R.id.dna_lufs, "LUFS $lufs")
            views.setTextViewText(R.id.dna_energy, "ENERGY ${profile.energy}%")
            views.setTextViewText(R.id.dna_bass, "BASS ${profile.bass}%")
            views.setTextViewText(R.id.dna_glyph, "GLYPH $glyph")
        }
        views.setOnClickPendingIntent(R.id.dna_widget_root, PendingIntent.getActivity(
            context, id + 70000, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        ))
        manager.updateAppWidget(id, views)
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, AudioDnaWidgetProvider::class.java))
            if (ids.isNotEmpty()) context.sendBroadcast(Intent(context, AudioDnaWidgetProvider::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
}
