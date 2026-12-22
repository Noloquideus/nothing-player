package dev.noloquideus.nothingplayer.glyph

import org.junit.Assert.*
import org.junit.Test

class LiveCoverSignalTest {
    private fun fft(vararg tones: Int, rate: Int = 48000): ByteArray = ByteArray(1024).apply {
        tones.forEach { hz -> this[((hz * size / rate).coerceIn(1, size / 2 - 1)) * 2] = 100 }
    }

    @Test fun silenceAndInvalidCaptureAreNeutral() {
        assertEquals(LiveCoverBands(), LiveCoverSignal.fromFft(ByteArray(1024), 48000000, LiveCoverBands()))
        assertEquals(LiveCoverBands(), LiveCoverSignal.fromFft(null, 48000000, LiveCoverBands(1f, 1f, 1f)))
        assertEquals(LiveCoverBands(), LiveCoverSignal.fromFft(fft(100), 0, LiveCoverBands()))
    }

    @Test fun bassAndVocalRangeHaveIndependentResponse() {
        val bass = LiveCoverSignal.fromFft(fft(120), 48000000, LiveCoverBands())
        val voice = LiveCoverSignal.fromFft(fft(1000), 48000000, LiveCoverBands())
        assertTrue(bass.bass > .3f)
        assertEquals(0f, bass.presence, 0f)
        assertTrue(bass.percussion > .5f)
        assertTrue(voice.presence > .3f)
        assertEquals(0f, voice.bass, 0f)
        assertEquals(0f, voice.percussion, 0f)
    }

    @Test fun highFrequencyAndBassAttackTriggerPercussion() {
        val high = LiveCoverSignal.fromFft(fft(6500), 48000000, LiveCoverBands())
        assertTrue(high.percussion > .2f)
        assertEquals(0f, high.presence, 0f)
        val decay = LiveCoverSignal.fromFft(ByteArray(1024), 48000000, high)
        assertTrue(decay.percussion in 0f..high.percussion && decay.percussion < high.percussion)
    }

    @Test fun sampleRateIsRespected() {
        val voice = LiveCoverSignal.fromFft(fft(1000, rate = 44100), 44100000, LiveCoverBands())
        assertTrue(voice.presence > .3f)
        assertEquals(0f, voice.bass, 0f)
    }
}
