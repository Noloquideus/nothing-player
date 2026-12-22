package dev.noloquideus.nothingplayer.remote

import java.net.URI
import java.util.Locale
import kotlinx.serialization.json.*
import org.jsoup.Jsoup

/** Local metadata only. Never fetches pages, executes scripts, reads credentials or uses stream URLs. */
internal object PersonalPlaylistParser {
    fun supported(provider: ImportProvider) = provider in setOf(ImportProvider.VK, ImportProvider.YANDEX, ImportProvider.SOUNDCLOUD)

    // Only public track paths on known services. Never retain query parameters, secret share links, or CDN URLs.
    fun sourceLink(provider: ImportProvider, value: String): String? {
        val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", true) || uri.userInfo != null || uri.port !in listOf(-1, 443)) return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        val path = uri.rawPath?.trimEnd('/') ?: return null
        if (path.length > 300 || path.contains('%') || path.contains("..")) return null
        return when (provider) {
            ImportProvider.VK -> if (host in setOf("vk.com", "www.vk.com", "m.vk.com", "vk.ru", "m.vk.ru") &&
                path.matches(Regex("/audio-?[0-9]{1,14}_[0-9]{1,14}"))) "https://vk.com" + path else null
            ImportProvider.YANDEX -> if (host in setOf("music.yandex.ru", "music.yandex.com", "music.yandex.kz", "music.yandex.by") &&
                path.matches(Regex("/(?:album/[0-9]{1,15}/)?track/[0-9]{1,15}"))) "https://" + host + path else null
            ImportProvider.SOUNDCLOUD -> if (host in setOf("soundcloud.com", "www.soundcloud.com", "m.soundcloud.com") &&
                path.matches(Regex("/[A-Za-z0-9_-]{1,100}/[A-Za-z0-9_-]{1,150}")) &&
                path.substringAfter('/').substringBefore('/') !in setOf("you", "discover", "search", "stream", "settings", "upload", "stations", "charts", "connect", "oauth", "logout", "signin", "signup") &&
                !path.substringAfterLast('/').startsWith("s-")) "https://soundcloud.com" + path else null
            else -> null
        }
    }

    private fun JsonObject.string(vararg names: String): String = names.firstNotNullOfOrNull { key ->
        (get(key) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotBlank)
    }.orEmpty()
    private fun JsonObject.obj(key: String) = get(key) as? JsonObject
    private fun JsonObject.arr(key: String) = get(key) as? JsonArray
    private fun clean(value: String) = value.trim().take(300)
    private fun JsonObject.artists(): String = arr("artists").orEmpty().mapNotNull { item ->
        (item as? JsonObject)?.string("name", "title")?.takeIf(String::isNotBlank)
            ?: (item as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)
    }.joinToString(", ")

    private fun song(provider: ImportProvider, row: JsonObject): ImportedSong? {
        val item = row.obj("track") ?: row.obj("audio") ?: row
        val kind = item.string("kind", "type")
        if (kind.equals("playlist", true) || kind.equals("episode", true) || kind.equals("podcast", true)) return null
        val title = item.string("title", "track", "trackName", "track_name", "name", "song", "Song Name")
        if (title.isBlank()) return null
        val artist = item.string("metadata_artist", "artist", "artistName", "artist_name", "performer", "author").ifBlank { item.artists() }
            .ifBlank { item.obj("artist")?.string("name").orEmpty() }
            .ifBlank { if (provider == ImportProvider.SOUNDCLOUD) item.obj("user")?.string("username", "name").orEmpty() else "" }
        val albumObj = item.obj("album") ?: item.arr("albums")?.firstOrNull() as? JsonObject
        val album = item.string("album", "albumName", "album_name").ifBlank { albumObj?.string("title", "name").orEmpty() }
        val duration = item.string("duration_ms", "durationMs", "durationInMillis").toLongOrNull() ?:
            item.string("duration").toLongOrNull()?.let { if (provider == ImportProvider.VK) it.coerceIn(0, 86_400) * 1000 else it } ?: 0L
        val id = item.string("id", "trackId", "track_id")
        val owner = item.string("owner_id", "ownerId")
        val albumId = albumObj?.string("id").orEmpty()
        val fallback = when (provider) {
            ImportProvider.VK -> if (owner.matches(Regex("-?[0-9]{1,14}")) && id.matches(Regex("[0-9]{1,14}"))) "https://vk.com/audio" + owner + "_" + id else ""
            ImportProvider.YANDEX -> if (id.matches(Regex("[0-9]{1,15}"))) "https://music.yandex.ru" + (if (albumId.matches(Regex("[0-9]{1,15}"))) "/album/" + albumId else "") + "/track/" + id else ""
            else -> ""
        }
        val source = listOf(item.string("permalink_url", "permalinkUrl", "link", "url", "source_url"), fallback).firstNotNullOfOrNull { sourceLink(provider, it) }
        return ImportedSong(clean(title), clean(artist), clean(album), duration.coerceIn(0, 86_400_000), sourceLink = source)
    }

