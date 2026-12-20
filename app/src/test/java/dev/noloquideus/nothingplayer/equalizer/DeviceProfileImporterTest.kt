package dev.noloquideus.nothingplayer.equalizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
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
        assertEquals(4f / 12f, profile.settings.gains[1], .001f)
        assertTrue(profile.settings.enabled)
    }

    @Test
    fun rejectsSpinoramaWithoutNativeOptimization() {
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfileImporter.parse("spinorama.frd", "31,3\n1000,-2\n16000,1")
        }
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

    @Test fun preservesNearbyAutoEqFiltersAndQ() {
        val profile = DeviceProfileImporter.parse("headphones.txt", """
            Preamp: -7.0 dB
            Filter 1: ON PK Fc 80 Hz Gain -6.0 dB Q 0.7
            Filter 2: ON PK Fc 90 Hz Gain 2.0 dB Q 1.8
        """.trimIndent())
        assertEquals(listOf(80f, 90f), profile.settings.frequenciesHz)
        assertEquals(listOf(.7f, 1.8f), profile.settings.q)
        assertEquals(-.5f, profile.settings.gains[0], .001f)
        assertEquals(2f / 12f, profile.settings.gains[1], .001f)
    }

    @Test fun generatorRejectsInsufficientMeasurements() {
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfileImporter.parseMeasurementProfile("bad.csv", "80,-6\n90,2")
        }
    }

    @Test fun deviceBandsRemainIndependentFromGlobalBands() {
        val base = EqualizerSettings(enabled = true, gains = listOf(.25f), frequenciesHz = listOf(31f), q = listOf(1f), filterTypes = listOf(ParametricFilterType.BELL), bandEnabled = listOf(true))
        val correction = AudioDeviceProfile("test", "Headphones", "wired", settings = EqualizerSettings(gains = listOf(-.5f), frequenciesHz = listOf(80f), q = listOf(.7f), filterTypes = listOf(ParametricFilterType.LOW_SHELF), bandEnabled = listOf(true)))
        val result = correction.applyCorrectionTo(base)
        assertEquals(listOf(31f, 80f), result.frequenciesHz)
        assertEquals(listOf(.25f, -.5f), result.gains)
        assertEquals(ParametricFilterType.LOW_SHELF, result.filterTypes[1])
    }

    @Test fun disabledGlobalEqDoesNotLeakItsBandsIntoDeviceCorrection() {
        val base = EqualizerSettings(enabled = false, gains = listOf(.25f), frequenciesHz = listOf(31f), q = listOf(1f), filterTypes = listOf(ParametricFilterType.BELL), bandEnabled = listOf(true))
        val correction = AudioDeviceProfile("test", "Headphones", "wired", settings = EqualizerSettings(gains = listOf(-.5f), frequenciesHz = listOf(80f), q = listOf(.7f), filterTypes = listOf(ParametricFilterType.LOW_SHELF), bandEnabled = listOf(true)))
        val result = correction.applyCorrectionTo(base)
        assertEquals(listOf(80f), result.frequenciesHz)
        assertEquals(listOf(-.5f), result.gains)
    }

    @Test fun deviceCorrectionHasItsOwnEnabledState() {
        val base = EqualizerSettings(enabled = false, gains = listOf(0f), frequenciesHz = listOf(31f), q = listOf(1f), filterTypes = listOf(ParametricFilterType.BELL), bandEnabled = listOf(true))
        val correction = AudioDeviceProfile("test", "Headphones", "wired", settings = EqualizerSettings(gains = listOf(.5f), frequenciesHz = listOf(80f), q = listOf(.7f), filterTypes = listOf(ParametricFilterType.LOW_SHELF), bandEnabled = listOf(true)))
        assertTrue(correction.applyCorrectionTo(base).enabled)
        assertEquals(base, correction.copy(correctionEnabled = false).applyCorrectionTo(base))
        assertEquals(base, correction.copy(correctionStrength = 0f).applyCorrectionTo(base))
    }

    @Test fun generatedSixteenBandProfileSurvivesPersistenceCodec() {
        val settings = EqualizerSettings(
            gains = List(16) { (it - 8) / 24f },
            frequenciesHz = List(16) { 40f + it * 300f },
            q = List(16) { 0.6f + it * .1f },
            filterTypes = List(16) { ParametricFilterType.BELL },
            bandEnabled = List(16) { true },
            preampDb = -5f,
        )
        val decoded = EqualizerSettingsCodec.decode(EqualizerSettingsCodec.encode(settings))
        assertEquals(16, decoded.gains.size)
        assertEquals(settings.frequenciesHz, decoded.frequenciesHz)
        assertEquals(settings.q, decoded.q)
        assertEquals(-5f, decoded.preampDb, .001f)
    }

    @Test fun importRejectsUnrepresentableAutoEqGain() {
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfileImporter.parse("headphones.txt", "Preamp: -6 dB\nFilter 1: ON PK Fc 80 Hz Gain 24 dB Q 1")
        }
    }

    @Test fun importRejectsUnknownFilterTypeInsteadOfGuessingBell() {
        assertThrows(IllegalArgumentException::class.java) {
            DeviceProfileImporter.parse("headphones.txt", "Preamp: -3 dB\nFilter 1: ON Notch Fc 80 Hz Gain -2 dB Q 1")
        }
    }
}
