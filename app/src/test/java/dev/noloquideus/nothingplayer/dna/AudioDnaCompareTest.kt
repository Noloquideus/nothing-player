package dev.noloquideus.nothingplayer.dna

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioDnaCompareTest {
    @Test fun camelotAcceptsEquivalentKeySpellings() {
        assertEquals(1f, harmonicCompatibility("C", "C"), 0.001f)
        assertEquals(1f, harmonicCompatibility("8A", "Am"), 0.001f)
        assertTrue(harmonicCompatibility("C", "G") > harmonicCompatibility("C", "F#"))
    }

    @Test fun unknownKeysDoNotPretendToBeCompatible() {
        assertEquals(0f, harmonicCompatibility("Unknown", "C"), 0.001f)
        assertEquals(0f, harmonicCompatibility("—", "8A"), 0.001f)
    }
}
