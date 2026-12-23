package dev.noloquideus.nothingplayer.playback

import dev.noloquideus.nothingplayer.model.Track
import org.junit.Assert.*
import org.junit.Test


class PlaybackPolicyTest {
    private fun track(id: String, available: Boolean = true) = Track(id, id, "artist", 10_000L, isAvailable = available)

    @Test fun loopNeverAppliesToAnotherTrack() {
        val loop = TrackLoop().setStart("a", 100).setEnd("a", 500)
        assertTrue(loop.isActiveFor("a"))
        assertNull(loop.seekTarget("a", 499))
        assertEquals(100L, loop.seekTarget("a", 500))
        assertNull(loop.seekTarget("b", 600))
        assertEquals(TrackLoop(), loop.transition("b"))
    }

    @Test fun queueRestoreNeverUsesRemovedTracksPosition() {
        assertEquals(0L, queueRestorePosition("removed", "saved", "next", 9_000, 7_000, true))
        assertEquals(9_000L, queueRestorePosition("same", "old", "same", 9_000, 7_000, true))
        assertEquals(7_000L, queueRestorePosition(null, "saved", "saved", 0, 7_000, true))
        assertEquals(0L, queueRestorePosition(null, "saved", "saved", 0, 7_000, false))
    }

    @Test fun refreshedCatalogPreservesExplicitQueueAndRemovesMissingItems() {
        val catalog = listOf(track("a"), track("b"), track("c", false), track("d"))
        assertEquals(listOf("b", "a"), reconcileQueueOrder(listOf("b", "c", "missing", "a"), catalog, catalog).map(Track::uri))
        assertEquals(catalog.filter(Track::isAvailable), reconcileQueueOrder(null, catalog, catalog))
        assertEquals(emptyList<Track>(), reconcileQueueOrder(emptyList(), catalog, catalog))
    }

    @Test fun playNextMovesBeforeOrAfterCurrentAndSupportsNewItems() {
        assertEquals(1, playNextInsertIndex(1, 0))
        assertEquals(2, playNextInsertIndex(1, 3))
        assertEquals(2, playNextInsertIndex(1, -1))
        assertEquals(listOf(3, 0, 2, 1), promoteShuffledNext(listOf(3, 0, 1, 2), 0, 2))
        assertEquals(listOf(3, 0, 2, 1), promoteShuffledNext(listOf(2, 3, 0, 1), 0, 2))
    }

    @Test fun retryBudgetsAreBoundedAcrossBrokenRepeatAllQueue() {
        val policy = PlaybackRetryPolicy()
        repeat(3) { assertTrue(policy.failure("a", false, false).retry) }
        assertFalse(policy.failure("a", false, false).retry)
        assertTrue(policy.canSkipTo("b"))
        assertFalse(policy.failure("b", false, true).retry)
        assertFalse(policy.canSkipTo("a"))
        assertFalse(policy.canSkipTo("b"))
        policy.reset()
        assertTrue(policy.failure("a", false, false).retry)
    }

    @Test fun oneRadioRetryBudgetUsesBackoff() {
        val policy = PlaybackRetryPolicy()
        assertEquals(listOf(1500L, 3000L, 4500L, 6000L), List(4) { policy.failure("radio:a", true, false).delayMs })
        assertFalse(policy.failure("radio:a", true, false).retry)
    }

    @Test fun pendingShufflePromotionExpiresIfQueueChangedBeforeDelivery() {
        val request = PendingPlayNext("a", "b", listOf("a", "b"), createdNanos = 100L)
        assertFalse(request.expired(200L))
        assertTrue(request.expired(3_000_000_101L))
    }

}
