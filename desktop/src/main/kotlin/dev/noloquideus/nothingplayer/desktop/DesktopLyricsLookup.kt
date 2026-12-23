package dev.noloquideus.nothingplayer.desktop

import dev.noloquideus.nothingplayer.lyrics.LrcParser
import dev.noloquideus.nothingplayer.lyrics.LrcLine
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import dev.noloquideus.nothingplayer.network.SharedHttpClient
import java.net.URLEncoder

enum class LyricsKind { SYNCED, PLAIN }

data class LyricsMatch(
    val title: String,
    val artist: String,
    val source: LyricsSource,
    val plain: String,
    val lrc: String = "",
    val creditUrl: String? = null,
    val durationMs: Long? = null,
)

data class LyricsSearchReport(val matches: List<LyricsMatch>, val failedSources: List<LyricsSource> = emptyList(), val counts: Map<LyricsSource, Int> = emptyMap())

/** Search providers are deliberately independent: a failed provider cannot hide the next one. */
interface LyricsLookup {
    suspend fun search(title: String, artist: String, kind: LyricsKind, sources: List<LyricsSource>, durationMs: Long = 0L): List<LyricsMatch>
    suspend fun searchReport(title: String, artist: String, kind: LyricsKind, sources: List<LyricsSource>, durationMs: Long = 0L): LyricsSearchReport =
        LyricsSearchReport(search(title, artist, kind, sources, durationMs))
    suspend fun first(title: String, artist: String, kind: LyricsKind, durationMs: Long = 0L): LyricsMatch?
}

