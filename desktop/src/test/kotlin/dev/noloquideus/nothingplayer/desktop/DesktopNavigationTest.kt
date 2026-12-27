package dev.noloquideus.nothingplayer.desktop

import org.junit.Assert.*
import org.junit.Test

class DesktopNavigationTest {
    @Test fun everyPageHasExactlyOneVisibleGroup() {
        val grouped = desktopSections.flatMap { it.pages }
        assertEquals(desktopPages.toSet(), grouped.toSet())
        assertEquals(grouped.size, grouped.distinct().size)
    }

    @Test fun backForwardAndNewRoute() {
        val history = DesktopNavigationHistory().open("Studio").open("Audio Lab")
        assertEquals("Studio", history.previous().page)
        assertEquals("Audio Lab", history.previous().next().page)
        assertEquals(emptyList<String>(), history.previous().open("Settings").forward)
        assertSame(history, history.open("unknown"))
        assertSame(history, history.open("Audio Lab"))
    }

    @Test fun customizedHiddenPagesAndOrder() {
        val section = sectionFor("Library")!!
        val design = DesktopDesign(tiles = mapOf("Library" to DesktopTileDesign(visible = false),
            "Queue" to DesktopTileDesign(visible = false), "Now playing" to DesktopTileDesign(order = -1)))
        assertTrue("Library" in section.visiblePages(design, "Now playing"))
        assertFalse("Queue" in section.visiblePages(design, "Now playing"))
        assertTrue("Queue" in section.visiblePages(design, "Queue"))
        assertEquals("Now playing", section.visiblePages(design, "Library").first())
    }
}
