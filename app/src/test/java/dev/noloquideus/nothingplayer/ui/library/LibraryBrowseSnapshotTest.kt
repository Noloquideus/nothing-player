package dev.noloquideus.nothingplayer.ui.library

import dev.noloquideus.nothingplayer.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LibraryBrowseSnapshotTest {
    private val track = Track("one", "Title", "Artist", 1000L, artwork = byteArrayOf(1, 2))

    @Test fun queueModePreservesMembershipOrderAndRefreshesMetadata() {
        val second = track.copy(uri = "two", title = "Other")
        val third = track.copy(uri = "three", title = "Catalog only")
        val updated = track.copy(title = "Updated")
        assertEquals(listOf(second, updated), queueBrowseTracks(listOf(second, track), listOf(updated, third, second), ""))
        assertEquals(listOf(updated), queueBrowseTracks(listOf(second, track), listOf(updated, second), "upda"))
        assertEquals(listOf(second, updated), queueBrowseTracks(listOf(second, track), listOf(updated, second), "ARTIST"))
        assertEquals(emptyList<Track>(), queueBrowseTracks(emptyList(), listOf(track), ""))
    }

    @Test fun listeningCountersDoNotChangeVisibleRows() {
        val update = track.copy(artwork = byteArrayOf(1, 2), playCount = 1, lastPlayedAt = 100L, totalPlayedMs = 5000L)
        assertEquals(LibraryTrackSnapshot(listOf(track)), LibraryTrackSnapshot(listOf(update)))
    }

    @Test fun actualRowChangesAndOrderingStillPublish() {
        val original = LibraryTrackSnapshot(listOf(track))
        listOf(track.copy(lyricsLrc = "changed"), track.copy(artistId = 5), track.copy(sortOrder = 7),
            track.copy(title = "changed"), track.copy(isAvailable = false), track.copy(artwork = byteArrayOf(3)))
            .forEach { assertNotEquals(original, LibraryTrackSnapshot(listOf(it))) }
        val second = track.copy(uri = "two")
        assertNotEquals(LibraryTrackSnapshot(listOf(track, second)), LibraryTrackSnapshot(listOf(second, track)))
    }
}
