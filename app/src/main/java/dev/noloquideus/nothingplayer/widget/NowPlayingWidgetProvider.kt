package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R

open class NowPlayingWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = ids.forEach { update(context, manager, it) }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == WidgetActionReceiver.ACTION_PLAY_PAUSE || intent.action == WidgetActionReceiver.ACTION_NEXT) {
            AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, javaClass)).forEach { update(context, AppWidgetManager.getInstance(context), it) }
        }
    }

    protected open fun update(context: Context, manager: AppWidgetManager, id: Int) {
        val state = WidgetStateStore(context).snapshot()
        val views = RemoteViews(context.packageName, R.layout.widget_now_playing)
        views.setTextViewText(R.id.widget_title, state.title.ifBlank { "Nothing Player" })
        views.setTextViewText(R.id.widget_artist, state.artist.ifBlank { "Import music from Library" })
        views.setImageViewResource(R.id.widget_play, if (state.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        state.artwork?.let { views.setImageViewBitmap(R.id.widget_artwork, it) } ?: views.setImageViewResource(R.id.widget_artwork, R.drawable.ic_launcher)
        views.setOnClickPendingIntent(R.id.widget_play, broadcast(context, WidgetActionReceiver.ACTION_PLAY_PAUSE, id))
        views.setOnClickPendingIntent(R.id.widget_next, broadcast(context, WidgetActionReceiver.ACTION_NEXT, id))
        views.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        manager.updateAppWidget(id, views)
    }

    private fun broadcast(context: Context, action: String, id: Int) = PendingIntent.getBroadcast(context, id.hashCode() + action.hashCode(), Intent(context, WidgetActionReceiver::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}
