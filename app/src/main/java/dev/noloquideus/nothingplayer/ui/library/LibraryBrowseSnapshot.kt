package dev.noloquideus.nothingplayer.ui.library

import dev.noloquideus.nothingplayer.model.Track

/** A library refresh ignores listening counters, but not metadata used by row actions.
 * Track's general equality deliberately omits several such fields. */
internal class LibraryTrackSnapshot(val tracks: List<Track>) {
    override fun equals(other: Any?): Boolean = other is LibraryTrackSnapshot &&
        tracks.size == other.tracks.size && tracks.indices.all { index ->
            val left = tracks[index]
            val right = other.tracks[index]
            left == right && left.sortOrder == right.sortOrder && left.artistId == right.artistId &&
                left.audioHash == right.audioHash && left.lyricsLrc == right.lyricsLrc &&
                left.lyricsSource == right.lyricsSource && left.lyricsUpdatedAt == right.lyricsUpdatedAt
        }

    override fun hashCode(): Int = tracks.hashCode()
}

internal data class LibraryBrowseSnapshot(val scope: LibraryScrollScope, val rows: LibraryTrackSnapshot) {
    val tracks: List<Track> get() = rows.tracks
}
