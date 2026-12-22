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
    @Test
    fun perEffectOverridesDoNotChangeOtherAnimations() {
        val effect = MotionEffect.NAV_INDICATOR
        val defaults = MotionSettings(style = MotionStyle.FAST)
        val custom = defaults.withOverride(effect, MotionOverride(durationMillis = 600, curve = MotionCurve.LINEAR))
        assertEquals(600, custom.duration(effect))
        assertEquals(300, custom.duration(effect, 100))
        assertEquals(defaults.duration(MotionEffect.NAV_TABS), custom.duration(MotionEffect.NAV_TABS))
        assertEquals(.5f, custom.easing(effect).transform(.5f), .001f)
        assertEquals(defaults.duration(effect), custom.resetEffect(effect).duration(effect))
    }

    @Test
    fun disabledEffectAndGlobalAccessibilityWinOverOverrides() {
        val key = MotionEffect.ARTWORK
        val custom = MotionSettings().withOverride(key, MotionOverride(enabled = false, durationMillis = 700))
        assertFalse(custom.enabled(key))
        assertEquals(0, custom.duration(key))
        assertTrue(custom.enabled(MotionEffect.PAGE))
        val enabled = MotionSettings().withOverride(key, MotionOverride(durationMillis = 700))
        assertEquals(0, enabled.copy(systemAllowsMotion = false).duration(key))
        assertEquals(0, enabled.copy(animatedArtwork = false).duration(key))
        assertEquals(0, enabled.copy(style = MotionStyle.DISABLED).duration(key))
    }

    @Test
    fun overridesRoundTripAndInvalidBoundsAreClamped() {
        val key = MotionEffect.FAVORITE
        val override = MotionOverride(false, 420, MotionCurve.EASE_OUT)
        assertEquals(override, decodeOverride(key, encodeOverride(override)))
        assertEquals(key.maxMillis, decodeOverride(key, "true|99999|LINEAR")?.durationMillis)
        assertEquals(40, decodeOverride(key, "true|-1|LINEAR")?.durationMillis)
        assertEquals(null, decodeOverride(key, "broken"))
        assertEquals(null, decodeOverride(key, "true||DEFAULT"))
        assertEquals(MotionEffect.entries.size, MotionEffect.entries.map { it.name }.toSet().size)
    }
}
