package dev.noloquideus.nothingplayer.settings

import org.junit.Assert.*
import org.junit.Test

class RgbColorsTest {
    @Test fun rgbChannelsRoundTripExactly() {
        val color = RgbColors.parse("#12ABEF")!!
        assertEquals(18, RgbColors.channel(color, 16))
        assertEquals(171, RgbColors.channel(color, 8))
        assertEquals(239, RgbColors.channel(color, 0))
        assertEquals("#12ABEF", RgbColors.hex(color))
        assertEquals("#12FFEF", RgbColors.hex(RgbColors.withChannel(color, 8, 255)))
        assertEquals("#00ABEF", RgbColors.hex(RgbColors.withChannel(color, 16, -1)))
        assertNull(RgbColors.parse("#12345"))
        assertNull(RgbColors.parse("-12345"))
    }

    @Test fun paletteSavesUniqueColorsAndRestoresExactValues() {
        val red = RgbColors.parse("FF101B")!!
        val blue = RgbColors.parse("3998FF")!!
        val saved = RgbColors.add(RgbColors.add(listOf(red), blue), red)
        assertEquals(listOf(red, blue), RgbColors.decode(RgbColors.encode(saved)))
        assertEquals(listOf(blue), RgbColors.remove(saved, red))
        assertEquals(listOf(red, blue), RgbColors.decode("#FF101B,invalid,#3998FF,#FF101B"))
    }

    @Test fun fullPaletteNeverSilentlyDiscardsSavedColors() {
        val full = List(RgbColors.MAX_SAVED) { RgbColors.opaque(it) }
        assertEquals(full, RgbColors.add(full, 0xFFFF101B.toInt()))
    }
}
