package dev.noloquideus.nothingplayer.widget

import dev.noloquideus.nothingplayer.data.AlbumEntity
import dev.noloquideus.nothingplayer.data.AlbumTrackEntity
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.model.TrackSource
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class MusicRadarSelectionTest {
    private fun track(uri: String, order: Long = 0, available: Boolean = true, location: String? = null, source: TrackSource = TrackSource.DEVICE) =
        Track(uri = uri, title = uri, artist = "Artist", durationMs = 1_000L, isAvailable = available, localFilePath = location, sortOrder = order, sourceType = source)

    @Test fun onlyLocalAvailableTracksEnterRadar() {
        val direct = track("content://music/1", 2)
        val downloaded = track("remote:download", 1, location = "/storage/music/download.mp3", source = TrackSource.YOUTUBE)
        val remote = track("https://example.test/stream", source = TrackSource.ONLINE)
        val missing = track("file:///song.mp3", available = false)
        val metadata = track("metadata:entry")
        val urlLocation = track("metadata:remote", location = "https://example.test/audio.mp3")
        assertEquals(listOf(downloaded.uri, direct.uri), MusicRadarSelection.localTracks(listOf(direct, downloaded, remote, missing, metadata, urlLocation, direct)).map(Track::uri))
    }

    @Test fun albumQueuePreservesMembershipOrderAndOverrides() {
        val one = track("content://music/one", 10)
        val two = track("content://music/two", 20)
        val missing = track("content://music/missing", available = false)
        val albums = listOf(AlbumEntity(id = 1, title = "Empty"), AlbumEntity(id = 2, title = "Mix"))
        val rows = listOf(
            AlbumTrackEntity(2, one.uri, 5), AlbumTrackEntity(2, two.uri, 1, glyphMode = "BEAT"),
            AlbumTrackEntity(1, missing.uri, 0), AlbumTrackEntity(2, "metadata:unknown", 3),
        )
        val queues = MusicRadarSelection.albumQueues(albums, rows, listOf(one, two, missing))
        assertEquals(listOf(2L), queues.map(RadarAlbum::id))
        assertEquals(listOf(two.uri, one.uri), queues.single().tracks.map(Track::uri))
        assertEquals("BEAT", queues.single().tracks.first().glyphMode)
    }

    @Test fun avoidsCurrentTrackWhenAlternativesExistWithoutLosingAnyCandidates() {
        val order = MusicRadarSelection.randomOrder(listOf("one", "two", "three"), Random(42)) { it == "one" }
        assertEquals("one", order.last())
        assertEquals(setOf("one", "two", "three"), order.toSet())
        assertEquals(listOf("one"), MusicRadarSelection.randomOrder(listOf("one"), Random(1)) { it == "one" })
        assertTrue(MusicRadarSelection.randomOrder(emptyList<String>(), Random(1)) { false }.isEmpty())
    }
}