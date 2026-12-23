package dev.noloquideus.nothingplayer.data

import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy.AudioStatus
import dev.noloquideus.nothingplayer.data.LibraryDoctorPolicy.Probe
import dev.noloquideus.nothingplayer.model.Track
import org.junit.Assert.*
import org.junit.Test

class LibraryDoctorPolicyTest {
    private fun track(uri: String, title: String = "Song", artist: String = "Artist", plays: Int = 0, storedHash: String? = null) =
        Track(uri, title, artist, 10_000L, playCount = plays, audioHash = storedHash)

    @Test fun exactDuplicatesUseVerifiedHashesAndPreserveMostPlayed() {
        val a = track("a", plays = 2, storedHash = "old")
        val b = track("b", plays = 10)
        val c = track("c", plays = 0, storedHash = "same")
        val d = track("d", storedHash = "same")
        val groups = LibraryDoctorPolicy.exactDuplicates(listOf(
            Probe(a, AudioStatus.READABLE, "same"), Probe(b, AudioStatus.READABLE, "same"),
            Probe(c, AudioStatus.READABLE, "other"), Probe(d, AudioStatus.UNREADABLE, "same"),
        ))
        assertEquals(1, groups.size)
        assertEquals("b", groups.single().keep.uri)
        assertEquals(listOf("a"), groups.single().extras.map { it.uri })
    }

    @Test fun metadataMatchWithDifferentAudioIsOnlyPossibleDuplicate() {
        val a = Probe(track("a", "Song", "Artist"), AudioStatus.READABLE, "a")
        val b = Probe(track("b", " song ", "artist"), AudioStatus.READABLE, "b")
        val c = Probe(track("c", "Song", "Artist"), AudioStatus.INACCESSIBLE, "a")
        assertTrue(LibraryDoctorPolicy.exactDuplicates(listOf(a, b, c)).isEmpty())
        assertEquals(setOf("a", "b"), LibraryDoctorPolicy.possibleDuplicates(listOf(a, b, c)).map { it.uri }.toSet())
    }

    @Test fun unavailableFilesCannotBeGroupedUsingOldHashes() {
        val missing = track("missing", storedHash = "old")
        val readable = track("valid", storedHash = "old")
        assertTrue(LibraryDoctorPolicy.exactDuplicates(listOf(
            Probe(missing, AudioStatus.INACCESSIBLE), Probe(readable, AudioStatus.READABLE, "old"),
        )).isEmpty())
    }

    @Test fun tagFixNormalizesAndUsesOnlyEmbeddedPlaceholderReplacements() {
        val original = track("a", "  My\t  Song  ", "Unknown artist")
        val fix = LibraryDoctorPolicy.tagFix(Probe(original, AudioStatus.READABLE, embeddedTitle = "Different title", embeddedArtist = " Real Artist "))!!
        assertEquals("My Song", fix.title)
        assertEquals("Real Artist", fix.artist)
    }

    @Test fun missingTagsAreFlaggedWithoutInventingMetadata() {
        val original = track("a", "Unknown track", "Unknown artist")
        val probe = Probe(original, AudioStatus.READABLE)
        assertTrue(LibraryDoctorPolicy.malformedTags(probe))
        assertNull(LibraryDoctorPolicy.tagFix(probe))
    }

    @Test fun validTagsAreNotOverwrittenByFileTags() {
        val original = track("a", "Song", "Artist")
        val probe = Probe(original, AudioStatus.READABLE, embeddedTitle = "Other title", embeddedArtist = "Other artist")
        assertFalse(LibraryDoctorPolicy.malformedTags(probe))
        assertNull(LibraryDoctorPolicy.tagFix(probe))
    }
}
