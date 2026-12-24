package dev.noloquideus.nothingplayer.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.noloquideus.nothingplayer.recognition.RecognitionButtonStyle
import dev.noloquideus.nothingplayer.ui.theme.DesignTheme
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecognitionWidgetAndroidTest {
    @Test fun allSixStylesRenderDifferentArtworkAndThemeChangesPixels() {
        val theme = DesignTheme()
        val artwork = RecognitionButtonStyle.entries.map { style ->
            val bitmap = renderRecognitionWidget(style, theme)
            try {
                assertEquals(256, bitmap.width)
                assertEquals(256, bitmap.height)
                assertEquals(0, bitmap.getPixel(0, 0) ushr 24)
                IntArray(256 * 256).also { bitmap.getPixels(it, 0, 256, 0, 0, 256, 256) }.contentHashCode()
            } finally { bitmap.recycle() }
        }
        assertEquals(6, artwork.toSet().size)
        val updated = renderRecognitionWidget(RecognitionButtonStyle.MATRIX, theme.copy(accentArgb = 0xFF00FF00L))
        try {
            val pixels = IntArray(256 * 256).also { updated.getPixels(it, 0, 256, 0, 0, 256, 256) }
            assertNotEquals(artwork.first(), pixels.contentHashCode())
        } finally { updated.recycle() }
    }

    @Test fun widgetIsRegisteredAsTwoByTwoAndTapGatewayIsNotExported() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val component = ComponentName(context, RecognitionWidgetProvider::class.java)
        val provider = AppWidgetManager.getInstance(context).installedProviders.firstOrNull { it.provider == component }
        assertNotNull(provider)
        assertEquals(2, provider!!.targetCellWidth)
        assertEquals(2, provider.targetCellHeight)
        assertEquals(0, provider.updatePeriodMillis)
        val info = context.packageManager.getActivityInfo(ComponentName(context, RecognitionWidgetActivity::class.java), 0)
        assertFalse(info.exported)
    }
    @Test fun widgetServiceIsPrivateAndUsesMicrophoneForegroundType() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager.getServiceInfo(ComponentName(context, RecognitionWidgetService::class.java), 0)
        assertFalse(info.exported)
        assertEquals(android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE, info.foregroundServiceType)
        val tap = recognitionWidgetTap(context, WidgetRecognitionState())
        val permission = context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
        assertEquals(permission, tap.isForegroundService)
        assertEquals(!permission, tap.isActivity)
        assertTrue(recognitionWidgetTap(context, WidgetRecognitionState(WidgetRecognitionPhase.LISTENING)).isService)
    }

    @Test fun resultAndActiveStateRenderInWidgetItself() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.runOnMainSync {
            val views = android.widget.RemoteViews(context.packageName, dev.noloquideus.nothingplayer.R.layout.widget_recognition)
            bindRecognitionWidget(context, views, WidgetRecognitionState.found("Demo track", "Demo artist"))
            val view = views.apply(context, android.widget.FrameLayout(context))
            assertEquals("Demo track", view.findViewById<android.widget.TextView>(dev.noloquideus.nothingplayer.R.id.recognition_widget_status).text.toString())
            assertEquals("Demo artist", view.findViewById<android.widget.TextView>(dev.noloquideus.nothingplayer.R.id.recognition_widget_detail).text.toString())
            assertEquals(android.view.View.VISIBLE, view.findViewById<android.view.View>(dev.noloquideus.nothingplayer.R.id.recognition_widget_panel).visibility)
        }
    }
    @Test fun launcherAnimationCyclesWithoutAppUpdatesAndStopsOnResult() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity = instrumentation.startActivitySync(android.content.Intent().setClassName(context.packageName,
            "dev.noloquideus.nothingplayer.widget.VinylWidgetTestHostActivity").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        val plan = requireNotNull(RecognitionAnimationPlan.create(3000, 1260L * 2800))
        assertEquals(72, plan.frames)
        assertTrue(plan.bytes <= 7L * 1024 * 1024)
        val state = WidgetRecognitionState(WidgetRecognitionPhase.LISTENING, level = .65f)
        val original = animatedRecognitionViews(context, RecognitionButtonStyle.MATRIX, DesignTheme(), state, plan)
        val parcel = android.os.Parcel.obtain()
        val transmitted = try {
            original.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            android.widget.RemoteViews.CREATOR.createFromParcel(parcel)
        } finally { parcel.recycle() }
        try {
            lateinit var flipper: android.widget.ViewFlipper
            instrumentation.runOnMainSync {
                val box = android.widget.FrameLayout(activity)
                val root = transmitted.apply(activity, box)
                val side = (140 * context.resources.displayMetrics.density).toInt()
                box.addView(root, android.widget.FrameLayout.LayoutParams(side, side, android.view.Gravity.CENTER))
                activity.setContentView(box)
                flipper = root.findViewById(dev.noloquideus.nothingplayer.R.id.recognition_widget_flipper)
                assertEquals(plan.frames, flipper.childCount)
                assertEquals(plan.intervalMs, flipper.flipInterval)
                assertNull(root.findViewById<android.view.View>(dev.noloquideus.nothingplayer.R.id.recognition_widget_status))
            }
            instrumentation.waitForIdleSync()
            var first = 0
            instrumentation.runOnMainSync { assertTrue(flipper.isFlipping); first = flipper.displayedChild }
            android.os.SystemClock.sleep(350)
            instrumentation.runOnMainSync {
                val advance = (flipper.displayedChild - first + plan.frames) % plan.frames
                assertTrue("Expected several frames in 350 ms, without any update", advance >= 2)
                val result = android.widget.RemoteViews(context.packageName, dev.noloquideus.nothingplayer.R.layout.widget_recognition)
                bindRecognitionWidget(context, result, WidgetRecognitionState.found("Example", "Artist"))
                activity.setContentView(result.apply(activity, android.widget.FrameLayout(activity)))
                assertFalse(flipper.isAttachedToWindow)
            }
        } finally { instrumentation.runOnMainSync { activity.finish() } }
    }

    @Test fun allSelectedStylesAnimateDifferentFrames() {
        val state = WidgetRecognitionState(WidgetRecognitionPhase.LISTENING, level = .6f)
        for (style in RecognitionButtonStyle.entries) {
            val a = renderRecognitionWidget(style, DesignTheme(), state, 144, 0f)
            val b = renderRecognitionWidget(style, DesignTheme(), state, 144, 1.7f)
            try {
                assertFalse("$style must move", a.sameAs(b))
            } finally { a.recycle(); b.recycle() }
        }
    }
}