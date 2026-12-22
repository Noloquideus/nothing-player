package dev.noloquideus.nothingplayer.recognition

import org.junit.Assert.*
import org.junit.Test

class RecognitionAppearanceTest {
    @Test fun allStylesPersistAndUnknownValuesFallBack() {
        for (style in RecognitionButtonStyle.entries) assertEquals(style, RecognitionButtonStyle.fromStored(style.name))
        assertEquals(RecognitionButtonStyle.MATRIX, RecognitionButtonStyle.fromStored(null))
        assertEquals(RecognitionButtonStyle.MATRIX, RecognitionButtonStyle.fromStored("missing"))
        assertEquals(6, RecognitionButtonStyle.entries.size)
    }

    @Test fun realSignalIsBoundedAndMissingSignalIsSilent() {
        assertEquals(0f, RecognitionVisualSignal.energy(emptyList()), 0f)
        assertEquals(0f, RecognitionVisualSignal.sample(emptyList(), 1, 13), 0f)
        assertEquals(0f, RecognitionVisualSignal.sample(listOf(Float.NaN), 1, 13), 0f)
        assertEquals(1f, RecognitionVisualSignal.sample(listOf(2f), 1, 13), 0f)
        assertEquals(.5f, RecognitionVisualSignal.energy(listOf(0f, 1f)), .001f)
    }

    @Test fun demoIsBoundedSeparateAndChangesOverTime() {
        val first = RecognitionVisualSignal.demo(0f)
        val second = RecognitionVisualSignal.demo(1.7f)
        assertEquals(13, first.size)
        assertTrue(first.all { it in 0f..1f })
        assertNotEquals(first, second)
        assertEquals(.5f, RecognitionVisualSignal.demoProgress(Math.PI.toFloat()), .001f)
    }
}
