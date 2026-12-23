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
}