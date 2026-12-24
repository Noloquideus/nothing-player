package dev.noloquideus.nothingplayer.widget

import org.junit.Assert.*
import org.junit.Test

class RecognitionWidgetLaunchRequestsTest {
    @Test fun onlyActivePhasesAreCancellable() {
        assertFalse(WidgetRecognitionState().busy)
        assertTrue(WidgetRecognitionState(WidgetRecognitionPhase.LISTENING).busy)
        assertTrue(WidgetRecognitionState(WidgetRecognitionPhase.MATCHING).busy)
        assertFalse(WidgetRecognitionState.message(1).busy)
        assertFalse(WidgetRecognitionState.found("Title", "Artist").busy)
    }
    @Test fun matchedResultKeepsSongMetadata() {
        val result = WidgetRecognitionState.found("Title", "Artist")
        assertEquals(WidgetRecognitionPhase.FOUND, result.phase)
        assertEquals("Title", result.title)
        assertEquals("Artist", result.artist)
    }
}
