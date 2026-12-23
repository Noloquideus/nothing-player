package dev.noloquideus.nothingplayer.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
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
                Triple(R.layout.widget_wrapped, 250, listOf(R.id.wrapped_duration, R.id.wrapped_artist, R.id.wrapped_chart_empty)),
            )
            val density = context.resources.displayMetrics.density
            val output = File(context.cacheDir, "widget_qa").apply { mkdirs() }
            for ((layout, widthDp, controls) in previews) {
                val width = (widthDp * density).toInt()
                val height = (110 * density).toInt()
                val view = RemoteViews(context.packageName, layout).apply(context, FrameLayout(context))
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