class DesktopLyricsLookup(
    private val client: OkHttpClient = SharedHttpClient.metadata,
    private val musixmatchKey: String = "",
) : LyricsLookup {
    override suspend fun search(title: String, artist: String, kind: LyricsKind, sources: List<LyricsSource>, durationMs: Long): List<LyricsMatch> =
        searchReport(title, artist, kind, sources, durationMs).matches

    override suspend fun searchReport(
        title: String,
        artist: String,
        kind: LyricsKind,
        sources: List<LyricsSource>,
        durationMs: Long,
    ): LyricsSearchReport = withContext(Dispatchers.IO) {
        val ordered = sources.flatMap { source ->
            if (source == LyricsSource.AUTO) defaultSources(kind) else listOf(source)
        }.distinct()
        val outcomes = coroutineScope {
            ordered.map { source ->
                async {
                    try { Result.success(searchSource(source, title, artist, durationMs)) }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (error: Exception) { Result.failure<List<LyricsMatch>>(error) }
                }
            }.awaitAll()
        }
        val matches = outcomes.flatMap { it.getOrDefault(emptyList()) }.filter { match ->
            (if (kind == LyricsKind.SYNCED) LrcParser.parse(match.lrc).isNotEmpty() else match.plain.isNotBlank()) &&
                matchScore(title, artist, match) >= 1
        }.sortedWith(compareByDescending<LyricsMatch> { matchScore(title, artist, it) }
            .thenBy { durationDistance(durationMs, it) }
            .thenBy { ordered.indexOf(it.source) })
        LyricsSearchReport(matches, ordered.filterIndexed { index, _ -> outcomes[index].isFailure },
            ordered.associateWith { source -> matches.count { it.source == source } })
    }

    override suspend fun first(
        title: String,
        artist: String,
        kind: LyricsKind,
        durationMs: Long,
    ): LyricsMatch? = withContext(Dispatchers.IO) {
        automaticSources(kind).firstNotNullOfOrNull { source ->
            (try { searchSource(source, title, artist, durationMs) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { emptyList() })
                .filter { if (kind == LyricsKind.SYNCED) LrcParser.parse(it.lrc).isNotEmpty() else it.plain.isNotBlank() }
                .filter { durationMatches(durationMs, it) }
                .maxWithOrNull(compareBy<LyricsMatch> { matchScore(title, artist, it) }.thenBy { durationDistance(durationMs, it) })
                ?.takeIf { matchScore(title, artist, it) >= 2 }
        }
    }

    private fun defaultSources(kind: LyricsKind): List<LyricsSource> = when (kind) {
        LyricsKind.SYNCED -> listOf(LyricsSource.LRCLIB, LyricsSource.LRC_RED, LyricsSource.NETEASE)
        LyricsKind.PLAIN -> listOf(LyricsSource.GENIUS, LyricsSource.LRCLIB, LyricsSource.TXTSONG, LyricsSource.LYRICSTRANSLATE, LyricsSource.MUSIXMATCH, LyricsSource.LRC_RED, LyricsSource.NETEASE)
    }

    private fun automaticSources(kind: LyricsKind): List<LyricsSource> = when (kind) {
        LyricsKind.SYNCED -> listOf(LyricsSource.LRCLIB, LyricsSource.LRC_RED, LyricsSource.NETEASE)
        LyricsKind.PLAIN -> listOf(LyricsSource.GENIUS, LyricsSource.LRCLIB)
    }

    private suspend fun searchSource(source: LyricsSource, title: String, artist: String, durationMs: Long): List<LyricsMatch> = when (source) {
        LyricsSource.LRCLIB -> lrclib(title, artist)
        LyricsSource.LRC_RED -> lrcRed(title, artist, durationMs)
        LyricsSource.NETEASE -> netease(title, artist)
        LyricsSource.GENIUS -> genius(title, artist)
        LyricsSource.TXTSONG -> txtSong(title, artist)
        LyricsSource.LYRICSTRANSLATE -> lyricsTranslate(title, artist)
        LyricsSource.MUSIXMATCH -> musixmatch(title, artist)
        else -> emptyList()
    }

    private fun txtSong(title: String, artist: String): List<LyricsMatch> {
        val html = get("https://txtsong.com/search?query=${enc("$artist $title")}", BROWSER_AGENT)
        return Regex("<a href=\"(https://txtsong\\.com/\\d+-[\\p{L}\\p{N}-]+)\"\\s+class=\"track_item\"(.*?)</a>", RegexOption.DOT_MATCHES_ALL)
            .findAll(html).mapNotNull { card ->
                val url = card.groupValues[1]
                val name = Regex("track_item_heading_content.*?</svg></span>(.*?)</div>", RegexOption.DOT_MATCHES_ALL)
                    .find(card.groupValues[2])?.groupValues?.get(1)?.let(::htmlText).orEmpty()
                val performer = Regex("track_item_meta_artist.*?</svg></span>(.*?)</div>", RegexOption.DOT_MATCHES_ALL)
                    .find(card.groupValues[2])?.groupValues?.get(1)?.let(::htmlText).orEmpty()
                if (matchScore(title, artist, LyricsMatch(name, performer, LyricsSource.TXTSONG, "")) < 2) return@mapNotNull null
                Triple(url, name, performer)
            }.distinctBy { it.first }.take(5).mapNotNull { (url, name, performer) ->
                val page = runCatching { get(url, BROWSER_AGENT) }.getOrNull() ?: return@mapNotNull null
                val block = Regex("<div itemprop=\"articleBody\"[^>]*>(.*?)</div>", RegexOption.DOT_MATCHES_ALL)
                    .find(page)?.groupValues?.get(1).orEmpty()
                val plain = htmlText(block)
                if (plain.lines().count(String::isNotBlank) < 2) return@mapNotNull null
                LyricsMatch(name, performer, LyricsSource.TXTSONG, plain, creditUrl = url)
            }.toList()
    }

    private fun lyricsTranslate(title: String, artist: String): List<LyricsMatch> {
        val slug = "${artist.slug()}-${title.slug()}"
        val url = "https://lyricstranslate.com/en/$slug-lyrics.html"
        val page = get(url, BROWSER_AGENT)
        if (!page.contains("node-type-song")) return emptyList()
        val songBody = page.substringAfter("id=\"song-body\"", "").substringBefore("id=\"song-video-ad-holder\"")
        val plain = Regex("<div class=\"ll-[^\"]+\"[^>]*>(.*?)</div>", RegexOption.DOT_MATCHES_ALL)
            .findAll(songBody).map { htmlText(it.groupValues[1]) }.filter(String::isNotBlank).joinToString("\n")
        return if (plain.lines().count(String::isNotBlank) >= 2)
            listOf(LyricsMatch(title, artist, LyricsSource.LYRICSTRANSLATE, plain, creditUrl = url))
        else emptyList()
    }

    private fun musixmatch(title: String, artist: String): List<LyricsMatch> {
        val key = musixmatchKey
        if (key.isBlank()) return emptyList()
        val url = "https://api.musixmatch.com/ws/1.1/matcher.lyrics.get?q_track=${enc(title)}&q_artist=${enc(artist)}&apikey=${enc(key)}"
        val root = get(url, BROWSER_AGENT).obj()["message"]?.jsonObject ?: return emptyList()
        val code = root["header"]?.jsonObject?.string("status_code")
        if (code != "200") return emptyList()
        val plain = root["body"]?.jsonObject?.get("lyrics")?.jsonObject?.string("lyrics_body").orEmpty()
            .substringBefore("******* This Lyrics is NOT for Commercial use *******").trim()
        return if (plain.isNotBlank()) listOf(LyricsMatch(title, artist, LyricsSource.MUSIXMATCH, plain,
            creditUrl = "https://www.musixmatch.com/search/${enc("$artist $title")}")) else emptyList()
    }

    private fun String.slug(): String = lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-')
    private fun htmlText(raw:String):String{
        val doc=org.jsoup.Jsoup.parseBodyFragment(raw.replace(Regex("(?i)<br\\s*/?>|</p>"),"\n"))
        return doc.body().wholeText().trim()
    }

    private suspend fun lrclib(title: String, artist: String): List<LyricsMatch> {
        val cleanTitle = cleanQuery(title)
        val cleanArtist = cleanQuery(artist).takeUnless { it.equals("Unknown artist", true) }.orEmpty()
        val queries = (listOf(
            "q=${enc("$cleanArtist $cleanTitle".trim())}",
            "track_name=${enc(cleanTitle)}" + (if (cleanArtist.isBlank()) "" else "&artist_name=${enc(cleanArtist)}"),
            "q=${enc(cleanTitle)}",
        ) + listOfNotNull(latin("$cleanArtist $cleanTitle".trim()).takeIf { it != "$cleanArtist $cleanTitle".trim().lowercase(java.util.Locale.ROOT) }?.let { "q=${enc(it)}" })).distinct()
        val responses = coroutineScope { queries.map { query -> async { runCatching { get("https://lrclib.net/api/search?$query").array() } } }.awaitAll() }
        if (responses.all { it.isFailure }) throw responses.first().exceptionOrNull()!!
        return responses.flatMap { it.getOrDefault(JsonArray(emptyList())) }
            .distinctBy { item -> item.jsonObject.string("id").ifBlank { item.toString() } }
            .mapNotNull { item ->
            val row = item.jsonObject
            val name = row.string("trackName").ifBlank { row.string("name") }
            if (name.isBlank()) return@mapNotNull null
            val lrc = row.string("syncedLyrics")
            LyricsMatch(name, row.string("artistName"), LyricsSource.LRCLIB,
                row.string("plainLyrics").ifBlank { plainFromLrc(lrc) }, lrc,
                "https://lrclib.net/api/get/${row.string("id")}", row.string("duration").toDoubleOrNull()?.let { (it * 1000).toLong() })
        }
    }

    private suspend fun lrcRed(title: String, artist: String, durationMs: Long): List<LyricsMatch> {
        val hits = get("https://lrc.red/search.json?q=${enc("$artist $title")}", RED_AGENT)
            .obj().getValue("hits").jsonArray
        val candidates = hits.filter { item ->
            val row = item.jsonObject
            matchScore(title, artist, LyricsMatch(row.string("title"), row.string("artist"), LyricsSource.LRC_RED, "")) >= 1
        }.distinctBy { it.jsonObject.string("isrc") }.take(30)
        return loadDetails(candidates) { item ->
            val row = item.jsonObject
            val name = row.string("title")
            val performer = row.string("artist")
            val isrc = row.string("isrc")
            if (isrc.isBlank() || matchScore(title, artist, LyricsMatch(name, performer, LyricsSource.LRC_RED, "")) < 1) return@loadDetails null
            val url = "https://lrc.red/s/${enc(isrc)}.ttml"
            val ttml = runCatching { get(url, RED_AGENT) }.getOrNull() ?: return@loadDetails null
            val lrc = runCatching { ttmlToLrc(ttml) }.getOrNull().orEmpty()
            if (lrc.isBlank()) return@loadDetails null
            LyricsMatch(name, performer, LyricsSource.LRC_RED, plainFromLrc(lrc), lrc, "https://lrc.red/", row.string("duration").toDoubleOrNull()?.let { (it * 1000).toLong() })
        }
    }

    private suspend fun netease(title: String, artist: String): List<LyricsMatch> {
        val url = "https://music.163.com/api/search/get?s=${enc("$artist $title")}&type=1&limit=30&offset=0"
        val songs = get(url, NETEASE_AGENT).obj()["result"]?.jsonObject?.get("songs")?.jsonArray ?: return emptyList()
        return loadDetails(songs.distinctBy { it.jsonObject.string("id") }.take(30)) { item ->
            val row = item.jsonObject
            val id = row.string("id")
            val performer = row["artists"]?.jsonArray?.joinToString(", ") { it.jsonObject.string("name") }.orEmpty()
            val name = row.string("name")
            if (id.isBlank() || matchScore(title, artist, LyricsMatch(name, performer, LyricsSource.NETEASE, "")) < 1) return@loadDetails null
            val lyrics = runCatching { get("https://music.163.com/api/song/lyric?id=$id&lv=-1&kv=-1&tv=-1", NETEASE_AGENT).obj() }.getOrNull()
                ?: return@loadDetails null
            val lrc = lyrics["lrc"]?.jsonObject?.string("lyric").orEmpty().trim()
            if (lrc.isBlank()) return@loadDetails null
            LyricsMatch(name, performer, LyricsSource.NETEASE, plainFromLrc(lrc), lrc, "https://music.163.com/#/song?id=$id", row.string("duration").toLongOrNull())
        }
    }

    private fun genius(title: String, artist: String): List<LyricsMatch> {
        val hits = get("https://genius.com/api/search/multi?q=${enc("$artist $title")}", BROWSER_AGENT)
            .obj()["response"]?.jsonObject?.get("sections")?.jsonArray
            ?.firstOrNull { it.jsonObject.string("type") == "song" }?.jsonObject?.get("hits")?.jsonArray
            ?: return emptyList()
        return hits.take(5).mapNotNull { item ->
            val result = item.jsonObject["result"]?.jsonObject ?: return@mapNotNull null
            val name = result.string("title")
            val performer = result.string("primary_artist_names")
            val url = result.string("url")
            if (url.isBlank() || matchScore(title, artist, LyricsMatch(name, performer, LyricsSource.GENIUS, "")) < 2) return@mapNotNull null
            val html = runCatching { get(url, BROWSER_AGENT) }.getOrNull() ?: return@mapNotNull null
            val chunks = GENIUS_LYRICS.findAll(html).map { match ->
                htmlText(match.groupValues[1])
            }.filter(String::isNotBlank).toList()
            if (chunks.isEmpty()) return@mapNotNull null
            LyricsMatch(name, performer, LyricsSource.GENIUS, chunks.joinToString("\n"), creditUrl = url)
        }
    }

    private fun ttmlToLrc(xml:String):String{
        require(xml.length<=4_000_000){"TTML exceeds limit"}
        val factory=XMLInputFactory.newFactory()
        factory.setProperty(XMLInputFactory.SUPPORT_DTD,false)
        factory.setProperty("javax.xml.stream.isSupportingExternalEntities",false)
        val parser=factory.createXMLStreamReader(xml.reader())
        val lines=mutableListOf<LrcLine>();var start:Long?=null;val text=StringBuilder()
        try{
            while(parser.hasNext())when(parser.next()){
                XMLStreamConstants.START_ELEMENT->if(parser.localName=="p"){start=parser.getAttributeValue(null,"begin")?.let(::ttmlTime);text.clear()}
                XMLStreamConstants.CHARACTERS->if(start!=null)text.append(parser.text)
                XMLStreamConstants.END_ELEMENT->if(parser.localName=="p"){val line=text.toString().trim();if(start!=null&&line.isNotBlank())lines+=LrcLine(start!!,line);start=null}
            }
        }finally{parser.close()}
        return LrcParser.toLrc(lines)
    }

    private fun ttmlTime(raw: String): Long? {
        val parts = raw.split(':')
        return runCatching {
            when (parts.size) {
                1 -> (parts[0].toDouble() * 1000).toLong()
                2 -> ((parts[0].toLong() * 60 + parts[1].toDouble()) * 1000).toLong()
                3 -> ((parts[0].toLong() * 3600 + parts[1].toLong() * 60 + parts[2].toDouble()) * 1000).toLong()
                else -> return null
            }
        }.getOrNull()
    }

    // Bounded fan-out for providers that require one request per candidate.
    private suspend fun <T> loadDetails(candidates: List<T>, load: (T) -> LyricsMatch?): List<LyricsMatch> = coroutineScope {
        val deadline = System.nanoTime() + 24_000_000_000L
        val results = mutableListOf<LyricsMatch>()
        for (batch in candidates.chunked(4)) {
            if (System.nanoTime() >= deadline) break
            results += batch.map { candidate ->
                async { try { load(candidate) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null } }
            }.awaitAll().filterNotNull()
        }
        results
    }

    private fun get(url: String, userAgent: String = APP_AGENT): String {
        val parsed=url.toHttpUrlOrNull()?:error("Invalid lyric URL")
        require(parsed.isHttps&&parsed.host in setOf("txtsong.com","lyricstranslate.com","api.musixmatch.com","lrclib.net","lrc.red","music.163.com","genius.com","www.genius.com")&&parsed.username.isEmpty()&&parsed.password.isEmpty()){"Unrecognized lyrics provider URL"}
        val request = Request.Builder().url(parsed).header("User-Agent", userAgent).build()
        val call = client.newCall(request)
        call.timeout().timeout(8, java.util.concurrent.TimeUnit.SECONDS)
        return call.execute().use { response ->
            if (!response.isSuccessful) error("${response.code} from ${response.request.url.host}")
            response.body?.source()?.let{source->require(!source.request(4_000_001)){"Lyrics response too large"};source.readUtf8()}.orEmpty()
        }
    }

    private fun String.obj() = JSON.parseToJsonElement(this).jsonObject
    private fun String.array() = JSON.parseToJsonElement(this) as? JsonArray ?: JsonArray(emptyList())
    private fun JsonObject.string(key: String) = this[key]?.jsonPrimitive?.contentOrNull.orEmpty()
    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")
    private fun plainFromLrc(value: String) = LrcParser.parse(value).map { it.text.trim() }.filter(String::isNotBlank).joinToString("\n")
    private fun durationDistance(expected: Long, match: LyricsMatch): Long =
        if (expected > 0) match.durationMs?.let { kotlin.math.abs(it - expected) } ?: Long.MAX_VALUE else 0L

    /** Reject a known-duration lyric result from a different cut/version. */
    private fun durationMatches(expected: Long, match: LyricsMatch): Boolean {
        if (expected <= 0L || match.durationMs == null || match.durationMs <= 0L) return true
        val tolerance = maxOf(5_000L, (expected * 0.05f).toLong())
        return kotlin.math.abs(match.durationMs - expected) <= tolerance
    }

    private fun cleanQuery(value: String): String = value
        .replace(Regex("""(?i)\s*[\[(](official (music )?video|official audio|lyrics?|lyric video|audio|hd|4k)[\])]"""), "")
        .trim()

    private fun latin(value: String): String = buildString {
        val cyrillic = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя"
        val transliteration = listOf("a","b","v","g","d","e","e","zh","z","i","y","k","l","m","n","o","p","r","s","t","u","f","kh","ts","ch","sh","shch","","y","","e","yu","ya")
        for (char in value.lowercase(java.util.Locale.ROOT)) {
            val index = cyrillic.indexOf(char)
            append(if (index >= 0) transliteration[index] else char.toString())
        }
    }

    private fun matchScore(title: String, artist: String, match: LyricsMatch): Int {
        fun normalize(value: String) = java.text.Normalizer.normalize(latin(cleanQuery(value)), java.text.Normalizer.Form.NFKD).replace(Regex("""\p{M}+"""), "").replace(Regex("[^\\p{L}\\p{N}]+"), "")
        val a = normalize(title)
        val b = normalize(match.title)
        if (a.isBlank() || b.isBlank() || !(a == b || a.contains(b) || b.contains(a))) return 0
        val performer = normalize(match.artist)
        val expected = normalize(artist)
        return when {
            expected.isBlank() || expected == "unknownartist" -> 3
            performer.isBlank() -> 2
            performer.contains(expected) || expected.contains(performer) -> 3
            else -> 1
        }
    }

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true; isLenient = true }
        val GENIUS_LYRICS = Regex("data-lyrics-container=[\"']true[\"'][^>]*>(.*?)</div>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        const val APP_AGENT = "NothingPlayer/0.4 (Android; https://github.com/Noloquideus/nothing-player)"
        const val RED_AGENT = "NothingPlayer/0.4 (https://github.com/Noloquideus/nothing-player; noloquideus@users.noreply.github.com)"
        const val NETEASE_AGENT = "Mozilla/5.0 (Android; NothingPlayer/0.4)"
        const val BROWSER_AGENT = "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/130 Mobile Safari/537.36"
    }
}

enum class LyricsSource(
    val title: String,
    val subtitle: String,
    val glyph: String,
    val implemented: Boolean = false,
) {
    AUTO("Auto", "Nothing Player will try to find the best lyrics on its own", "ϟ", true),
    VK("VK", "Official synced lyrics from labels", "VK"),
    GENIUS("Genius", "Plain lyrics (availability depends on Genius)", "◎", true),
    LRCLIB("LrcLib", "Synced lyrics from the community database", "+", true),
    LRC_RED("lrc.red", "Community synced lyrics", "Tt", true),
    NETEASE("NetEase Cloud Music", "Lyrics with timestamps", "▶", true),
    MUSIXMATCH("Musixmatch", "Official API · personal key · access depends on the plan", "Tt", true),
    TXTSONG("TxtSong", "Plain song lyrics", "Tt", true),
    LYRICSTRANSLATE("LyricsTranslate", "Original lyrics and translations", "文", true),
}
