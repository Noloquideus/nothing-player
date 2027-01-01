package dev.noloquideus.nothingplayer.glyph

import org.junit.Assert.*
import org.junit.Test

class GlyphPreviewGeometryTest {
    @Test fun modelLayoutsAreDistinctAndCoverEverySdkChannel() {
        val layouts=GlyphPhoneProfile.entries.map { profile ->
            val layout=GlyphPreviewGeometry.forProfile(profile)
            assertEquals(profile.zoneCount,layout.lights.size)
            assertEquals(profile.isMatrix,layout.matrix!=null)
            for (path in layout.lights) {
                assertTrue(path.points.isNotEmpty())
                assertTrue(path.width>0)
                assertTrue(path.points.all { it.x in 0f..1f && it.y in 0f..GlyphPreviewGeometry.BODY_HEIGHT })
            }
            layout
        }
        assertEquals(layouts.size,layouts.toSet().size)
    }

    @Test fun modelIdentityDoesNotConfuseProAndLiteWithSharedSdkOrOtherManufacturer() {
        val models=mapOf("A063" to GlyphPhoneProfile.PHONE_1,"A065" to GlyphPhoneProfile.PHONE_2,"AIN065" to GlyphPhoneProfile.PHONE_2,
            "A142" to GlyphPhoneProfile.PHONE_2A,"A142P" to GlyphPhoneProfile.PHONE_2A_PLUS,"A024" to GlyphPhoneProfile.PHONE_3,
            "A059" to GlyphPhoneProfile.PHONE_3A,"A059P" to GlyphPhoneProfile.PHONE_3A_PRO,"A001T" to GlyphPhoneProfile.PHONE_3A_LITE,
            "A069" to GlyphPhoneProfile.PHONE_4A,"A069P" to GlyphPhoneProfile.PHONE_4A_PRO,"A009P" to GlyphPhoneProfile.PHONE_4B)
        models.forEach { (model,profile) -> assertEquals(profile,GlyphPhoneIdentity.fromModel("Nothing",model)) }
        assertNull(GlyphPhoneIdentity.fromModel("Other","A069P"))
        assertNull(GlyphPhoneIdentity.fromModel("Nothing","A036"))
        assertEquals("Phone (4c)",GlyphPhoneIdentity.withoutGlyph("Nothing","A036"))
        assertFalse(GlyphPhoneProfile.PHONE_3A_LITE.hasHardwareSdk)
    }

    @Test fun autoUsesDetectedPhoneAndManualProfileWinsUntilCleared() {
        val actual=GlyphPhoneProfile.PHONE_3A_PRO
        assertTrue(GlyphPhoneIdentity.isAutomatic(null)); assertTrue(GlyphPhoneIdentity.isAutomatic("bad"))
        assertEquals(actual,GlyphPhoneIdentity.selected(null,actual))
        assertEquals(GlyphPhoneProfile.DEFAULT,GlyphPhoneIdentity.selected(null,null))
        assertEquals(GlyphPhoneProfile.PHONE_1,GlyphPhoneIdentity.selected("PHONE_1",actual))
        assertFalse(GlyphPhoneIdentity.isAutomatic("PHONE_1"))
        assertEquals(actual,GlyphPhoneIdentity.selected(null,actual))
    }
}
