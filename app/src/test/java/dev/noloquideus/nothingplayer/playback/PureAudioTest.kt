package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.C
import android.media.AudioFormat
import org.junit.Assert.*
import org.junit.Test

class PureAudioTest {
    @Test fun exactMonoAndStereo16BitAreEligible() {
        val stereo = PurePcmFormat(44100, 2, C.ENCODING_PCM_16BIT)
        assertTrue(stereo.eligible(true, true, 1f, 1f, 1f, false))
        assertTrue(stereo.matches(44100, AudioFormat.CHANNEL_OUT_STEREO, C.ENCODING_PCM_16BIT))
        assertFalse(stereo.matches(48000, AudioFormat.CHANNEL_OUT_STEREO, C.ENCODING_PCM_16BIT))
        assertFalse(stereo.matches(44100, AudioFormat.CHANNEL_OUT_MONO, C.ENCODING_PCM_16BIT))
        assertFalse(stereo.matches(44100, AudioFormat.CHANNEL_OUT_STEREO, C.ENCODING_PCM_FLOAT))
        assertTrue(PurePcmFormat(48000, 1, C.ENCODING_PCM_16BIT).eligible(true, true, 1f, 1f, 1f, false))
    }

    @Test fun rejectsUnknownAndProcessedFormats() {
        val stereo = PurePcmFormat(44100, 2, C.ENCODING_PCM_16BIT)
        assertFalse(stereo.eligible(false, true, 1f, 1f, 1f, false))
        assertFalse(stereo.eligible(true, false, 1f, 1f, 1f, false))
        assertFalse(stereo.eligible(true, true, 1.1f, 1f, 1f, false))
        assertFalse(stereo.eligible(true, true, 1f, 0.9f, 1f, false))
        assertFalse(stereo.eligible(true, true, 1f, 1f, .5f, false))
        assertFalse(stereo.eligible(true, true, 1f, 1f, 1f, true))
        assertFalse(stereo.copy(channels = 6).eligible(true, true, 1f, 1f, 1f, false))
        assertFalse(stereo.copy(rate = 0).eligible(true, true, 1f, 1f, 1f, false))
        assertFalse(stereo.copy(encoding = C.ENCODING_PCM_FLOAT).eligible(true, true, 1f, 1f, 1f, false))
    }
}
