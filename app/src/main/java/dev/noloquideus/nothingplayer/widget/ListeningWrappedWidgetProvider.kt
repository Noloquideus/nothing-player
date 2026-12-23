package dev.noloquideus.nothingplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import androidx.room.withTransaction
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import kotlin.math.max

/** Actual persisted listening duration per local day; no audio capture or synthetic activity. */
class ListeningWrappedWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                renderLock.withLock {
                    val views = RemoteViews(app.packageName, R.layout.widget_wrapped)
                    views.setOnClickPendingIntent(R.id.wrapped_widget_root, PendingIntent.getActivity(
                        app, 89001, Intent(app, MainActivity::class.java)
                            .setAction(ACTION_OPEN_WRAPPED)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ))
                    val model = runCatching {
                        val day = LocalDate.now().toEpochDay()
                        val db = AppDatabase.get(app)
                        db.withTransaction {
                            ListeningWrappedWidgetModel.today(day, db.listeningDayDao().getForDay(day), db.listeningHourDao().getForDay(day))
                        }
                    }.onFailure { Log.w(TAG, "Could not query local listening history", it) }.getOrNull()
                    if (model == null) {
                        views.setTextViewText(R.id.wrapped_duration, "—")
                        views.setTextViewText(R.id.wrapped_artist, app.getString(R.string.widget_wrapped_unavailable))
                        views.setViewVisibility(R.id.wrapped_chart, View.GONE)
                        views.setViewVisibility(R.id.wrapped_chart_empty, View.VISIBLE)
                        views.setTextViewText(R.id.wrapped_chart_empty, app.getString(R.string.widget_wrapped_unavailable))
                    } else {
                        views.setTextViewText(R.id.wrapped_duration, formatTime(app, model.playedMs))
                        views.setTextViewText(R.id.wrapped_artist, model.topArtist ?: app.getString(R.string.widget_wrapped_no_artist))
                        views.setViewVisibility(R.id.wrapped_chart, if (model.hasHourlyData) View.VISIBLE else View.GONE)
                        views.setViewVisibility(R.id.wrapped_chart_empty, if (model.hasHourlyData) View.GONE else View.VISIBLE)
                        views.setTextViewText(R.id.wrapped_chart_empty, app.getString(
                            if (model.playedMs > 0L) R.string.widget_wrapped_no_hour_history else R.string.widget_wrapped_empty,
                        ))
                        if (model.hasHourlyData) views.setImageViewBitmap(R.id.wrapped_chart, renderChart(model.hours))
                        views.setContentDescription(R.id.wrapped_chart, chartDescription(app, model.hours))
                    }
                    manager.updateAppWidget(ids, views)
                }
            } catch (error: Exception) {
                Log.w(TAG, "Could not update widget", error)
            } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in CLOCK_ACTIONS) {
            val manager = AppWidgetManager.getInstance(context)
            onUpdate(context, manager, manager.getAppWidgetIds(ComponentName(context, ListeningWrappedWidgetProvider::class.java)))
        } else super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_OPEN_WRAPPED = "dev.noloquideus.nothingplayer.widget.OPEN_WRAPPED"
        val openRequest = MutableStateFlow(false)
        private const val TAG = "ListeningWrappedWidget"
        private const val REFRESH_INTERVAL_MS = 30_000L
        private val CLOCK_ACTIONS = setOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)
        private val renderLock = Mutex()
        private val handler = Handler(Looper.getMainLooper())
        private var lastRefresh = -REFRESH_INTERVAL_MS
        private var queuedRefresh: Runnable? = null

        /** Called only after committed listening writes. Coalesce bursts without starving updates. */
        fun refresh(context: Context, immediate: Boolean = false) {
            val app = context.applicationContext
            handler.post {
                if (queuedRefresh != null && !immediate) return@post
                queuedRefresh?.let(handler::removeCallbacks)
                val runnable = Runnable {
                    queuedRefresh = null
                    lastRefresh = SystemClock.elapsedRealtime()
                    val manager = AppWidgetManager.getInstance(app)
                    val ids = manager.getAppWidgetIds(ComponentName(app, ListeningWrappedWidgetProvider::class.java))
                    if (ids.isNotEmpty()) app.sendBroadcast(Intent(app, ListeningWrappedWidgetProvider::class.java)
                        .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
                }
                val delay = if (immediate) 0L else (REFRESH_INTERVAL_MS - (SystemClock.elapsedRealtime() - lastRefresh)).coerceAtLeast(0L)
                queuedRefresh = runnable
                handler.postDelayed(runnable, delay)
            }
        }
    }
}

private fun formatTime(context: Context, ms: Long): String {
    val total = ms.coerceAtLeast(0L)
    val minutes = total / 60_000L
    return when {
        minutes >= 60 -> context.getString(R.string.widget_wrapped_duration_hm, minutes / 60, minutes % 60)
        minutes > 0 -> context.getString(R.string.widget_wrapped_duration_m, minutes)
        else -> context.getString(R.string.widget_wrapped_duration_s, total / 1_000L)
    }
}

private fun chartDescription(context: Context, hours: List<Long>): String {
    val active = hours.mapIndexedNotNull { hour, ms ->
        if (ms > 0L) context.getString(R.string.widget_wrapped_hour_detail, hour, formatTime(context, ms)) else null
    }
    return if (active.isEmpty()) context.getString(R.string.widget_wrapped_no_hour_history)
    else context.getString(R.string.widget_wrapped_chart_description, active.joinToString(", "))
}

/** 24 honest relative-height bars; the highest observed hour is full-height. */
internal fun renderChart(hours: List<Long>): Bitmap {
    val width = 300
    val height = 66
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val baseline = height - 2f
    val maxBar = height - 5f
    val cell = width / 24f
    val peak = hours.take(24).maxOrNull()?.coerceAtLeast(1L) ?: 1L
    repeat(24) { hour ->
        val ms = hours.getOrElse(hour) { 0L }.coerceAtLeast(0L)
        val left = hour * cell + 2f
        val right = (hour + 1) * cell - 2f
        paint.color = Color.rgb(46, 46, 46)
        canvas.drawRoundRect(left, 2f, right, baseline, 2f, 2f, paint)
        if (ms > 0L) {
            val bar = max(3f, maxBar * (ms.toDouble() / peak.toDouble()).toFloat())
            paint.color = Color.rgb(229, 29, 42)
            canvas.drawRoundRect(left, baseline - bar, right, baseline, 2f, 2f, paint)
        }
    }
    return bitmap
}