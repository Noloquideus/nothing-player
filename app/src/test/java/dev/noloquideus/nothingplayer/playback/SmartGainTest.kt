package dev.noloquideus.nothingplayer.playback

import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.model.Track
import org.junit.Assert.*
import org.junit.Test

class SmartGainTest {
    @Test fun offAndUnavailableAreUnity() {
        val sample = LoudnessSample(-5f, 0f, 1000)
        assertEquals(1f, SmartGainPlanner.plan(SmartGainSettings(), sample, 9f, SmartGainSource.TRACK).multiplier, 0f)
        assertEquals(SmartGainSource.UNMEASURED, SmartGainPlanner.plan(SmartGainSettings(SmartGainMode.TRACK), null, 9f, SmartGainSource.TRACK).source)
    }

    @Test fun normalizesWithoutExceedingPeakOrHeadroom() {
        val settings = SmartGainSettings(SmartGainMode.TRACK)
        val sample = LoudnessSample(-23f, -3f, 1000)
        val plan = SmartGainPlanner.plan(settings, sample, 4f, SmartGainSource.TRACK)
        assertEquals(9f, plan.requestedDb, .001f)
        assertEquals(-2f, plan.appliedDb, .001f)
        assertEquals(-1f, sample.peak + plan.appliedDb + plan.headroomDb, .001f)
        assertTrue(plan.multiplier < 1f)
    }

    @Test fun capsPositiveGainAndNormalizesLoudTracks() {
        val settings = SmartGainSettings(SmartGainMode.TRACK)
        assertEquals(6f, SmartGainPlanner.plan(settings, LoudnessSample(-40f,-40f, 1000), 0f, SmartGainSource.TRACK).appliedDb, .001f)
        assertEquals(-6f, SmartGainPlanner.plan(settings, LoudnessSample(-8f,-1f, 1000), 0f, SmartGainSource.TRACK).appliedDb, .001f)
    }

    @Test fun albumEstimateUsesEnergyDurationAndPeak() {
        val album = SmartGainPlanner.album(listOf(LoudnessSample(-10f, -2f, 1000), LoudnessSample(-20f, -9f, 3000)))!!
        assertEquals(-14.881f, album.lufs, .01f)
        assertEquals(-2f, album.peak, .001f)
        assertEquals(4000L, album.durationMs)
    }

    private fun track(uri: String) = Track(uri, "title", "artist", 100_000L, audioHash = "hash-$uri")
    private fun profile(t: Track, lufs: Float = -20f, peak: Float = -4f) = AudioDnaEntity(
        t.uri, AudioDnaRepository.sourceHash(t), 0L, 0, "", 0, 0, 0, 0,
        0, 0, 0, 0f, "", "", analyzedDurationMs = t.durationMs, integratedLufsMeasured = lufs,
        truePeakDbtpMeasured = peak,
    )

    @Test fun rejectsStaleIncompleteAndUnmeasuredProfiles() {
        val t = track("a")
        val p = profile(t)
        assertNotNull(SmartGainPlanner.sample(t,p))
        assertNull(SmartGainPlanner.sample(t.copy(audioHash = "changed"),p))
        assertNull(SmartGainPlanner.sample(t,p.copy(analyzedDurationMs = 10_000L)))
        assertNull(SmartGainPlanner.sample(t,p.copy(integratedLufsMeasured = null)))
    }

    @Test fun albumSharesGainAndFallsBackIfIncomplete() {
        val a = track("a")
        val b = track("b")
        val settings = SmartGainSettings(SmartGainMode.ALBUM)
        val both = SmartGainPlanner.plans(settings, listOf(a,b), listOf(profile(a),profile(b,-12f)), true) { EqualizerSettings() }
        assertEquals(SmartGainSource.ALBUM,both[a.uri]!!.source)
        assertEquals(both[a.uri],both[b.uri])
        val incomplete = SmartGainPlanner.plans(settings, listOf(a,b), listOf(profile(a)), true) { EqualizerSettings() }
        assertEquals(SmartGainSource.TRACK_FALLBACK,incomplete[a.uri]!!.source)
        assertEquals(SmartGainSource.UNMEASURED,incomplete[b.uri]!!.source)
        val noAlbum = SmartGainPlanner.plans(settings, listOf(a,b), listOf(profile(a),profile(b,-12f)), false) { EqualizerSettings() }
        assertEquals(SmartGainSource.TRACK_FALLBACK,noAlbum[a.uri]!!.source)
    }

    @Test fun headroomTracksActualEqBoost() {
        assertEquals(0f, SmartGainPlanner.headroom(EqualizerSettings(enabled = false), 48000), 0f)
        val boost = EqualizerSettings(enabled = true, gains = List(10) { if (it == 4) .5f else 0f })
        assertTrue(SmartGainPlanner.headroom(boost,48000) >= 6f)
    }
}
