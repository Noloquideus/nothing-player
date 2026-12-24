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
    @Test fun animationPlanRespectsMotionAndBitmapBudget() {
        assertNull(RecognitionAnimationPlan.create(0, 1080L * 2400))
        val plan = requireNotNull(RecognitionAnimationPlan.create(3000, 1080L * 2400))
        assertEquals(72, plan.frames)
        assertEquals(42, plan.intervalMs)
        assertTrue(plan.bytes <= 7L * 1024 * 1024)
        val small = requireNotNull(RecognitionAnimationPlan.create(3000, 720L * 1280))
        assertTrue(small.bytes <= 3L * 720 * 1280)
        assertNull(RecognitionAnimationPlan.create(3000, 1))
    }
}
