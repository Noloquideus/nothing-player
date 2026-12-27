package dev.noloquideus.nothingplayer.glyph

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nothing.ketchum.GlyphFrame as SdkGlyphFrame
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GlyphSdkProfileTest {
    // Exercise the actual vendor AAR without opening a hardware session or
    // flashing a physical phone. This catches incorrect SDK channel counts.
    @Test fun allLegacyDeviceProfilesMatchVendorBuilder() {
        GlyphPhoneProfile.entries.filter { it.hasHardwareSdk && !it.isMatrix }.forEach { profile ->
            val builder = SdkGlyphFrame.Builder(requireNotNull(profile.sdkDevice))
            repeat(profile.zoneCount) { builder.buildChannel(it, 1000 + it) }
            val channels = builder.build().channel
            assertEquals(profile.title, profile.zoneCount, channels.size)
            channels.forEachIndexed { index, brightness -> assertEquals(profile.title, 1000 + index, brightness) }
        }
    }
}
