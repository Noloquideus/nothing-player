package dev.noloquideus.nothingplayer.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SignalPathTrackerTest {
    @Test fun matchingRatesAreOnlyAnAppStageComparison() {
        val path = SignalPathSnapshot(
            sinkInput = SignalPathFormat(rate = 44_100, channels = 2, encoding = 2, mime = "audio/raw"),
            output = SignalPathFormat(rate = 44_100, channels = 2, encoding = 2),
        )
        assertEquals(SignalRateComparison.MATCH, path.rateComparison)
        // No independently measured route is fabricated from format equality.
        assertEquals(emptyList<String>(), path.outputRoutes)
        assertNull(path.activeEngine)
    }

    @Test fun differentRatesAreDetected() {
        assertEquals(SignalRateComparison.DIFFERENT, compareSignalRates(44_100, 48_000))
        assertEquals(SignalRateComparison.DIFFERENT, compareSignalRates(96_000, 44_100))
    }

    @Test fun absentOrInvalidRatesRemainUnknown() {
        assertEquals(SignalRateComparison.UNMEASURED, compareSignalRates(null, 48_000))
        assertEquals(SignalRateComparison.UNMEASURED, compareSignalRates(44_100, null))
        assertEquals(SignalRateComparison.UNMEASURED, compareSignalRates(-1, 48_000))
        assertEquals(SignalRateComparison.UNMEASURED, compareSignalRates(0, 0))
        assertEquals(SignalRateComparison.UNMEASURED, SignalPathSnapshot().rateComparison)
    }
}
