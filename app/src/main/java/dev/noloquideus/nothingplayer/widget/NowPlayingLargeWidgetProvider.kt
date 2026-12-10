package dev.noloquideus.nothingplayer.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.R

class NowPlayingLargeWidgetProvider : NowPlayingWidgetProvider() {
    override fun update(context: Context, manager: AppWidgetManager, id: Int) {
        val state = WidgetStateStore(context).snapshot()
        val views = RemoteViews(context.packageName, R.layout.widget_now_playing_large)
        views.setTextViewText(R.id.widget_title, state.title.ifBlank { "Nothing Player" })
        views.setTextViewText(R.id.widget_artist, state.artist.ifBlank { "Import music from Library" })
        views.setTextViewText(R.id.widget_position, format(state.positionMs))
        views.setTextViewText(R.id.widget_duration, format(state.durationMs))
        views.setProgressBar(R.id.widget_progress, state.durationMs.coerceAtLeast(1L).toInt(), state.positionMs.coerceAtMost(state.durationMs).toInt(), false)
        state.artwork?.let { views.setImageViewBitmap(R.id.widget_artwork, it) } ?: views.setImageViewResource(R.id.widget_artwork, R.drawable.ic_launcher)
        views.setImageViewResource(R.id.widget_play, if (state.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        views.setOnClickPendingIntent(R.id.widget_play, broadcast(context, WidgetActionReceiver.ACTION_PLAY_PAUSE, id))
        views.setOnClickPendingIntent(R.id.widget_next, broadcast(context, WidgetActionReceiver.ACTION_NEXT, id))
        manager.updateAppWidget(id, views)
    }

    private fun format(value: Long) = "%d:%02d".format(value / 60_000L, (value / 1_000L) % 60L)
    private fun broadcast(context: Context, action: String, id: Int) = android.app.PendingIntent.getBroadcast(context, id.hashCode() + action.hashCode(), android.content.Intent(context, WidgetActionReceiver::class.java).setAction(action), android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
}
