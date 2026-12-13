package dev.noloquideus.nothingplayer.data

import dev.noloquideus.nothingplayer.lyrics.GeniusLyricsRepository
import dev.noloquideus.nothingplayer.lyrics.LyricDownLyricsRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsKind
import dev.noloquideus.nothingplayer.lyrics.LyricsLookupRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsLookup
import dev.noloquideus.nothingplayer.lyrics.LrcParser
import dev.noloquideus.nothingplayer.lyrics.GeniusCandidate
import kotlinx.coroutines.CancellationException

/** Provider boundary for plain/synced lyrics. */
interface LyricsRepository {
    suspend fun search(query: String): List<GeniusCandidate>
    suspend fun lookup(artist: String, title: String, durationMs: Long = 0L): Pair<String, String>
    suspend fun plain(title: String, artist: String): String
    suspend fun synced(title: String, artist: String): String
}

class DefaultTrackLyricsRepository(
    private val providers: LyricsLookup = LyricsLookupRepository(),
    private val metadataSearch: GeniusLyricsRepository = GeniusLyricsRepository(),
    private val lyricDown: LyricDownLyricsRepository = LyricDownLyricsRepository(),
) : LyricsRepository {
    override suspend fun plain(title: String, artist: String): String = providers.first(title, artist, LyricsKind.PLAIN)?.plain.orEmpty()
    override suspend fun synced(title: String, artist: String): String = providers.first(title, artist, LyricsKind.SYNCED)?.lrc.orEmpty()
    override suspend fun lookup(artist: String, title: String, durationMs: Long): Pair<String, String> = try {
        if (LyricDownLyricsRepository.isKizaru99Problems(artist, title)) {
            val lrc = lyricDown.fetchKizaru99Problems()
            LrcParser.parse(lrc).joinToString("\n") { it.text } to lrc
        } else {
            val synced = providers.first(title, artist, LyricsKind.SYNCED, durationMs)
            val plain = providers.first(title, artist, LyricsKind.PLAIN, durationMs)
            plain?.plain.orEmpty().ifBlank { synced?.plain.orEmpty() } to synced?.lrc.orEmpty()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        "" to ""
    }
    override suspend fun search(query: String): List<GeniusCandidate> = metadataSearch.search(query)
}

/** Compatibility alias for callers migrated in a later step. */
typealias TrackLyricsRepository = LyricsRepository
