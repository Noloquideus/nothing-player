package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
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
        val expanded = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) >= 220
        val layout = if (expanded) R.layout.widget_audio_dna_expanded else R.layout.widget_audio_dna_compact
        val views = RemoteViews(context.packageName, layout)
        val bpm = profile?.takeIf { it.bpm > 0 && it.bpmConfidence >= 0.15f }?.bpm?.toString() ?: "—"
        val key = profile?.takeIf { it.musicalKey.isNotBlank() && it.keyConfidence >= 0.10f }?.musicalKey ?: "—"
        views.setTextViewText(R.id.dna_bpm, bpm)
        views.setTextViewText(R.id.dna_key, key)
        views.setTextViewText(R.id.dna_energy, profile?.let { "${it.energy}%" } ?: "—")
        if (expanded) {
            views.setTextViewText(R.id.dna_track_title, state.title)
            views.setTextViewText(R.id.dna_lufs, profile?.integratedLufsMeasured?.let { String.format(Locale.US, "%.1f", it) } ?: "—")
            views.setTextViewText(R.id.dna_bass, profile?.let { "BASS ${it.bass}%" } ?: "BASS —")
            views.setTextViewText(R.id.dna_brightness, profile?.let { "BRIGHT ${it.brightness}%" } ?: "BRIGHT —")
            views.setTextViewText(R.id.dna_dynamic, profile?.let { "DYN ${it.dynamic}%" } ?: "DYN —")
        }
        views.setImageViewBitmap(R.id.dna_waveform, WidgetArtwork.waveform(profile?.waveformBars().orEmpty(), state, expanded))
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
