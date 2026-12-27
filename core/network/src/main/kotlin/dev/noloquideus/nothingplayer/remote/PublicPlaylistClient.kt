package dev.noloquideus.nothingplayer.remote

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.*
import okhttp3.Call
import okhttp3.Callback
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.time.Duration
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Best-effort metadata from a user-supplied public playlist page. No browser session,
 * private API, continuation request, script execution, artwork or audio retrieval.
 */
class PublicPlaylistClient {
    private val http = OkHttpClient.Builder()
        .cookieJar(CookieJar.NO_COOKIES)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .connectTimeout(12, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS).build()

    suspend fun importPlaylist(provider: ImportProvider, link: String): ImportedPlaylist {
        val url = PublicPlaylistParser.pageUrl(provider, link)
        val html = suspendCancellableCoroutine<String> { continuation ->
            val call = http.newCall(Request.Builder().url(url)
                .header("Accept", "text/html").header("User-Agent", "NothingPlayer/1.0 (metadata import)").build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(IOException("Could not reach the public playlist page."))
                }
                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use {
                            require(it.isSuccessful) { "Public playlist page unavailable. Use an official API or export file." }
                            val body = it.body ?: error("Public playlist page unavailable.")
                            require(body.contentType()?.type == "text" && body.contentType()?.subtype == "html") {
                                "The service did not return a public playlist page."
                            }
                            val source = body.source()
                            require(!source.request(PublicPlaylistParser.MAX_PAGE_BYTES.toLong() + 1)) { "Public playlist page is too large." }
                            source.readUtf8()
                        }
                    }
                    if (continuation.isActive) result.onSuccess { continuation.resume(it) }.onFailure { continuation.resumeWithException(it) }
                }
            })
        }
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { PublicPlaylistParser.parse(provider, html) }
    }
}

object PublicPlaylistParser {
    const val MAX_PAGE_BYTES = 8 * 1024 * 1024
    private val SPOTIFY = Regex("[A-Za-z0-9]{22}")
    private val APPLE = Regex("pl\\.[A-Za-z0-9._-]{1,128}")
    private val APPLE_SONG = Regex("[1-9][0-9]{1,14}")
    private val YOUTUBE = Regex("[A-Za-z0-9_-]{10,100}")
    private val SLUG = Regex("[\\p{L}\\p{N}._~% -]{1,300}")

    fun supported(provider: ImportProvider): Boolean = provider in setOf(ImportProvider.SPOTIFY, ImportProvider.APPLE, ImportProvider.YOUTUBE)

    /** Canonicalize only known public playlist destinations; strip tracking/share parameters. */
    fun pageUrl(provider: ImportProvider, value: String): HttpUrl {
        require(supported(provider) && value.length <= 2048) { "Unsupported public playlist source." }
        val url = value.trim().toHttpUrlOrNull()
        require(url != null && url.scheme == "https" && url.port == 443 && url.username.isEmpty() && url.password.isEmpty()) {
            "Enter a secure public playlist link."
        }
        val parts = url.pathSegments.filter(String::isNotEmpty)
        return when (provider) {
            ImportProvider.SPOTIFY -> {
                require(url.host == "open.spotify.com") { "Enter a Spotify public playlist link." }
                val path = if (parts.firstOrNull()?.matches(Regex("intl-[a-zA-Z-]{2,12}")) == true) parts.drop(1) else parts
                require(path.size == 2 && path[0] == "playlist" && SPOTIFY.matches(path[1])) { "Enter a Spotify public playlist link." }
                "https://open.spotify.com/playlist/${path[1]}".toHttpUrl()
            }
            ImportProvider.APPLE -> {
                require(url.host == "music.apple.com" && parts.size in 3..4 && parts[0].matches(Regex("[a-zA-Z]{2}")) &&
                    parts[1] == "playlist" && APPLE.matches(parts.last()) &&
                    (parts.size == 3 || SLUG.matches(parts[2]) && parts[2] !in setOf(".", ".."))) { "Enter an Apple Music public playlist link." }
                "https://music.apple.com".toHttpUrl().newBuilder()
                    .apply { parts.forEach { addPathSegment(it) } }.build()
            }
            ImportProvider.YOUTUBE -> {
                require(url.host in setOf("www.youtube.com", "youtube.com", "m.youtube.com", "music.youtube.com") &&
                    parts == listOf("playlist")) { "Enter a YouTube or YouTube Music public playlist link." }
                val id = url.queryParameterValues("list").singleOrNull()
                require(id != null && YOUTUBE.matches(id)) { "Enter a YouTube or YouTube Music public playlist link." }
                "https://www.youtube.com/playlist".toHttpUrl().newBuilder().addQueryParameter("list", id).build()
            }
            else -> error("Unsupported public playlist source.")
        }
    }

