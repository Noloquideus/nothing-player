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
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.MainActivity
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.data.AppDatabase
import dev.noloquideus.nothingplayer.data.ListeningDayEntity
import dev.noloquideus.nothingplayer.data.ListeningPeriod
import dev.noloquideus.nothingplayer.data.ListeningStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class ListeningStatsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val database = AppDatabase.get(context)
                val rows = database.listeningDayDao().getAll()
                val totals = database.trackDao().listeningTotals()
                ids.forEach { id -> update(context, manager, id, rows, totals.milliseconds, totals.plays, totals.tracks) }
            } finally { pending.finish() }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, appWidgetId, newOptions)
        onUpdate(context, manager, intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, ids: IntArray) {
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        ids.forEach { edit.remove("period_$it") }
        edit.apply()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_PERIOD) return
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getInt("period_$id", 0)
        val period = intent.getIntExtra(EXTRA_PERIOD, -1).takeIf { it in 0..3 } ?: (current + 1) % 4
        prefs.edit().putInt("period_$id", period).apply()
        onUpdate(context, AppWidgetManager.getInstance(context), intArrayOf(id))
    }

    private fun update(context: Context, manager: AppWidgetManager, id: Int, rows: List<ListeningDayEntity>, allMs: Long, allPlays: Int, allTracks: Int) {
        val options = manager.getAppWidgetOptions(id)
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val layout = when {
            width >= 220 && height >= 170 -> R.layout.widget_stats_expanded
            width >= 220 -> R.layout.widget_stats_medium
            else -> R.layout.widget_stats_compact
        }
        val periodIndex = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("period_$id", 0)
        val today = LocalDate.now()
        val selected = when (periodIndex) {
            1 -> ListeningStats.week(rows, today)
            2 -> ListeningStats.month(rows, today)
            3 -> ListeningStats.year(rows, today.year)
            else -> rows
        }
        val period = ListeningPeriod.from(selected)
        val time = if (periodIndex == 0) maxOf(period.milliseconds, allMs) else period.milliseconds
        val plays = if (periodIndex == 0) maxOf(period.plays, allPlays) else period.plays
        val uniqueTracks = if (periodIndex == 0) maxOf(period.tracks, allTracks) else period.tracks
        val views = RemoteViews(context.packageName, layout)
        views.setTextViewText(R.id.stat_time, ListeningStats.formatTime(time))
        views.setTextViewText(R.id.stat_period, PERIODS[periodIndex])
        views.setImageViewBitmap(R.id.stat_chart, chart(selected, periodIndex, today))
        if (layout != R.layout.widget_stats_compact) {
            views.setTextViewText(R.id.stat_tracks, uniqueTracks.toString())
            views.setTextViewText(R.id.stat_plays, plays.toString())
            listOf(R.id.stat_tab_all, R.id.stat_tab_week, R.id.stat_tab_month, R.id.stat_tab_year).forEachIndexed { index, viewId ->
                views.setTextColor(viewId, if (index == periodIndex) Color.WHITE else Color.LTGRAY)
                views.setOnClickPendingIntent(viewId, periodIntent(context, id, index))
            }
        }
        views.setOnClickPendingIntent(R.id.stat_period, periodIntent(context, id, -1))
        views.setOnClickPendingIntent(R.id.stat_root, PendingIntent.getActivity(context, id + 50000, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        manager.updateAppWidget(id, views)
    }

    private fun periodIntent(context: Context, id: Int, period: Int) = PendingIntent.getBroadcast(
        context, id * 10 + period + 1,
        Intent(context, ListeningStatsWidgetProvider::class.java).setAction(ACTION_PERIOD)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).putExtra(EXTRA_PERIOD, period),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun chart(rows: List<ListeningDayEntity>, period: Int, today: LocalDate): Bitmap {
        val values = when (period) {
            1 -> (0..6).map { offset -> rows.filter { it.day == today.minusDays((6 - offset).toLong()).toEpochDay() }.sumOf { it.playedMs } }
            2 -> (1..today.lengthOfMonth()).map { day -> rows.filter { LocalDate.ofEpochDay(it.day).dayOfMonth == day }.sumOf { it.playedMs } }
            3 -> (1..12).map { month -> rows.filter { LocalDate.ofEpochDay(it.day).monthValue == month }.sumOf { it.playedMs } }
            else -> (0..11).map { offset ->
                val month = today.minusMonths((11 - offset).toLong())
                rows.filter { LocalDate.ofEpochDay(it.day).year == month.year && LocalDate.ofEpochDay(it.day).monthValue == month.monthValue }.sumOf { it.playedMs }
            }
        }
        val bitmap = Bitmap.createBitmap(480, 100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val peak = values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        values.forEachIndexed { x, value ->
            val filled = ((value.toFloat() / peak) * 9).toInt().coerceAtLeast(if (value > 0) 1 else 0)
            for (y in 0 until 9) {
                paint.color = if (y < filled) Color.rgb(255, 57, 51) else Color.rgb(65, 65, 65)
                canvas.drawCircle((x + 0.5f) * 480f / values.size, 95f - y * 10f, 3f, paint)
            }
        }
        return bitmap
    }

    companion object {
        private const val PREFS = "listening_stats_widgets"
        private const val ACTION_PERIOD = "dev.noloquideus.nothingplayer.widget.STATS_PERIOD"
        private const val EXTRA_PERIOD = "period"
        private val PERIODS = arrayOf("ВСЕГО", "НЕДЕЛЯ", "МЕСЯЦ", "ГОД")

        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ListeningStatsWidgetProvider::class.java))
            if (ids.isNotEmpty()) context.sendBroadcast(Intent(context, ListeningStatsWidgetProvider::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }
    }
}
