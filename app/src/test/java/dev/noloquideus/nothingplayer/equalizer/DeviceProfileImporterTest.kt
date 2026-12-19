package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileImporterTest {
    @Test
    fun parsesAutoEqFiltersIntoNearestBands() {
        val profile = DeviceProfileImporter.parse("hd600.txt", """
            Preamp: -5.0 dB
            Filter 1: ON PK Fc 31 Hz Gain -2.0 dB Q 1.0
            Filter 2: ON PK Fc 1000 Hz Gain 4.0 dB Q 1.2
        """.trimIndent())
        assertEquals(DeviceProfileSource.AUTO_EQ, profile.source)
        assertEquals(-5f, profile.settings.preampDb, .001f)
        assertEquals(-2f / 12f, profile.settings.gains[0], .001f)
        assertEquals(4f / 12f, profile.settings.gains[5], .001f)
        assertTrue(profile.settings.enabled)
    }

    @Test
    fun parsesSpinoramaLikeMeasurements() {
        val profile = DeviceProfileImporter.parse("spinorama.frd", "31,3\n1000,-2\n16000,1")
        assertEquals(DeviceProfileSource.SPINORAMA, profile.source)
        assertEquals(3f / 12f, profile.settings.gains[0], .001f)
        assertEquals(-2f / 12f, profile.settings.gains[5], .001f)
    }

    @Test
    fun parsesOpraJsonParametricBands() {
        val profile = DeviceProfileImporter.parse("OPRA · Example", """
            {"parameters":{"gain_db":-6,"bands":[
              {"type":"low_shelf","frequency":105,"gain_db":5.5,"q":0.7},
              {"type":"peak_dip","frequency":1000,"gain_db":-2.0,"q":1.1}
            ]}}
        """.trimIndent())
        assertEquals(DeviceProfileSource.OPRA, profile.source)
        assertEquals(-6f, profile.settings.preampDb, .001f)
        assertTrue(profile.settings.gains.any { it > .45f })
        assertTrue(profile.settings.filterTypes.any { it == ParametricFilterType.LOW_SHELF })
    }
}
