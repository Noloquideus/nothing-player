package dev.noloquideus.nothingplayer.download

import java.net.URLEncoder
import java.text.Normalizer
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import dev.noloquideus.nothingplayer.data.ArtistNameParser

enum class MusicSource(val label: String, val host: String) {
    MUZOFOND("Muzofond", "muzofond.fm"),
    TUNEMIR("TuneMir", "tunemir.com"),
    HITMO("Hitmo", "music.hitmo.net"),
    MP3PARTY("MP3Party", "mp3party.net"),
    MUZKIT("Muzkit", "muzkit.net"),
    MUSOPEN("Musopen", "musopen.org");

    fun searchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        return when (this) {
            MUZOFOND -> "https://muzofond.fm/music?q=$encoded"
            TUNEMIR -> "https://tunemir.com/index.php?do=search&subaction=search&story=$encoded"
            HITMO -> "https://music.hitmo.net/search/${encoded.replace("+", "%20")}"
            MP3PARTY -> "https://mp3party.net/search?q=$encoded"
            MUZKIT -> "https://muzkit.net/index.php?do=search&subaction=search&story=$encoded"
            MUSOPEN -> "https://musopen.org/ru/music/?query=$encoded"
        }
    }
}

data class MusicSearchResult(
    val source: MusicSource,
    val title: String,
    val artist: String,
    val pageUrl: String,
    val artworkUrl: String? = null,
    val audioUrl: String? = null,
    val browseOnly: Boolean = false,
) {
    val canImport: Boolean get() = !browseOnly && source != MusicSource.MUZKIT &&
        (audioUrl != null || source == MusicSource.HITMO || source == MusicSource.MP3PARTY || source == MusicSource.MUZOFOND)
}

data class MusicSearchOutcome(
    val results: List<MusicSearchResult>,
    val errors: Map<MusicSource, String>,
)

data class MusicSearchGroup(
    val key: String,
    val title: String,
    val artist: String,
    val options: List<MusicSearchResult>,
)

fun groupMusicResults(results: List<MusicSearchResult>): List<MusicSearchGroup> {
    val grouped = linkedMapOf<String, MutableList<MusicSearchResult>>()
    results.forEach { result ->
        // A browse-only catalog entry is a navigation action, not a recording.
        val key = if (result.browseOnly) "browse:${result.source.name}"
        else musicIdentity(result.title, result.artist) ?: "${result.source.name}:${result.pageUrl}"
        grouped.getOrPut(key) { mutableListOf() }.add(result)
    }
    return grouped.map { (key, options) ->
        val representative = options.first()
        MusicSearchGroup(key, representative.title, representative.artist, options)
    }
}

fun musicIdentity(title: String, artist: String): String? {
    val cleanTitle = normalizedMusicName(title)
    val cleanArtist = normalizedMusicName(artist)
    if (cleanTitle.isBlank() || cleanArtist.isBlank() || cleanArtist in setOf("unknown artist", "неизвестный исполнитель")) return null
    val artists = ArtistNameParser.split(artist).map(::normalizedMusicName).sorted().joinToString("+")
    return "$cleanTitle|$artists"
}

private fun normalizedMusicName(value: String): String = Normalizer.normalize(value.lowercase(), Normalizer.Form.NFKC)
    .replace('ё', 'е')
    .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
    .trim()
    .replace(Regex("\\s+"), " ")

/** Boundary for an external catalog; callers can supply an in-memory implementation. */
interface MusicSourceSearch {
    suspend fun search(query: String, sources: Set<MusicSource>): MusicSearchOutcome
}

