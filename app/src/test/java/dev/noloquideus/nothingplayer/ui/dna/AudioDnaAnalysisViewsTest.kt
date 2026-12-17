package dev.noloquideus.nothingplayer.ui.dna

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioDnaAnalysisViewsTest {
    @Test
    fun `spectral bands ignore malformed and negative values`() {
        assertEquals(listOf(1.0, 2.5), parseSpectralBands("1,broken,-2, 2.5"))
        assertTrue(parseSpectralBands(null).isEmpty())
    }

    @Test
    fun `structure parser safely handles absent and malformed data`() {
        assertTrue(parseStructure(null).isEmpty())
        assertTrue(parseStructure("").isEmpty())
        assertTrue(parseStructure("not-json").isEmpty())
    }

    @Test
    fun `structure parser returns empty for invalid or inverted ranges`() {
        assertTrue(parseStructure("not-json").isEmpty())
        assertTrue(parseStructure("[{\"label\":\"Bad\",\"startMs\":20,\"endMs\":10}]").isEmpty())
    }
}
