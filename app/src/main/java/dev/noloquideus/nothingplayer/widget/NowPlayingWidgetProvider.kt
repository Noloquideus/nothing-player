package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R

open class NowPlayingWidgetProvider : AppWidgetProvider() {
    protected open val layoutId = R.layout.widget_now_playing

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
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val selectedLayout = when {
            width >= 220 && height >= 170 -> R.layout.widget_now_playing_expanded
            width >= 220 -> R.layout.widget_now_playing_large
            width > 0 -> R.layout.widget_now_playing
            else -> layoutId
        }
        val views = RemoteViews(context.packageName, selectedLayout)
        views.setTextViewText(R.id.widget_title, state.title.ifBlank { context.getString(R.string.app_name) })
        views.setTextViewText(R.id.widget_artist, state.artist.ifBlank { context.getString(R.string.widget_empty_artist) })
        views.setImageViewResource(R.id.widget_play, if (state.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        if (state.artwork != null) {
            views.setImageViewBitmap(R.id.widget_backdrop, state.artwork)
            views.setImageViewBitmap(R.id.widget_artwork, state.artwork)
        } else {
            views.setImageViewResource(R.id.widget_backdrop, R.drawable.artwork_placeholder)
            views.setImageViewResource(R.id.widget_artwork, R.drawable.artwork_placeholder)
        }
        if (selectedLayout != R.layout.widget_now_playing) {
            views.setOnClickPendingIntent(R.id.widget_previous, broadcast(context, WidgetActionReceiver.ACTION_PREVIOUS, id))
        }
        views.setOnClickPendingIntent(R.id.widget_play, broadcast(context, WidgetActionReceiver.ACTION_PLAY_PAUSE, id))
        views.setOnClickPendingIntent(R.id.widget_next, broadcast(context, WidgetActionReceiver.ACTION_NEXT, id))
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        if (selectedLayout == R.layout.widget_now_playing_expanded) {
            val duration = state.durationMs.coerceIn(1L, Int.MAX_VALUE.toLong()).toInt()
            views.setProgressBar(R.id.widget_progress, duration, state.positionMs.coerceIn(0L, duration.toLong()).toInt(), false)
            views.setTextViewText(R.id.widget_position, format(state.positionMs))
            views.setTextViewText(R.id.widget_duration, format(state.durationMs))
        }
        manager.updateAppWidget(id, views)
    }

    private fun broadcast(context: Context, action: String, id: Int) = PendingIntent.getBroadcast(context, 31 * id + action.hashCode(), Intent(context, WidgetActionReceiver::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun format(value: Long) = "%d:%02d".format(value / 60_000L, (value / 1_000L) % 60L)
}
