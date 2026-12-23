package dev.noloquideus.nothingplayer.playback

import dev.noloquideus.nothingplayer.equalizer.AudioEngineType
import dev.noloquideus.nothingplayer.equalizer.ConvolutionImpulseResponse
import dev.noloquideus.nothingplayer.equalizer.DspGainConfiguration
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.ParametricFilterType
import dev.noloquideus.nothingplayer.equalizer.acceptedForRuntime
import org.junit.Assert.*
import org.junit.Test

class SmartGainSafetyTest {
    private val prefs = SmartGainSettings(SmartGainMode.TRACK)
    private val dry = EqualizerSettings()
    private val boosted = EqualizerSettings(enabled = true, limiterEnabled = false, preampDb = 6f,
        gains = List(10) { if (it == 4) 1f else 0f })
    private fun plan(eq: EqualizerSettings, settings: SmartGainSettings = prefs): SmartGainResult =
        SmartGainPlanner.plan(settings, LoudnessSample(-30f, -8f, 1000), SmartGainPlanner.headroom(eq, 48_000), SmartGainSource.TRACK)
            .copy(plannedEqualizer = eq, plannedPreferences = settings)
    private fun installed(eq: EqualizerSettings) = DspGainConfiguration(current = eq.acceptedForRuntime(48_000), rate = 48_000, settled = true)

    @Test fun oldPositiveGainImmediatelyFallsBelowUnityBeforeNewEqAccepted() {
        val gate = SmartGainSafetyController()
        val oldPlan = plan(dry)
        assertEquals(6f, gate.command(oldPlan, prefs, dry, installed(dry), 48_000).targetDb, .001f)
        val pending = gate.command(oldPlan, prefs, boosted, installed(dry), 48_000)
        assertTrue(pending.guarding)
        assertTrue(pending.targetDb < 0f)
        assertTrue(pending.ceilingDb <= -1f - oldPlan.truePeakDbtp!! - SmartGainPlanner.headroom(boosted, 48_000))
        assertEquals(boosted, pending.protectedConfiguration)
    }

    @Test fun weakerNewDspDoesNotReleaseGainWhileStrongerOldDspIsStillInstalled() {
        val gate = SmartGainSafetyController()
        val weakPlan = plan(dry)
        val transition = DspGainConfiguration(dry, boosted, rate = 48_000, settled = false)
        val protected = gate.command(weakPlan, prefs, dry, transition, 48_000)
        assertTrue(protected.targetDb < 0f)
        assertTrue(protected.guarding)
        val after = gate.command(weakPlan, prefs, dry, installed(dry), 48_000)
        assertEquals(6f, after.targetDb, .001f)
        assertFalse(after.guarding)
    }

    @Test fun stalePreferencesAndUnmeasuredCannotRestoreABoost() {
        val gate = SmartGainSafetyController()
        val newPrefs = prefs.copy(targetLufs = -24f)
        assertEquals(0f, gate.command(plan(dry), newPrefs, dry, installed(dry), 48_000).targetDb, .001f)
        val unmeasured = SmartGainResult(source = SmartGainSource.UNMEASURED, plannedEqualizer = boosted, plannedPreferences = prefs)
        val protected = gate.command(unmeasured, prefs, boosted, installed(boosted), 48_000)
        assertTrue(protected.targetDb < 0f)
        assertEquals(0f, gate.command(unmeasured, prefs.copy(autoHeadroom = false), boosted, installed(boosted), 48_000).targetDb, .001f)
        assertEquals(SmartGainCommand.OFF, gate.command(plan(boosted), prefs.copy(mode = SmartGainMode.OFF), boosted, installed(boosted), 48_000))
        assertEquals(SmartGainCommand.OFF, gate.command(plan(boosted), prefs, boosted, installed(boosted), 48_000, bypass = true))
    }

    @Test fun acceptedNyquistAndNormalizedResampledIrUseActualPreparedReserve() {
        val eq = EqualizerSettings(enabled = true, selectedEngine = AudioEngineType.FIR_CONVOLUTION_ENGINE)
        val imported = eq.copy(externalImpulse = ConvolutionImpulseResponse.mono(24_000, floatArrayOf(10f, -5f, 7f)))
        assertEquals(SmartGainPlanner.headroom(eq, 48_000, preparedFirDb = 2f),
            SmartGainPlanner.headroom(imported, 48_000, preparedFirDb = 2f), .001f)
        assertTrue(SmartGainPlanner.headroom(imported, 48_000, preparedFirDb = 20f) > 20f)
        val highBand = EqualizerSettings(enabled = true, gains = List(10) { if (it == 9) 1f else 0f })
        assertTrue(SmartGainPlanner.headroom(highBand, 24_000) < SmartGainPlanner.headroom(highBand, 48_000))
        val pass = EqualizerSettings(enabled = true, filterTypes = List(10) { if (it == 0) ParametricFilterType.LOW_PASS else ParametricFilterType.BELL },
            q = List(10) { if (it == 0) 10f else 1f })
        assertTrue(SmartGainPlanner.headroom(pass, 48_000) > 20f)
    }
    @Test fun preparedFirReserveCanReleaseTrackButNotIndependentAlbumGain() {
        val fir = boosted.withEngine(AudioEngineType.FIR_CONVOLUTION_ENGINE)
        val lowBoost = fir.copy(preampDb = 0f)
        val estimate = plan(lowBoost)
        val gate = SmartGainSafetyController()
        val installed = DspGainConfiguration(current = lowBoost.acceptedForRuntime(48_000), currentFirDb = 0f,
            rate = 48_000, settled = true)
        val exact = gate.command(estimate, prefs, lowBoost, installed, 48_000)
        assertTrue("Actual prepared kernel can reclaim an overly conservative estimate", exact.targetDb > estimate.appliedDb)
        val albumPrefs = prefs.copy(mode = SmartGainMode.ALBUM)
        val albumEstimate = estimate.copy(source = SmartGainSource.ALBUM, plannedPreferences = albumPrefs)
        assertTrue(gate.command(albumEstimate, albumPrefs, lowBoost, installed, 48_000).targetDb <= albumEstimate.appliedDb)
    }
}
