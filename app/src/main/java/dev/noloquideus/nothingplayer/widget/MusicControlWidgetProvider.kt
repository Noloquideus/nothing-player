package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R

/** One resizable control widget: compact at 2x2, artwork-led at 4x2 and larger. */
class MusicControlWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val state = WidgetStateStore(context).snapshot()
        ids.forEach { update(context, manager, it, state) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        update(context, manager, appWidgetId, WidgetStateStore(context).snapshot())
    }

    private fun update(context: Context, manager: AppWidgetManager, id: Int, state: WidgetStateStore.Snapshot) {
        val options = manager.getAppWidgetOptions(id)
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val expanded = width >= 220
        val layout = if (expanded) R.layout.widget_control_expanded else R.layout.widget_control_compact
        val views = RemoteViews(context.packageName, layout)
        val artwork = state.artwork
        if (artwork != null) {
            views.setImageViewBitmap(R.id.widget_backdrop, artwork)
        } else {
            views.setImageViewResource(R.id.widget_backdrop, R.drawable.artwork_placeholder)
        }
        if (expanded) {
            views.setTextViewText(R.id.widget_title, state.title.ifBlank { context.getString(R.string.app_name) })
            views.setTextViewText(R.id.widget_artist, state.artist.ifBlank { context.getString(R.string.widget_empty_artist) })
            if (artwork != null) views.setImageViewBitmap(R.id.widget_artwork, artwork)
            else views.setImageViewResource(R.id.widget_artwork, R.drawable.artwork_placeholder)
            views.setImageViewResource(R.id.widget_play, if (state.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
            views.setOnClickPendingIntent(R.id.widget_previous, action(context, WidgetActionReceiver.ACTION_PREVIOUS, id))
            views.setOnClickPendingIntent(R.id.widget_play, action(context, WidgetActionReceiver.ACTION_PLAY_PAUSE, id))
            views.setOnClickPendingIntent(R.id.widget_next, action(context, WidgetActionReceiver.ACTION_NEXT, id))
            views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            val duration = state.durationMs.coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
            views.setProgressBar(R.id.widget_progress, duration, state.positionMs.coerceIn(0L, duration.toLong()).toInt(), false)
            views.setTextViewText(R.id.widget_position, format(state.positionMs))
            views.setTextViewText(R.id.widget_duration, format(state.durationMs))
        } else {
            views.setOnClickPendingIntent(R.id.widget_root, action(context, WidgetActionReceiver.ACTION_COMPACT_TOGGLE, id))
            views.setContentDescription(R.id.widget_root, context.getString(R.string.widget_play_pause))
            val feedback = CompactWidgetFeedback.icon(id)
            views.setViewVisibility(R.id.widget_feedback_icon, if (feedback == null) android.view.View.GONE else android.view.View.VISIBLE)
            if (feedback != null) views.setImageViewResource(R.id.widget_feedback_icon, feedback)
        }
        manager.updateAppWidget(id, views)
    }

    private fun action(context: Context, action: String, id: Int) = PendingIntent.getBroadcast(context, id * 31 + action.hashCode(), Intent(context, WidgetActionReceiver::class.java).setAction(action).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun format(value: Long) = "%d:%02d".format(value / 60_000L, (value / 1_000L) % 60L)

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(android.content.ComponentName(context, MusicControlWidgetProvider::class.java))
            if (ids.isNotEmpty()) context.sendBroadcast(Intent(context, MusicControlWidgetProvider::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
}
