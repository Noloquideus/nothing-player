package dev.noloquideus.nothingplayer.ui.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryScrollPositionsTest {
    private val library = LibraryScrollScope(false, "default", null)
    private val search = LibraryScrollScope(true, "default", null)
    private val sorted = LibraryScrollScope(false, "title", null)

    @Test fun restoresTrackAndPixelOffsetAfterRowsMove() {
        val positions = LibraryScrollPositions()
        positions.save(library, LibraryScrollAnchor("track:b", 2, 19))

        assertEquals(LibraryScrollAnchor("track:b", 3, 19),
            positions.restore(library, listOf("header", "track:new", "track:a", "track:b")))
    }

    @Test fun searchAndSortDoNotOverwriteNormalLibrary() {
        val positions = LibraryScrollPositions()
        positions.save(library, LibraryScrollAnchor("track:b", 2, 13))
        positions.save(search, LibraryScrollAnchor("track:a", 1, 6))
        positions.save(sorted, LibraryScrollAnchor("track:c", 3, 2))

        val keys = listOf("header", "track:a", "track:b", "track:c")
        assertEquals(LibraryScrollAnchor("track:b", 2, 13), positions.restore(library, keys))
        assertEquals(LibraryScrollAnchor("track:a", 1, 6), positions.restore(search, keys))
        assertEquals(LibraryScrollAnchor("track:c", 3, 2), positions.restore(sorted, keys))
    }

    @Test fun queueScrollIsIndependentOfLibraryAndFollowsMovedTrack() {
        val positions = LibraryScrollPositions()
        val queue = LibraryScrollScope(false, "queue", null)
        positions.save(library, LibraryScrollAnchor("track:a", 1, 10))
        positions.save(queue, LibraryScrollAnchor("track:b", 2, 20))
        assertEquals(LibraryScrollAnchor("track:b", 1, 20), positions.restore(queue, listOf("header", "track:b", "track:a")))
        assertEquals(LibraryScrollAnchor("track:a", 1, 10), positions.restore(library, listOf("header", "track:a", "track:b")))
    }

    @Test fun missingTrackFallsBackToNearestValidIndex() {
        val positions = LibraryScrollPositions()
        positions.save(library, LibraryScrollAnchor("track:deleted", 5, 21))
        assertEquals(LibraryScrollAnchor("track:b", 2, 0),
            positions.restore(library, listOf("header", "track:a", "track:b")))
        assertNull(positions.restore(library, emptyList()))
    }

    @Test fun brandNewContextHasNoSavedPosition() {
        assertNull(LibraryScrollPositions().restore(library, listOf("header")))
    }

    @Test fun savedPositionSurvivesNewApplicationScopeWithoutRepeatedWrites() {
        val storage = mutableMapOf<LibraryScrollScope, LibraryScrollAnchor>()
        var writes = 0
        fun newPositions() = LibraryScrollPositions(storage::get) { scope, anchor ->
            writes++
            storage[scope] = anchor
        }
        val positions = newPositions()
        val anchor = LibraryScrollAnchor("track:b", 2, 11)
        positions.save(library, anchor)
        positions.save(library, anchor)
        assertEquals(1, writes)
        assertEquals(anchor, newPositions().restore(library, listOf("header", "track:a", "track:b")))
        val artist = library.copy(artistId = 123)
        positions.save(artist, anchor)
        assertNull(newPositions().restore(artist, listOf("header", "track:a", "track:b")))
    }
}
