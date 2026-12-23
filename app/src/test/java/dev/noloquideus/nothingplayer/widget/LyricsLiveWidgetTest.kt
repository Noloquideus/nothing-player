package dev.noloquideus.nothingplayer.widget

import dev.noloquideus.nothingplayer.lyrics.LrcParser
import org.junit.Assert.*
import org.junit.Test

class LyricsLiveWidgetTest {
    private val lines = LrcParser.parse("[00:02.00] First\n[00:04.50] Second\n[00:06.00]\n[00:10.00] Final")

    @Test fun beforeFirstTimestampShowsUpcomingWithoutFalseCurrent() {
        val cue = selectLyricsLiveCue(lines, 1_999L)
        assertTrue(cue.beforeFirst)
        assertNull(cue.current)
        assertEquals("First", cue.next)
    }

    @Test fun respectsCueBoundariesAndBackwardSeeking() {
        assertEquals(LyricsLiveCue("First", "Second", false), selectLyricsLiveCue(lines, 2_000L))
        assertEquals(LyricsLiveCue("Second", "Final", false), selectLyricsLiveCue(lines, 4_500L))
        assertEquals(LyricsLiveCue("First", "Second", false), selectLyricsLiveCue(lines, 3_900L))
    }

    @Test fun emptyCueClearsStaleTextAndEndHasNoFictitiousNext() {
        assertEquals(LyricsLiveCue(null, "Final", false), selectLyricsLiveCue(lines, 6_000L))
        assertEquals(LyricsLiveCue("Final", null, false), selectLyricsLiveCue(lines, 12_000L))
        assertEquals(LyricsLiveCue(null, null, false), selectLyricsLiveCue(emptyList(), 12_000L))
    }

    @Test fun progressIsClampedAndUnknownDurationDoesNotAnimate() {
        assertEquals(500, lyricsLiveProgress(1000L, 2000L))
        assertEquals(1000, lyricsLiveProgress(3000L, 2000L))
        assertEquals(0, lyricsLiveProgress(-1L, 2000L))
        assertEquals(0, lyricsLiveProgress(3000L, 0L))
    }
}