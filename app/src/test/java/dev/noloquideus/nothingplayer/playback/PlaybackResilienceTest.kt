package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.Player
import dev.noloquideus.nothingplayer.equalizer.AudioEngineType
import dev.noloquideus.nothingplayer.equalizer.PcmOwnership
import org.junit.Assert.*
import org.junit.Test


class PlaybackResilienceTest {
    @Test fun activeLoopDisablesCrossfadeBeforeItsEnd() {
        val runtime = PlaybackRuntime()
        runtime.crossfadeEnabled = true
        runtime.playLoop = TrackLoop().setStart("a", 100).setEnd("a", 500)
        assertFalse(runtime.effectiveCrossfade("a").enabled)
        assertTrue(runtime.effectiveCrossfade("b").enabled)
    }

    @Test fun crossfadeStopsForBufferingFocusSuppressionAndNoisyPause() {
        assertTrue(overlapCanContinue(true, false, Player.STATE_READY, false, false, false))
        assertFalse(overlapCanContinue(true, false, Player.STATE_BUFFERING, true, true, false))
        assertFalse(overlapCanContinue(true, true, Player.STATE_READY, true, true, false))
        assertFalse(overlapCanContinue(false, false, Player.STATE_READY, true, true, false))
        assertFalse(overlapCanContinue(true, false, Player.STATE_READY, true, false, false))
    }

    @Test fun headroomEnvelopeHasUnityEndpointsAndBoundsCorrelatedPeaks() {
        assertEquals(1f, safeOverlapGain(1f, 0f), .00001f)
        assertEquals(1f, safeOverlapGain(0f, 1f), .00001f)
        assertEquals(1f, (.7071f + .7071f) * safeOverlapGain(.7071f, .7071f), .00001f)
    }

    @Test fun hardwareEffectsNeverShareOverlapSessionAndSoftwareOwnersAreIndependent() {
        assertFalse(canOverlapWithEngines(AudioEngineType.ANDROID_AUDIO_FX, AudioEngineType.NOTHING_DSP))
        assertFalse(canOverlapWithEngines(AudioEngineType.NOTHING_DSP, AudioEngineType.ANDROID_AUDIO_FX))
        assertTrue(canOverlapWithEngines(AudioEngineType.NOTHING_DSP, AudioEngineType.FAUST_DSP_ENGINE))
        val a = PcmOwnership()
        val b = PcmOwnership()
        a.markAudioFxActive()
        b.request(AudioEngineType.FAUST_DSP_ENGINE)
        b.markActive(AudioEngineType.FAUST_DSP_ENGINE)
        assertTrue(a.ownsAudioFx())
        assertFalse(b.ownsAudioFx())
    }
}