class MusicSourceSearchRepository(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(14, TimeUnit.SECONDS).build(),
) : MusicSourceSearch {
    override suspend fun search(query: String, sources: Set<MusicSource>): MusicSearchOutcome = supervisorScope {
        val selected = sources.ifEmpty { MusicSource.entries.toSet() }
        val jobs = selected.map { source ->
            async(Dispatchers.IO) {
                source to try {
                    Result.success(searchOne(query, source))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Result.failure(error)
                }
            }
        }
        val completed = jobs.map { it.await() }
        val bySource = completed.associate { (source, result) -> source to result.getOrDefault(emptyList()) }
        val errors = completed.mapNotNull { (source, result) ->
            result.exceptionOrNull()?.let { source to (it.message ?: "Source unavailable") }
        }.toMap()
        val interleaved = buildList {
            val max = bySource.values.maxOfOrNull { it.size } ?: 0
            repeat(max) { index -> selected.forEach { source -> bySource[source]?.getOrNull(index)?.let(::add) } }
        }
        MusicSearchOutcome(interleaved, errors)
    }

    private suspend fun searchOne(query: String, source: MusicSource): List<MusicSearchResult> = withContext(Dispatchers.IO) {
        val url = source.searchUrl(query)
        if (source == MusicSource.MUSOPEN) {
            return@withContext listOf(MusicSearchResult(source, "Search Musopen", "Royalty-free music catalog", url, browseOnly = true))
        }
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        val html = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            response.body?.string() ?: error("Empty response")
        }
        val document = Jsoup.parse(html, url)
        val parsed = when (source) {
            MusicSource.MUZOFOND -> muzofond(document)
            MusicSource.TUNEMIR -> tunemir(document)
            MusicSource.HITMO -> hitmo(document)
            MusicSource.MP3PARTY -> mp3party(document)
            MusicSource.MUZKIT -> muzkit(document)
            MusicSource.MUSOPEN -> emptyList()
        }
        parsed.distinctBy(MusicSearchResult::pageUrl).take(20)
    }

    private fun muzofond(doc: Document) = doc.select("li.item:has(a[data-tracklink])").mapNotNull { row ->
        val link = row.selectFirst("a[data-tracklink]") ?: return@mapNotNull null
        result(
            MusicSource.MUZOFOND,
            row.selectFirst("span.track")?.text(), row.selectFirst("span.artist")?.text(), link.absUrl("href"),
            absolute(doc.baseUri(), row.attr("data-img")),
            absolute(doc.baseUri(), row.selectFirst("li.play")?.attr("data-url")),
        )
    }

    private fun tunemir(doc: Document) = doc.select(".track-item[data-link]").mapNotNull { row ->
        result(
            MusicSource.TUNEMIR,
            row.attr("data-title"), row.attr("data-subtitle"), absolute(doc.baseUri(), row.attr("data-link")),
            absolute(doc.baseUri(), row.attr("data-img")), absolute(doc.baseUri(), row.attr("data-src")),
        )
    }

    private fun hitmo(doc: Document) = doc.select("div.__adv_list_track").mapNotNull { row ->
        val link = row.selectFirst("a.__adv_name") ?: return@mapNotNull null
        result(
            MusicSource.HITMO,
            link.text(), row.selectFirst(".__adv_artist")?.text(), link.absUrl("href"),
            row.selectFirst("img[src]")?.absUrl("src"), null,
        )
    }

    private fun mp3party(doc: Document) = doc.select(".track__user-panel[data-js-id]").mapNotNull { row ->
        val link = row.selectFirst("a.track__title") ?: return@mapNotNull null
        result(
            MusicSource.MP3PARTY,
            row.attr("data-js-song-title"), row.attr("data-js-artist-name"), link.absUrl("href"),
            absolute(doc.baseUri(), row.attr("data-js-image")), row.attr("data-js-url"),
        )
    }

    private fun muzkit(doc: Document) = doc.select(".muzv-item[data-track]").mapNotNull { row ->
        val link = row.selectFirst("a[href]") ?: return@mapNotNull null
        result(
            MusicSource.MUZKIT,
            row.attr("data-title"), row.attr("data-artist"), link.absUrl("href"),
            absolute(doc.baseUri(), row.attr("data-img")), null,
        )
    }

    private fun result(source: MusicSource, rawTitle: String?, rawArtist: String?, rawPage: String?, rawArtwork: String?, rawAudio: String?): MusicSearchResult? {
        val title = rawTitle.orEmpty().replace("\u200b", "").trim()
        val page = rawPage.orEmpty().trim().toHttpUrlOrNull() ?: return null
        if (title.isBlank() || page.scheme != "https" || page.host != source.host) return null
        val audio = rawAudio.orEmpty().trim().takeIf { PublicAudioPageProvider.trustedAudioUrl(source, it) }
        return MusicSearchResult(source, title, rawArtist.orEmpty().trim().ifBlank { "Unknown artist" }, page.toString(), rawArtwork?.takeIf(String::isNotBlank), audio)
    }

    private fun absolute(base: String, value: String?): String? = value?.trim()?.takeIf(String::isNotBlank)
        ?.let { base.toHttpUrlOrNull()?.resolve(it)?.toString() }

    private companion object {
        const val USER_AGENT = "Mozilla/5.0 (Android; Nothing Player)"
    }
}
