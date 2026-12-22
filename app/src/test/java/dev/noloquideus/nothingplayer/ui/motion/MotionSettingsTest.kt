package dev.noloquideus.nothingplayer.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionSettingsTest {
    @Test
    fun standardIsDefaultAndStylesScaleBaseTiming() {
        assertTrue(MotionSettings().enabled)
        assertEquals(30, MotionSettings().visualizationFps)
        assertEquals(200, MotionSettings().duration(200))
        assertEquals(160, MotionSettings(style = MotionStyle.FAST).duration(200))
        assertEquals(250, MotionSettings(style = MotionStyle.SMOOTH).duration(200))
        assertEquals(200, MotionSettings(style = MotionStyle.SYSTEM).duration(200))
    }

    @Test
    fun disabledAndSystemReducedMotionBothSnap() {
        assertFalse(MotionSettings(style = MotionStyle.DISABLED).enabled)
        assertEquals(0, MotionSettings(style = MotionStyle.DISABLED).duration(320))
        MotionStyle.entries.forEach { style ->
            val reduced = MotionSettings(style = style, systemAllowsMotion = false)
            assertFalse(reduced.enabled)
            assertEquals(0, reduced.duration(320))
        }
    }
}