    fun parse(provider: ImportProvider, html: String): ImportedPlaylist {
        require(supported(provider) && html.length <= MAX_PAGE_BYTES) { "Unsupported or oversized public playlist page." }
        val doc = Jsoup.parse(html)
        val list = when (provider) {
            ImportProvider.SPOTIFY -> spotify(doc)
            ImportProvider.APPLE -> apple(doc)
            ImportProvider.YOUTUBE -> youtube(doc)
            else -> error("Unsupported public playlist source.")
        }
        require(list.second.isNotEmpty()) { "No public playlist tracks were found. Use an official API, pasted list or export file." }
        require(list.second.size <= MAX_TRACKS) { "Playlist exceeds the import limit." }
        return importedPlaylist(provider, list.first.ifBlank { provider.label }, list.second)
    }

    private fun JsonObject.text(name: String): String = (get(name) as? JsonPrimitive)?.contentOrNull.orEmpty()
    private fun JsonObject.obj(name: String) = get(name) as? JsonObject
    private fun JsonObject.arr(name: String) = get(name) as? JsonArray
    private fun str(value: String) = value.trim().take(300)
    private fun parseJson(value: String): JsonElement? = runCatching { Json.parseToJsonElement(value) }.getOrNull()
    // Bounded traversal of structured public page data. Never retain the page or token-like fields.
    private fun objects(value: JsonElement): Sequence<JsonObject> = sequence {
        val pending = ArrayDeque<JsonElement>()
        pending.add(value)
        var count = 0
        while (pending.isNotEmpty() && ++count <= 250_000) {
            when (val item = pending.removeLast()) {
                is JsonObject -> { yield(item); item.values.toList().asReversed().forEach(pending::addLast) }
                is JsonArray -> item.asReversed().forEach(pending::addLast)
                else -> Unit
            }
        }
    }
    private fun playlistSchema(doc: Document): JsonObject? =
        doc.select("script[type=application/ld+json]").asSequence()
            .mapNotNull { parseJson(it.data()) }
            .flatMap(::objects)
            .firstOrNull { it.text("@type") in setOf("MusicPlaylist", "https://schema.org/MusicPlaylist") }