    fun json(provider: ImportProvider, name: String, text: String): List<ImportedPlaylist> {
        val root = Json.parseToJsonElement(text)
        val results = mutableListOf<ImportedPlaylist>()
        var count = 0

        fun add(label: String, rows: JsonArray) {
            val songs = rows.mapNotNull { (it as? JsonObject)?.let { row -> song(provider, row) } }
            if (songs.isEmpty()) return
            count += songs.size
            require(count <= 15_000 && results.size < 300) { "Too many imported tracks or playlists." }
            results += importedPlaylist(provider, label, songs)
        }
        fun read(value: JsonElement, label: String, depth: Int) {
            if (depth > 4) return
            when (value) {
                is JsonArray -> {
                    val lists = value.mapNotNull { it as? JsonObject }.filter { it.arr("tracks") != null || it.obj("playlist") != null }
                    if (lists.isNotEmpty()) lists.forEach { read(it, label, depth + 1) }
                    else add(label, value)
                }
                is JsonObject -> {
                    val nextName = value.string("playlistName", "playlist_name", "title", "name").ifBlank { label }
                    val wrapper = value.obj("playlist")
                    if (wrapper != null) { read(wrapper, nextName, depth + 1); return }
                    val lists = value.arr("playlists")
                    if (lists != null) {
                        lists.forEach { read(it, nextName, depth + 1) }
                        value.arr("likes")?.let { add("Liked songs", it) }
                        value.arr("tracks")?.let { add(nextName, it) }
                        return
                    }
                    val rows = value.arr("tracks") ?: value.arr("items") ?: value.arr("collection") ?: value.arr("audio") ?: value.arr("likes")
                    if (rows != null) { read(rows, nextName, depth + 1); return }
                    for (key in listOf("result", "response", "data")) {
                        val inner = value[key]
                        if (inner is JsonObject || inner is JsonArray) { read(inner, nextName, depth + 1); return }
                    }
                    // A standalone track exported by the user.
                    song(provider, value)?.let { add(label, JsonArray(listOf(value))) }
                }
                else -> Unit
            }
        }
        read(root, name, 0)
        return results
    }

    /** Local saved VK markup only, no browser automation or script evaluation. */
    fun vkHtml(name: String, text: String): List<ImportedPlaylist> {
        val doc = Jsoup.parse(text)
        val rows = doc.select(".audio_row")
        val songs = if (rows.isNotEmpty()) rows.mapNotNull { row ->
            val artist = row.selectFirst(".audio_row__performers, .audio_row__artist, .audio_artist")?.text().orEmpty().trim()
            val title = row.selectFirst("._audio_row__title_inner, .audio_row__title_inner, .audio_row__title, .audio_title")?.text().orEmpty().trim()
            if (title.isBlank() || artist.isBlank()) null
            else ImportedSong(clean(title), clean(artist), sourceLink = row.select("a[href]").firstNotNullOfOrNull { sourceLink(ImportProvider.VK, it.attr("href")) })
        } else {
            // Common text-only VK archive row titles, restricted to explicit archive item markup.
            doc.select(".item__title, .audio__title").mapNotNull { item ->
                val row = item.text().trim()
                val separator = listOf(" \u2014 ", " \u2013 ", " - ").firstOrNull { row.contains(it) } ?: return@mapNotNull null
                val artist = row.substringBefore(separator).trim()
                val title = row.substringAfter(separator).trim()
                if (title.isBlank() || artist.isBlank()) null else ImportedSong(clean(title), clean(artist))
            }
        }
        return if (songs.isEmpty()) emptyList() else listOf(importedPlaylist(ImportProvider.VK, name, songs))
    }

    fun zipEntry(provider: ImportProvider, path: String, name: String): Boolean {
        val lower = path.lowercase(Locale.ROOT)
        if (listOf("history", "recently", "listening", "play activity", "play_activity", "messages", "chat", "account", "token", "\u0438\u0441\u0442\u043e\u0440\u0438\u044f", "\u0441\u043e\u043e\u0431\u0449\u0435\u043d").any { lower.contains(it) }) return false
        if (name.endsWith(".m3u", true) || name.endsWith(".m3u8", true)) return true
        val musical = listOf("music", "audio", "track", "playlist", "likes", "favorite", "library", "soundcloud", "\u043c\u0443\u0437\u044b\u043a", "\u0430\u0443\u0434\u0438\u043e", "\u043f\u043b\u0435\u0439\u043b\u0438\u0441\u0442", "\u0442\u0440\u0435\u043a").any { lower.contains(it) }
        return musical && (name.endsWith(".json", true) || name.endsWith(".csv", true) || name.endsWith(".txt", true) ||
            provider == ImportProvider.VK && name.endsWith(".html", true))
    }
}
