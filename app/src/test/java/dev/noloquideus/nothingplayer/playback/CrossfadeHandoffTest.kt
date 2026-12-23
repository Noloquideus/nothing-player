package dev.noloquideus.nothingplayer.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import org.junit.Assert.*
import org.junit.Test

class CrossfadeHandoffTest {
    @Test fun matchingAutomaticTransitionResumesAtSecondaryPosition() {
        assertEquals(2_300L, crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO, "b", "b", true, 2_300L, 10_000L))
    }

    @Test fun manualSkipNeverUsesOverlappingPosition() {
        assertNull(crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_SEEK, "b", "b", true, 2_300L, 10_000L))
        assertNull(crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED, "b", "b", true, 2_300L, 10_000L))
        assertNull(crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT, "b", "b", true, 2_300L, 10_000L))
    }

    @Test fun changedQueueOrUnavailableOverlapKeepsNaturalPlayback() {
        assertNull(crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO, "b", "c", true, 2_300L, 10_000L))
        assertNull(crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO, "b", "b", false, 2_300L, 10_000L))
        assertNull(crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO, null, "b", true, 2_300L, 10_000L))
    }

    @Test fun incomingPositionIsClampedOnlyWhenDurationKnown() {
        assertEquals(999L, crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO, "b", "b", true, 2_300L, 1_000L))
        assertEquals(2_300L, crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO, "b", "b", true, 2_300L, C.TIME_UNSET))
        assertEquals(0L, crossfadeHandoffPosition(Player.MEDIA_ITEM_TRANSITION_REASON_AUTO, "b", "b", true, -1L, 1_000L))
    }
}