    private fun idFromUrl(value: String, host: String, pattern: Regex): String? {
        val url = value.toHttpUrlOrNull() ?: return null
        if (url.scheme != "https" || url.host != host || url.port != 443 || url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        return url.pathSegments.lastOrNull()?.takeIf(pattern::matches)
    }

    private fun spotify(doc: Document): Pair<String, List<ImportedSong>> {
        val schema = playlistSchema(doc)
        // The public playlist entity includes only the visible page rows. In particular,
        // never read hydration stores or authenticate to load hidden/remaining rows.
        val entity = doc.selectFirst("[data-testid=playlist-entity-view]") ?: return "" to emptyList()
        val rows = entity.select("[data-testid=track-row]")
        val songs = rows.mapNotNull { row ->
            val link = row.selectFirst("a[href^=/track/]") ?: return@mapNotNull null
            val id = link.attr("href").removePrefix("/track/").takeIf(SPOTIFY::matches) ?: return@mapNotNull null
            val title = str(link.text().ifBlank { row.attr("aria-label") })
            if (title.isBlank()) return@mapNotNull null
            val artist = str(row.select("a[data-testid=internal-artist-link], a[href^=/artist/]").map { it.text() }
                .filter(String::isNotBlank).distinct().joinToString(", "))
            ImportedSong(title, artist, externalId = id)
        }
        return schema?.text("name").orEmpty().ifBlank { entity.selectFirst("h1")?.text().orEmpty() } to songs
    }

    private fun appleRowId(row: JsonObject): String? {
        val raw = row.text("id")
        return raw.takeIf(APPLE_SONG::matches) ?: raw.takeIf { it.startsWith("track-lockup - ") }
            ?.substringAfterLast(" - ")?.takeIf(APPLE_SONG::matches)
    }

    private fun apple(doc: Document): Pair<String, List<ImportedSong>> {
        val schema = playlistSchema(doc) ?: return "" to emptyList()
        val tracks = schema.arr("track").orEmpty().mapNotNull { it as? JsonObject }
        // Public page presentation data may expose artistName alongside track title.
        // Match only the songs explicitly in the schema playlist; do not import other sections.
        val presentation = doc.selectFirst("script#serialized-server-data[type=application/json]")
            ?.data()?.let(::parseJson)?.let { root ->
                objects(root).filter { it.text("title").isNotBlank() && it.text("artistName").isNotBlank() && appleRowId(it) != null }
                    .groupBy { appleRowId(it) }
            }.orEmpty()
        val songs = tracks.mapNotNull { track ->
            val title = str(track.text("name"))
            val id = idFromUrl(track.text("url"), "music.apple.com", APPLE_SONG) ?: return@mapNotNull null
            if (title.isBlank()) return@mapNotNull null
            val declaredArtist = track.obj("byArtist")?.text("name").orEmpty()
            val candidates = presentation[id].orEmpty().filter { it.text("title") == track.text("name") }
            val artist = str(declaredArtist.ifBlank {
                candidates.map { it.text("artistName") }.distinct().singleOrNull().orEmpty()
            })
            val duration = runCatching { Duration.parse(track.text("duration")).toMillis().coerceIn(0, 604_800_000L) }.getOrDefault(0)
            ImportedSong(title, artist, durationMs = duration, externalId = id)
        }
        return schema.text("name") to songs
    }

    private fun rendererText(value: JsonObject?): String = value?.text("simpleText").orEmpty().ifBlank {
        value?.arr("runs").orEmpty().mapNotNull { (it as? JsonObject)?.text("text") }.joinToString("")
    }

    private fun youtube(doc: Document): Pair<String, List<ImportedSong>> {
        // Only a JSON literal exposed in the public HTML, not running the page's JS.
        val marker = Regex("(?:var\\s+ytInitialData|window\\[\"ytInitialData\"\\])\\s*=\\s*")
        val data = doc.select("script").asSequence().mapNotNull { script ->
            val raw = script.data()
            val found = marker.find(raw) ?: return@mapNotNull null
            val start = found.range.last + 1
            if (raw.getOrNull(start) != '{') return@mapNotNull null
            jsonObjectEnd(raw, start)?.let { parseJson(raw.substring(start, it)) }
        }.firstOrNull() ?: return "" to emptyList()
        val list = objects(data).firstNotNullOfOrNull { it.obj("playlistVideoListRenderer") } ?: return "" to emptyList()
        val name = objects(data).firstNotNullOfOrNull { it.obj("playlistMetadataRenderer")?.text("title") }.orEmpty()
        val songs = list.arr("contents").orEmpty().mapNotNull { item ->
            val video = (item as? JsonObject)?.obj("playlistVideoRenderer") ?: return@mapNotNull null
            val id = video.text("videoId").takeIf(VIDEO_ID::matches) ?: return@mapNotNull null
            if ((video["isPlayable"] as? JsonPrimitive)?.booleanOrNull == false) return@mapNotNull null
            val title = str(rendererText(video.obj("title")))
            if (title.isBlank() || title in setOf("Private video", "Deleted video")) return@mapNotNull null
            val artist = str(rendererText(video.obj("shortBylineText")).removeSuffix(" - Topic"))
            ImportedSong(title, artist, durationMs = (video.text("lengthSeconds").toLongOrNull() ?: 0L).coerceIn(0, 604800) * 1000, externalId = id)
        }
        return name to songs
    }

    /** Find the closing brace without executing or evaluating script text. */
    private fun jsonObjectEnd(raw: String, start: Int): Int? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until raw.length) {
            val ch = raw[i]
            if (inString) {
                if (escaped) escaped = false else if (ch == '\\') escaped = true else if (ch == '"') inString = false
            } else when (ch) {
                '"' -> inString = true
                '{' -> if (++depth > 100) return null
                '}' -> if (--depth == 0) return i + 1
            }
        }
        return null
    }
}