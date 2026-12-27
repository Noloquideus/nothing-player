package dev.noloquideus.nothingplayer.glyph

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.Json

class GlyphPhoneProfileTest {
    @Test fun defaultAndHardwareCompatibility() {
        assertEquals(GlyphPhoneProfile.PHONE_4A_PRO, GlyphSettings().phoneProfile)
        assertEquals(GlyphPhoneProfile.DEFAULT, GlyphPhoneProfile.fromStored("unknown"))
        assertTrue(GlyphPhoneProfile.PHONE_3A.matchesDevice(GlyphPhoneProfile.PHONE_3A_PRO))
        assertFalse(GlyphPhoneProfile.PHONE_4A.matchesDevice(GlyphPhoneProfile.PHONE_4A_PRO))
        assertFalse(GlyphPhoneProfile.PHONE_3A_LITE.hasHardwareSdk)
        assertFalse(GlyphPhoneProfile.PHONE_3A_LITE.matchesDevice(null))
    }

    @Test fun framesUseExactDeviceDimensionsAndBrightness() {
        val solid = GlyphFrame(13, 13, List(169) { 1f })
        for (profile in GlyphPhoneProfile.entries) {
            assertEquals(profile.cellCount, GlyphDeviceRenderer.hardwareValues(solid, profile, 1f).size)
            assertTrue(GlyphDeviceRenderer.hardwareValues(solid, profile, 0f).all { it == 0 })
            val max = if (profile.isMatrix) 255 else 4000
            assertTrue(GlyphDeviceRenderer.hardwareValues(solid, profile, 1f).all { it == max })
            if (!profile.isMatrix) assertEquals(profile.zoneCount, GlyphDeviceRenderer.zones(profile).size)
        }
        assertSame(solid, GlyphDeviceRenderer.matrix(solid, GlyphPhoneProfile.DEFAULT))
        assertEquals(625, GlyphDeviceRenderer.matrix(solid, GlyphPhoneProfile.PHONE_3).brightness.size)
    }

    @Test fun nativePresetControlsOnlyItsOwnZones() {
        for (profile in GlyphPhoneProfile.entries) {
            val preset = CustomGlyphPreset.blank("test", phoneProfile = profile).copy(
                mask = List(profile.cellCount) { if (it == 0) 1f else 0f }, reaction = GlyphReaction.STATIC)
            assertNotNull(preset.normalized())
            val frame = GlyphFrameRenderer.custom(preset, null, null)
            val values = GlyphDeviceRenderer.hardwareValues(frame, profile, 1f)
            assertTrue(values.first() > 0)
            assertTrue(values.drop(1).all { it == 0 })
            val other = GlyphPhoneProfile.entries.first { it != profile }
            assertTrue(GlyphDeviceRenderer.hardwareValues(frame, other, 1f).all { it == 0 })
            assertFalse(preset.supports(other))
        }
    }

    @Test fun threeBuiltInsPerOtherModelAndLegacyPresetsStillDecode() {
        val ids = mutableSetOf<String>()
        for (profile in GlyphPhoneProfile.entries.filter { it != GlyphPhoneProfile.DEFAULT }) {
            val presets = GlyphBuiltInPresets.forProfile(profile)
            assertEquals(3, presets.size)
            for (preset in presets) {
                assertTrue(ids.add(preset.id))
                assertNotNull(preset.normalized())
                assertTrue(preset.supports(profile))
                val roundTrip = Json.decodeFromString<CustomGlyphPreset>(Json.encodeToString(preset))
                assertEquals(preset, roundTrip)
            }
        }
        val legacy = CustomGlyphPreset.blank("legacy")
        assertEquals(169, legacy.mask.size)
        assertTrue(legacy.supports(GlyphPhoneProfile.PHONE_3))
        assertNull(Json.decodeFromString<CustomGlyphPreset>(Json.encodeToString(legacy)).phoneProfile)
    }
}
