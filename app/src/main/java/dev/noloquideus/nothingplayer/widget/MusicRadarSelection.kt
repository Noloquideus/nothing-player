package dev.noloquideus.nothingplayer.widget

import dev.noloquideus.nothingplayer.data.AlbumEntity
import dev.noloquideus.nothingplayer.data.AlbumTrackEntity
import dev.noloquideus.nothingplayer.model.Track
import kotlin.random.Random

internal data class RadarAlbum(val id: Long, val title: String, val tracks: List<Track>)

/** Only local audio goes into Radar queues: online-only or removed entries are never picked. */
internal object MusicRadarSelection {
    fun localTracks(tracks: List<Track>): List<Track> = tracks.filter { track ->
        val location = track.localFilePath?.takeIf(String::isNotBlank)
        track.isAvailable && track.uri.isNotBlank() && if (location != null) {
            // Legacy file paths and shared SAF URIs are both supported by audioLocationUri.
            location.startsWith("content:") || location.startsWith("file:") ||
                !location.contains("://")
        } else {
            track.uri.startsWith("content:") || track.uri.startsWith("file:")
        }
    }.distinctBy(Track::uri).sortedBy(Track::sortOrder)

    fun albumQueues(albums: List<AlbumEntity>, memberships: List<AlbumTrackEntity>, tracks: List<Track>): List<RadarAlbum> {
        val library = localTracks(tracks).associateBy(Track::uri)
        val byAlbum = memberships.groupBy { it.albumId }
        return albums.mapNotNull { album ->
            val queue = byAlbum[album.id].orEmpty().sortedBy { it.sortOrder }
                .mapNotNull { entry -> library[entry.trackUri]?.let(entry::applyTo) }
                .distinctBy(Track::uri)
            if (queue.isEmpty()) null else RadarAlbum(album.id, album.title, queue)
        }
    }

    /** Random order with the current item last, so repeated taps usually discover something new. */
    fun <T> randomOrder(items: List<T>, random: Random = Random.Default, isCurrent: (T) -> Boolean): List<T> {
        val (current, other) = items.partition(isCurrent)
        return other.shuffled(random) + current.shuffled(random)
    }
}