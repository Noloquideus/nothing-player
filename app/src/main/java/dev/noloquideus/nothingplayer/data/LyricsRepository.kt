package dev.noloquideus.nothingplayer.data

import dev.noloquideus.nothingplayer.lyrics.GeniusLyricsRepository
import dev.noloquideus.nothingplayer.lyrics.LyricDownLyricsRepository
import dev.noloquideus.nothingplayer.lyrics.LyricsKind
import dev.noloquideus.nothingplayer.lyrics.LyricsLookupRepository
import dev.noloquideus.nothingplayer.lyrics.LrcParser

/** Provider boundary for plain/synced lyrics. */
interface LyricsRepository {
    suspend fun lookup(artist: String, title: String, durationMs: Long = 0L): Pair<String, String>
    suspend fun plain(title: String, artist: String): String
    suspend fun synced(title: String, artist: String): String
}

class DefaultTrackLyricsRepository(
    private val providers: LyricsLookupRepository = LyricsLookupRepository(),
    private val metadataSearch: GeniusLyricsRepository = GeniusLyricsRepository(),
    private val lyricDown: LyricDownLyricsRepository = LyricDownLyricsRepository(),
) : LyricsRepository {
    override suspend fun plain(title: String, artist: String): String = providers.first(title, artist, LyricsKind.PLAIN)?.plain.orEmpty()
    override suspend fun synced(title: String, artist: String): String = providers.first(title, artist, LyricsKind.SYNCED)?.lrc.orEmpty()
    override suspend fun lookup(artist: String, title: String, durationMs: Long): Pair<String, String> = runCatching {
        if (LyricDownLyricsRepository.isKizaru99Problems(artist, title)) {
            val lrc = lyricDown.fetchKizaru99Problems()
            return@runCatching LrcParser.parse(lrc).joinToString("\n") { it.text } to lrc
        }
        val synced = providers.first(title, artist, LyricsKind.SYNCED, durationMs)
        val plain = providers.first(title, artist, LyricsKind.PLAIN, durationMs)
        plain?.plain.orEmpty().ifBlank { synced?.plain.orEmpty() } to synced?.lrc.orEmpty()
    }.getOrDefault("" to "")
    suspend fun search(query: String) = metadataSearch.search(query)
}

/** Compatibility alias for callers migrated in a later step. */
typealias TrackLyricsRepository = LyricsRepository
