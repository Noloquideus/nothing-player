package dev.noloquideus.nothingplayer.data

import dev.noloquideus.nothingplayer.model.Track
import java.text.Normalizer
import java.util.Locale

/** Pure, conservative rules: only byte-identical audio can be proposed for removal. */
internal object LibraryDoctorPolicy {
    enum class AudioStatus { NO_LOCAL_AUDIO, INACCESSIBLE, UNREADABLE, READABLE }

    data class Probe(
        val track: Track,
        val status: AudioStatus,
        val hash: String? = null,
        val bytes: Long = 0,
        val location: String? = null,
        val invalidArtwork: Boolean = false,
        val embeddedTitle: String? = null,
        val embeddedArtist: String? = null,
    )

    data class DuplicateGroup(val hash: String, val keep: Track, val extras: List<Track>)
    data class TagFix(val track: Track, val title: String, val artist: String)

    fun exactDuplicates(probes: List<Probe>): List<DuplicateGroup> = probes.asSequence()
        .filter { it.status == AudioStatus.READABLE && !it.hash.isNullOrBlank() }
        .groupBy { it.hash!! }.mapNotNull { (hash, entries) ->
            // Preserve a more complete/played entry, then keep the oldest library position.
            val sorted = entries.map { it.track }.distinctBy { it.uri }.sortedWith(
                compareByDescending<Track> { it.playCount }
                    .thenByDescending { (if (it.artwork?.isNotEmpty() == true) 1 else 0) + (if (it.lyrics.isNotBlank() || it.lyricsLrc.isNotBlank()) 1 else 0) }
                    .thenBy { it.sortOrder }.thenBy { it.uri },
            )
            if (sorted.size > 1) DuplicateGroup(hash, sorted.first(), sorted.drop(1)) else null
        }.sortedBy { it.keep.title.lowercase(Locale.ROOT) }

    fun possibleDuplicates(probes: List<Probe>): List<Track> = probes.asSequence()
        .filter { it.status == AudioStatus.READABLE && !unknownTitle(it.track.title) && !unknownArtist(it.track.artist) }
        .groupBy { normalize(it.track.artist).lowercase(Locale.ROOT) to normalize(it.track.title).lowercase(Locale.ROOT) }
        .values.filter { group -> group.size > 1 && group.mapNotNull { it.hash }.distinct().size > 1 }
        .flatten().map { it.track }.distinctBy { it.uri }.sortedBy { it.title.lowercase(Locale.ROOT) }

    fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFC)
        .map { if (it.isISOControl() || it.isWhitespace() || it.isSpaceChar()) ' ' else it }
        .joinToString("").replace(Regex(" +"), " ").trim()

    private fun Char.isSpaceChar(): Boolean = Character.isSpaceChar(this)

    fun unknownTitle(value: String): Boolean = normalize(value).lowercase(Locale.ROOT) in
        setOf("", "unknown", "unknown track", "untitled", "неизвестный трек", "без названия")

    fun unknownArtist(value: String): Boolean = normalize(value).lowercase(Locale.ROOT) in
        setOf("", "unknown", "unknown artist", "<unknown>", "неизвестный исполнитель", "неизвестный артист")

    fun tagFix(probe: Probe): TagFix? {
        val track = probe.track
        fun choose(old: String, embedded: String?, unknown: (String) -> Boolean): String {
            val clean = normalize(old)
            val embeddedClean = embedded?.let(::normalize).orEmpty()
            return when {
                unknown(clean) && !unknown(embeddedClean) -> embeddedClean
                // Do not turn a nonempty placeholder into an empty label.
                clean.isNotBlank() -> clean
                else -> old
            }
        }
        val title = choose(track.title, probe.embeddedTitle, ::unknownTitle)
        val artist = choose(track.artist, probe.embeddedArtist, ::unknownArtist)
        return if (title != track.title || artist != track.artist) TagFix(track, title, artist) else null
    }

    fun malformedTags(probe: Probe): Boolean = tagFix(probe) != null || unknownTitle(probe.track.title) || unknownArtist(probe.track.artist)
}

internal data class DoctorRepairResult(val attempted: Int, val changed: Int, val skipped: Int, val failed: Int)
