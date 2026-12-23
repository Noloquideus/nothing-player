package dev.noloquideus.nothingplayer.widget

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.SystemClock
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.ViewFlipper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.noloquideus.nothingplayer.R
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VinylWidgetAndroidTest {
    @Test fun realAttachedRemoteViewsSpinsAndPauseRemovesAnimation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val activity = instrumentation.startActivitySync(Intent().setClassName(context.packageName,
            "dev.noloquideus.nothingplayer.widget.VinylWidgetTestHostActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val disc = renderVinylDisc(null, 160)
        try {
            lateinit var flipper: ViewFlipper
            lateinit var spinningRoot: View
            instrumentation.runOnMainSync {
                val views = RemoteViews(context.packageName, VinylWidgetProvider.layoutFor(true))
                views.setImageViewBitmap(R.id.vinyl_artwork, disc)
                views.setImageViewBitmap(R.id.vinyl_artwork_second, disc)
                spinningRoot = views.apply(activity, FrameLayout(activity))
                val box = FrameLayout(activity)
                val size = (140 * context.resources.displayMetrics.density).toInt()
                box.addView(spinningRoot, FrameLayout.LayoutParams(size, size, android.view.Gravity.CENTER))
                activity.setContentView(box)
                flipper = spinningRoot.findViewById(R.id.vinyl_flipper)
                assertTrue(flipper.isAutoStart)
                assertEquals(2, flipper.childCount)
                assertEquals(1800, flipper.flipInterval)
                assertEquals(1800L, flipper.inAnimation.duration)
            }
            instrumentation.waitForIdleSync()
            var first = -1
            instrumentation.runOnMainSync {
                assertTrue(flipper.isAttachedToWindow)
                assertTrue(flipper.isFlipping)
                first = flipper.displayedChild
            }
            val deadline = SystemClock.uptimeMillis() + 4_000L
            var changed = false
            while (!changed && SystemClock.uptimeMillis() < deadline) {
                SystemClock.sleep(80L)
                instrumentation.runOnMainSync { changed = flipper.displayedChild != first && flipper.currentView.animation != null }
            }
            assertTrue("Launcher-style ViewFlipper must cycle automatically with rotation", changed)
            instrumentation.runOnMainSync {
                val child = flipper.displayedChild
                val partial = RemoteViews(context.packageName, VinylWidgetProvider.layoutFor(true))
                VinylWidgetProvider.updateTime(partial, 63_000, 180_000)
                partial.reapply(activity, spinningRoot)
                assertSame(flipper, spinningRoot.findViewById<ViewFlipper>(R.id.vinyl_flipper))
                assertEquals(child, flipper.displayedChild)
                val pause = RemoteViews(context.packageName, VinylWidgetProvider.layoutFor(false))
                pause.setImageViewBitmap(R.id.vinyl_artwork, disc)
                val pausedRoot = pause.apply(activity, FrameLayout(activity))
                activity.setContentView(pausedRoot)
                assertNull(pausedRoot.findViewById<ViewFlipper>(R.id.vinyl_flipper))
                assertFalse(flipper.isAttachedToWindow)
            }
        } finally {
            instrumentation.runOnMainSync { activity.finish() }
            disc.recycle()
        }
    }

    @Test fun recordHasVisibleAsymmetricGroovesAndPreservesAlbumArt() {
        val art = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
        val disc = renderVinylDisc(art, 160)
        try {
            assertEquals(0, disc.getPixel(0, 0) ushr 24)
            assertEquals(Color.MAGENTA, disc.getPixel(94, 80))
            // A rotationally symmetric bitmap would look static even with correct animation.
            var differs = false
            for (x in 0 until 160) for (y in 0 until 160) {
                if (disc.getPixel(x, y) != disc.getPixel(159-y, x)) { differs = true; break }
            }
            assertTrue(differs)
        } finally { disc.recycle(); art.recycle() }
    }
}