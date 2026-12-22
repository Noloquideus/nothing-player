package dev.noloquideus.nothingplayer.equalizer

import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.*
import org.junit.Test

class EqualizerBandBankTest {
    private val faust = AudioEngineType.FAUST_DSP_ENGINE
    private val sotf = AudioEngineType.SOTF_DSP_ENGINE

    @Test fun defaultBanksExposeEntireNativeCapacityAndMigrateLegacyValues() {
        val prefs = mutablePreferencesOf(floatPreferencesKey("gain_0") to .25f, floatPreferencesKey("frequency_0") to 29f, floatPreferencesKey("gain_12") to .8f)
        assertEquals(32, EqualizerBandBank.count(prefs, faust))
        assertEquals(64, EqualizerBandBank.count(prefs, sotf))
        EqualizerBandBank.initialize(prefs, faust)
        assertEquals(.25f, EqualizerBandBank.band(prefs, faust, 0).gain, .001f)
        assertEquals(29f, EqualizerBandBank.band(prefs, faust, 0).frequency, .001f)
        assertEquals(0f, EqualizerBandBank.band(prefs, faust, 12).gain, .001f) // hidden legacy tail must not become audible
        prefs[floatPreferencesKey("gain_0")] = .75f
        assertEquals(.25f, EqualizerBandBank.band(prefs, faust, 0).gain, .001f)
        assertTrue(EqualizerBandBank.band(prefs, sotf, 63).frequency in 20f..20_000f)
    }

    @Test fun lastBandsPersistIndependentlyAndHiddenTailSurvivesResize() {
        val prefs = mutablePreferencesOf()
        EqualizerBandBank.edit(prefs, faust, 31) { it.copy(gain = .5f, frequency = 1900f, q = 3f, type = ParametricFilterType.NOTCH, enabled = false) }
        EqualizerBandBank.edit(prefs, sotf, 63) { it.copy(gain = -.75f, frequency = 8500f, q = 2f, type = ParametricFilterType.HIGH_SHELF) }
        assertEquals(0f, EqualizerBandBank.band(prefs, sotf, 31).gain, .001f)
        EqualizerBandBank.resize(prefs, sotf, 10)
        assertEquals(10, EqualizerBandBank.count(prefs, sotf))
        EqualizerBandBank.edit(prefs, sotf, 63) { it.copy(gain = 1f) } // obsolete UI event ignored
        EqualizerBandBank.resize(prefs, sotf, 64)
        assertEquals(-.75f, EqualizerBandBank.band(prefs, sotf, 63).gain, .001f)
        assertEquals(ParametricFilterType.HIGH_SHELF, EqualizerBandBank.band(prefs, sotf, 63).type)
        assertEquals(EditableEqBand(.5f,1900f,3f,ParametricFilterType.NOTCH,false), EqualizerBandBank.band(prefs, faust, 31))
        EqualizerBandBank.resize(prefs, faust, 64)
        assertEquals(32, EqualizerBandBank.count(prefs,faust))
    }

    @Test fun presetKeepsBankCapacityAndNeutralizesUnusedBands() {
        val prefs = mutablePreferencesOf()
        EqualizerBandBank.edit(prefs, sotf, 63) { it.copy(type = ParametricFilterType.NOTCH, gain = .5f) }
        EqualizerBandBank.applyPreset(prefs, sotf, EqualizerPreset.BASS, EqualizerPreset.BASS.defaultGains())
        assertEquals(64, EqualizerBandBank.count(prefs,sotf))
        assertEquals(0f, EqualizerBandBank.band(prefs,sotf,63).gain, .001f)
        assertEquals(ParametricFilterType.BELL, EqualizerBandBank.band(prefs,sotf,63).type)
        assertEquals(.9f, EqualizerBandBank.band(prefs,sotf,0).gain, .001f)
    }

    @Test fun deviceCorrectionCanReuseNeutralSlotsButNeverDropsAudibleNotch() {
        val base = EqualizerSettings(enabled = true, gains = List(32) { if (it == 0) .5f else 0f },
            frequenciesHz = List(32, ::defaultBandFrequency), q = List(32) { 1f },
            filterTypes = List(32) { if (it == 31) ParametricFilterType.NOTCH else ParametricFilterType.BELL },
            bandEnabled = List(32) { true }).withEngine(faust)
        val correction = AudioDeviceProfile("test","Headphones","wired", settings = EqualizerSettings(
            gains = listOf(.25f), frequenciesHz = listOf(80f), q = listOf(1f),
            filterTypes = listOf(ParametricFilterType.BELL), bandEnabled = listOf(true)))
        val effective = correction.applyCorrectionTo(base)
        assertEquals(3, effective.gains.size)
        assertTrue(effective.filterTypes.contains(ParametricFilterType.NOTCH))
        assertNull(effective.structureValidationError(faust.maxFilters))
        assertEquals(32, base.withPreset(EqualizerPreset.ROCK).gains.size)
        assertNull(base.withPreset(EqualizerPreset.ROCK).structureValidationError(32))
    }
}
