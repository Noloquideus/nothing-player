package dev.noloquideus.nothingplayer.glyph

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecognitionGlyphRendererTest {
    @Test fun listeningUsesActualProgressAndLevel() {
        val empty = RecognitionGlyphRenderer.render(RecognitionGlyphState.Listening(0f, 0f), 0)
        val active = RecognitionGlyphRenderer.render(
            RecognitionGlyphState.Listening(1f, 0.8f, List(7) { 0.8f }), 0,
        )
        assertEquals(169, empty.brightness.size)
        assertTrue(active.brightness.count { it > 0.6f } > empty.brightness.count { it > 0.6f })
        assertTrue(active.brightness[6 * 13 + 6] > 0f)
    }

    @Test fun matchingAndAnalysisAnimateWithMonotonicTime() {
        assertNotEquals(
            RecognitionGlyphRenderer.render(RecognitionGlyphState.Matching, 0),
            RecognitionGlyphRenderer.render(RecognitionGlyphState.Matching, 400),
        )
        assertNotEquals(
            RecognitionGlyphRenderer.render(RecognitionGlyphState.Fingerprinting, 0),
            RecognitionGlyphRenderer.render(RecognitionGlyphState.Fingerprinting, 400),
        )
    }

    @Test fun resultShapesHaveDifferentMeanings() {
        val found = RecognitionGlyphRenderer.render(RecognitionGlyphState.Found, 700)
        val failed = RecognitionGlyphRenderer.render(RecognitionGlyphState.Failed, 700)
        val noMatch = RecognitionGlyphRenderer.render(RecognitionGlyphState.NoMatch, 700)
        assertNotEquals(found, failed)
        assertTrue(found.brightness[9 * 13 + 4] > 0f)
        assertTrue(failed.brightness[6 * 13 + 6] > 0f)
        assertEquals(7, noMatch.brightness.count { it > 0f })
    }

    @Test fun cancellationFadesOutWithinOneHundredTwentyMilliseconds() {
        val start = RecognitionGlyphRenderer.render(RecognitionGlyphState.Cancelled, 0)
        val end = RecognitionGlyphRenderer.render(RecognitionGlyphState.Cancelled, 120)
        assertTrue(start.brightness.sum() > end.brightness.sum())
        assertTrue(end.brightness.all { it == 0f })
    }
}
