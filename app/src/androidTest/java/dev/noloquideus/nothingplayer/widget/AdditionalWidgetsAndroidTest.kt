package dev.noloquideus.nothingplayer.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import dev.noloquideus.nothingplayer.R
import java.io.File
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdditionalWidgetsAndroidTest {
    @Test fun allFourProvidersAreRegisteredWithRequestedDefaultSizes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val providers = AppWidgetManager.getInstance(context).installedProviders.associateBy { it.provider }
        val expected = listOf(
            DspQuickWidgetProvider::class.java to 2,
            LyricsLiveWidgetProvider::class.java to 4,
            MusicRadarWidgetProvider::class.java to 2,
            ListeningWrappedWidgetProvider::class.java to 4,
        )
        expected.forEach { (clazz, width) ->
            val component = ComponentName(context, clazz)
            val provider = requireNotNull(providers[component]) { "Missing widget ${clazz.simpleName}" }
            assertEquals(clazz.simpleName, width, provider.targetCellWidth)
            assertEquals(clazz.simpleName, 2, provider.targetCellHeight)
            assertFalse(context.packageManager.getReceiverInfo(component, 0).exported)
        }
        assertFalse(context.packageManager.getActivityInfo(ComponentName(context, DspQuickWidgetActivity::class.java), 0).exported)
    }

    @Test fun widgetLayoutsInflateAndShowControlsAtMinimumSizes() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.runOnMainSync {
            val previews = listOf(
                Triple(R.layout.widget_dsp_quick, 110, listOf(R.id.dsp_quick_first, R.id.dsp_quick_second, R.id.dsp_quick_pure)),
                Triple(R.layout.widget_lyrics_live, 250, listOf(R.id.lyrics_live_current, R.id.lyrics_live_next, R.id.lyrics_live_progress)),
                Triple(R.layout.widget_music_radar, 110, listOf(R.id.music_radar_track, R.id.music_radar_album)),
                Triple(R.layout.widget_wrapped, 250, listOf(R.id.wrapped_duration, R.id.wrapped_artist, R.id.wrapped_chart)),
                Triple(R.layout.widget_vinyl, 110, listOf(R.id.vinyl_play, R.id.vinyl_artwork, R.id.vinyl_position)),
            )
            val density = context.resources.displayMetrics.density
            val output = File(context.cacheDir, "widget_qa").apply { mkdirs() }
            for ((layout, widthDp, controls) in previews) {
                val width = (widthDp * density).toInt()
                val height = (110 * density).toInt()
                val views = RemoteViews(context.packageName, layout)
                // Synthetic, non-user data for representative visual preview.
                when (layout) {
                    R.layout.widget_dsp_quick -> {
                        views.setTextViewText(R.id.dsp_quick_first, "● " + context.getString(R.string.dsp_quick_headphones))
                        views.setTextColor(R.id.dsp_quick_first, Color.rgb(255, 68, 61))
                    }
                    R.layout.widget_lyrics_live -> {
                        views.setTextViewText(R.id.lyrics_live_header, "LYRICS LIVE")
                        views.setTextViewText(R.id.lyrics_live_track, "Demo track · Demo artist")
                        views.setTextViewText(R.id.lyrics_live_current, "Feel the rhythm of the night")
                        views.setTextViewText(R.id.lyrics_live_next, "The world is moving in time")
                        views.setTextViewText(R.id.lyrics_live_clock, "1:24 / 3:10")
                        views.setProgressBar(R.id.lyrics_live_progress, 1000, 440, false)
                    }
                    R.layout.widget_wrapped -> {
                        views.setTextViewText(R.id.wrapped_duration, "1 h 24 m")
                        views.setTextViewText(R.id.wrapped_artist, "Demo artist")
                        views.setViewVisibility(R.id.wrapped_chart_empty, View.GONE)
                        views.setViewVisibility(R.id.wrapped_chart, View.VISIBLE)
                        views.setImageViewBitmap(R.id.wrapped_chart, renderChart(List(24) { hour -> if (hour < 6) 0L else ((hour * 71L) % 17L) * 60_000L }))
                    }
                    R.layout.widget_vinyl -> {
                        views.setImageViewBitmap(R.id.vinyl_artwork, renderVinylDisc(null, 160))
                        VinylWidgetProvider.updateTime(views, 84_000, 190_000)
                    }
                }
                val view = views.apply(context, FrameLayout(context))
                view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                view.layout(0, 0, width, height)
                for (id in controls) {
                    val control = requireNotNull(view.findViewById<View>(id))
                    assertEquals(View.VISIBLE, control.visibility)
                    assertTrue("Control $id must have nonzero size", control.width > 0 && control.height > 0)
                }
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(bitmap))
                    File(output, context.resources.getResourceEntryName(layout) + ".png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                } finally { bitmap.recycle() }
            }
        }
    }
}