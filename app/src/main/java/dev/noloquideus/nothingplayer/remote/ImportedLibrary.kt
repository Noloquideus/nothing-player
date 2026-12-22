package dev.noloquideus.nothingplayer.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.io.File
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

@Serializable
enum class ImportProvider(val label: String) {
    SPOTIFY("Spotify"), APPLE("Apple Music"), YOUTUBE("YouTube Music"), VK("VK Music"), YANDEX("Yandex Music"), SOUNDCLOUD("SoundCloud")
}

@Serializable
data class ImportedMatch(val accountId: String, val trackKey: String, val title: String, val artist: String)

@Serializable
data class ImportedSong(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0,
    val externalId: String? = null,
    val match: ImportedMatch? = null,
    val assets: ImportedAssets? = null,
    val downloadMatch: ImportedMatch? = null,
    val sourceLink: String? = null,
) {
    val searchQuery: String get() = listOf(title, artist).filter { it.isNotBlank() }.joinToString(" ")
    fun originalUrl(provider: ImportProvider): String? = when (provider) {
        ImportProvider.SPOTIFY -> externalId?.takeIf { SPOTIFY_ID.matches(it) }?.let { "https://open.spotify.com/track/$it" }
        ImportProvider.APPLE -> externalId?.takeIf { it.matches(Regex("[1-9][0-9]{1,14}")) }?.let { "https://music.apple.com/song/$it" }
        ImportProvider.YOUTUBE -> externalId?.takeIf { VIDEO_ID.matches(it) }?.let { "https://music.youtube.com/watch?v=$it" }
        ImportProvider.VK, ImportProvider.YANDEX, ImportProvider.SOUNDCLOUD -> sourceLink?.let { PersonalPlaylistParser.sourceLink(provider, it) }
    }
}

@Serializable
data class ImportedAssets(val localUri: String? = null, val hasCover: Boolean = false, val hasLyrics: Boolean = false)

@Serializable
data class ImportedPlaylist(val id: String, val name: String, val provider: ImportProvider, val songs: List<ImportedSong>)

private val SPOTIFY_ID = Regex("[A-Za-z0-9]{22}")
internal val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
private const val MAX_TRACKS = 15_000
private const val MAX_PLAYLISTS = 300
private const val MAX_ENTRY_BYTES = 16 * 1024 * 1024
private const val MAX_ARCHIVE_BYTES = 64 * 1024 * 1024

internal fun importedPlaylist(provider: ImportProvider, name: String, songs: List<ImportedSong>): ImportedPlaylist {
    val safeName = name.trim().take(200).ifBlank { provider.label }
    val digest = MessageDigest.getInstance("SHA-256")
    fun add(value: String) { digest.update(value.toByteArray(Charsets.UTF_8)); digest.update(0.toByte()) }
    add(provider.name); add(safeName)
    songs.forEach { add(it.title); add(it.artist); add(it.album); add(it.externalId.orEmpty()); add(it.durationMs.toString()); it.sourceLink?.let(::add) }
    val id = digest.digest().joinToString("") { "%02x".format(it) }
    return ImportedPlaylist(id, safeName, provider, songs)
}

/** A transfer imports metadata, never executable code, credentials or protected audio. */
internal object ImportedLibraryParser {
    fun parse(provider: ImportProvider, name: String, input: InputStream): List<ImportedPlaylist> {
        val result = if (name.endsWith(".zip", true)) parseZip(provider, input) else {
            val text = decodeText(readBounded(input, if (provider == ImportProvider.APPLE && name.startsWith("Apple Music Library ", true)) 32 * 1024 * 1024 else MAX_ENTRY_BYTES))
            parseFile(provider, name, text)
        }
        require(result.isNotEmpty()) { "No playlist tracks found. Select a supported library export." }
        require(result.size <= MAX_PLAYLISTS && result.sumOf { it.songs.size } <= MAX_TRACKS) { "Library exceeds the import limit (300 playlists or 15,000 tracks)." }
        return result.distinctBy { it.id }
    }

    fun parsePasted(provider: ImportProvider, name: String, text: String): List<ImportedPlaylist> {
        require(provider == ImportProvider.APPLE || provider == ImportProvider.SPOTIFY || PersonalPlaylistParser.supported(provider)) { "Unsupported source." }
        require(text.length <= 250_000) { "Pasted list is too large; use an export file instead." }
        val cleanText = text.removePrefix("\ufeff").trim()
        require(cleanText.isNotBlank()) { "Paste the track list first." }
        val csvList = if (cleanText.lineSequence().first().contains(Regex("[,;\\t]"))) csv(provider, cleanText, name) else emptyList()
        if (csvList.isNotEmpty()) {
            require(csvList.sumOf { it.songs.size } <= MAX_TRACKS && csvList.size <= MAX_PLAYLISTS && csvList.all { it.songs.all { song -> song.title.isNotBlank() && song.artist.isNotBlank() } }) { "Track title and artist are required." }
            return csvList
        }
        val songs = cleanText.lineSequence().mapNotNull { raw ->
            val line = raw.trim()
            if (line.isBlank()) return@mapNotNull null
            val tab = line.split('\t')
            val pair = if (tab.size >= 2) tab[0] to tab[1] else {
                val separator = listOf(" \u2014 ", " \u2013 ", " - ", " | ").firstOrNull { line.contains(it) }
                    ?: throw IllegalArgumentException("Use one artist - title per line, or a tab-separated title and artist.")
                line.substringAfter(separator) to line.substringBefore(separator)
            }
            require(pair.first.isNotBlank() && pair.second.isNotBlank() && !pair.first.contains("://") && !pair.second.contains("://")) {
                "Track title and artist are required; links alone cannot be imported."
            }
            val link = tab.drop(2).firstNotNullOfOrNull { PersonalPlaylistParser.sourceLink(provider, it) }
            val album = tab.getOrNull(2)?.takeUnless { it.contains("://") }.orEmpty()
            ImportedSong(clean(pair.first), clean(pair.second), clean(album), sourceLink = link)
        }.toList()
        require(songs.isNotEmpty() && songs.size <= MAX_TRACKS) { "No valid tracks or too many tracks." }
        return listOf(importedPlaylist(provider, name, songs))
    }

    private fun decodeText(bytes: ByteArray): String = when {
        bytes.size >= 2 && bytes[0] == 0xff.toByte() && bytes[1] == 0xfe.toByte() -> bytes.toString(Charsets.UTF_16LE)
        bytes.size >= 2 && bytes[0] == 0xfe.toByte() && bytes[1] == 0xff.toByte() -> bytes.toString(Charsets.UTF_16BE)
        else -> bytes.toString(Charsets.UTF_8)
    }.removePrefix("\ufeff")

    private fun parseZip(provider: ImportProvider, input: InputStream): List<ImportedPlaylist> {
        if (provider == ImportProvider.APPLE) return appleZip(input)
        val result = mutableListOf<ImportedPlaylist>()
        var totalBytes = 0
        var entries = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(++entries <= 2048) { "Archive has too many entries; select the playlist files instead." }
                if (entry.isDirectory) continue
                val name = entry.name.substringAfterLast('/').substringAfterLast('\\')
                val allowed = when (provider) {
                    ImportProvider.SPOTIFY -> name.matches(Regex("(?i)(Playlist\\d*|YourLibrary)\\.json"))
                    ImportProvider.APPLE -> false // handled by appleZip
                    ImportProvider.YOUTUBE -> name.endsWith(".csv", true) && (entry.name.split('/').any { it.equals("playlists", true) || it.equals("плейлисты", true) } || name.equals("music-library-songs.csv", true))
                    ImportProvider.VK, ImportProvider.YANDEX, ImportProvider.SOUNDCLOUD -> PersonalPlaylistParser.zipEntry(provider, entry.name, name)
                }
                // Do not extract files to disk or interpret history, messages, credentials, etc.
                if (allowed) {
                    val bytes = readBounded(zip, minOf(MAX_ENTRY_BYTES, MAX_ARCHIVE_BYTES - totalBytes))
                    totalBytes += bytes.size
                    result += parseFile(provider, name, decodeText(bytes))
                    require(result.size <= MAX_PLAYLISTS && result.sumOf { it.songs.size } <= MAX_TRACKS) { "Too many imported tracks." }
                } else {
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        totalBytes += count
                        require(totalBytes <= MAX_ARCHIVE_BYTES) { "Archive is too large; select individual playlist files." }
                    }
                }
                zip.closeEntry()
            }
        }
        return result
    }

    private fun appleZip(input: InputStream): List<ImportedPlaylist> {
        val files = mutableListOf<Pair<String, String>>()
        var budget = 64 * 1024 * 1024
        var entries = 0
        fun consume(count: Int) {
            budget -= count
            require(budget >= 0) { "Apple archive is too large. Extract Apple Music Library Tracks/Playlists files and choose them instead." }
        }
        fun scan(stream: InputStream, depth: Int) {
            require(depth <= 3) { "Archive nesting is too deep." }
            ZipInputStream(stream).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    require(++entries <= 2048) { "Archive has too many entries." }
                    if (entry.isDirectory) continue
                    val name = entry.name.substringAfterLast('/').substringAfterLast('\\')
                    val lower = name.lowercase(Locale.ROOT)
                    val libraryJson = lower == "apple music library tracks.json" || lower == "apple music library playlists.json"
                    val libraryFile = libraryJson || (lower.endsWith(".xml") && !entry.name.contains("Apple_Media_Services", true) && !entry.name.contains("Apple Music Activity", true)) || (lower.endsWith(".xml") || lower.endsWith(".csv") || lower.endsWith(".txt")) && (lower.contains("library") || lower.contains("playlist"))
                    val nested = lower in setOf("apple_media_services.zip", "apple media services information.zip", "apple music library tracks.json.zip", "apple music library playlists.json.zip", "apple music activity.zip")
                    if (libraryFile || nested) {
                        val bytes = readBounded(zip, minOf(budget, if (nested) 64 * 1024 * 1024 else 32 * 1024 * 1024))
                        consume(bytes.size)
                        if (nested) scan(bytes.inputStream(), depth + 1)
                        else files += name to decodeText(bytes)
                    } else {
                        // Only consume bytes to advance the ZIP; no history, device or account records are parsed.
                        val buffer = ByteArray(8192)
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            consume(count)
                        }
                    }
                    zip.closeEntry()
                }
            }
        }
        scan(input, 0)
        val trackFiles = files.filter { it.first.equals("Apple Music Library Tracks.json", true) }
        val playlistFiles = files.filter { it.first.equals("Apple Music Library Playlists.json", true) }
        val tracks = trackFiles.flatMap { applePrivacyRows(Json.parseToJsonElement(it.second), "tracks") }
        val byId = mutableMapOf<String, ImportedSong>()
        require(tracks.size <= MAX_TRACKS * 2) { "Too many library records." }
        val all = tracks.mapNotNull { row ->
            val song = applePrivacySong(row) ?: return@mapNotNull null
            appleTrackIds(row).forEach { byId.putIfAbsent(it, song) }
            song
        }
        val result = mutableListOf<ImportedPlaylist>()
        if (all.isNotEmpty()) result += importedPlaylist(ImportProvider.APPLE, "Apple Music Library", all.distinctBy { listOf(it.title, it.artist, it.album, it.durationMs.toString(), it.externalId.orEmpty()) })
        playlistFiles.forEach { (_, text) -> result += applePrivacyPlaylists(Json.parseToJsonElement(text), byId) }
        files.filterNot { it in trackFiles || it in playlistFiles }.forEach { (name, text) -> result += parseFile(ImportProvider.APPLE, name, text) }
        return result
    }

    private fun appleField(row: JsonObject, vararg names: String): String = names.firstNotNullOfOrNull { name ->
        row.entries.firstOrNull { normField(it.key) == normField(name) }?.value?.let { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotBlank) }
    }.orEmpty()
    private fun normField(value: String) = value.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
    private fun appleArray(row: JsonObject, vararg names: String): JsonArray? = names.firstNotNullOfOrNull { name ->
        row.entries.firstOrNull { normField(it.key) == normField(name) }?.value as? JsonArray
    }
    private fun applePrivacyRows(root: JsonElement, kind: String): List<JsonObject> {
        val rows = root as? JsonArray ?: (root as? JsonObject)?.let {
            appleArray(it, kind, "Apple Music Library " + kind, "data", "items", "records")
        } ?: return emptyList()
        return rows.mapNotNull { it as? JsonObject }
    }
    private fun appleTrackIds(row: JsonObject): List<String> = listOf("Track Identifier", "Library Track Identifier", "Song Identifier", "Apple Music Track Identifier", "Purchased Track Identifier", "Tag Matched Track Identifier", "Track ID", "id").mapNotNull {
        appleField(row, it).takeIf { id -> id.isNotBlank() && id != "0" && id.length <= 100 }
    }.distinct()
    private fun applePrivacySong(row: JsonObject): ImportedSong? {
        val attr = row.obj("attributes") ?: row
        val title = appleField(attr, "Track Name", "Song Name", "Track Title", "Name", "Title", "Content Name")
        val artist = appleField(attr, "Artist Name", "Artist", "Track Artist", "Song Artist", "Album Artist")
        if (title.isBlank() || artist.isBlank()) return null
        if (appleField(row, "Is Deleted", "Deleted").equals("true", true) || appleField(row, "Is Deleted", "Deleted") == "1") return null
        val album = appleField(attr, "Album Name", "Album", "Collection Name")
        val duration = appleField(attr, "Duration In Milliseconds", "DurationMs", "Media Duration In Milliseconds", "Total Time", "Track Duration Milliseconds").toLongOrNull()?.coerceAtLeast(0) ?: 0L
        val external = appleField(row, "Apple Music Track Identifier", "Purchased Track Identifier", "Store ID").takeIf { it.matches(Regex("[1-9][0-9]{1,14}")) }
        return ImportedSong(clean(title), clean(artist), clean(album), duration, external)
    }
    private fun applePrivacyPlaylists(root: JsonElement, byId: Map<String, ImportedSong>): List<ImportedPlaylist> =
        applePrivacyRows(root, "playlists").mapNotNull { row ->
            val name = appleField(row, "Playlist Name", "Name", "Title")
            if (name.isBlank() || appleField(row, "Is Deleted", "Deleted").equals("true", true)) return@mapNotNull null
            val entries = appleArray(row, "Playlist Tracks", "Playlist Items", "Tracks", "Track Identifiers", "Track IDs", "Items") ?: return@mapNotNull null
            val songs = entries.mapNotNull { element ->
                val item = element as? JsonObject
                if (item != null) applePrivacySong(item) ?: appleTrackIds(item).firstNotNullOfOrNull(byId::get)
                else (element as? JsonPrimitive)?.contentOrNull?.let(byId::get)
            }
            if (songs.isEmpty()) null else importedPlaylist(ImportProvider.APPLE, name, songs)
        }

    private fun readBounded(input: InputStream, limit: Int): ByteArray {
        require(limit > 0) { "Archive is too large." }
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(out.size() <= limit - count) { "Import file is too large. Select smaller playlist files." }
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    private fun parseFile(provider: ImportProvider, name: String, text: String): List<ImportedPlaylist> {
        val base = name.substringAfterLast('/').substringBeforeLast('.').ifBlank { provider.label }
        return when {
            name.endsWith(".json", true) || text.trimStart().startsWith('{') || text.trimStart().startsWith('[') ->
                when (provider) {
                    ImportProvider.VK, ImportProvider.YANDEX, ImportProvider.SOUNDCLOUD -> PersonalPlaylistParser.json(provider, base, text)
                    ImportProvider.SPOTIFY -> spotifyJson(text, base)
                    ImportProvider.APPLE -> {
                        val root = Json.parseToJsonElement(text)
                        if (base.equals("Apple Music Library Playlists", true)) applePrivacyPlaylists(root, emptyMap())
                        else {
                            val songs = applePrivacyRows(root, "tracks").mapNotNull(::applePrivacySong)
                            if (songs.isNotEmpty()) listOf(importedPlaylist(provider, if (base.equals("Apple Music Library Tracks", true)) "Apple Music Library" else base, songs))
                            else jsonTracks(provider, text, base)
                        }
                    }
                    else -> jsonTracks(provider, text, base)
                }
            name.endsWith(".xml", true) || text.trimStart().startsWith("<?xml") ->
                if (provider == ImportProvider.APPLE) appleXml(text, base) else emptyList()
            name.endsWith(".m3u", true) || name.endsWith(".m3u8", true) || text.startsWith("#EXTM3U") ->
                m3u(provider, text, base)
            provider == ImportProvider.VK && (name.endsWith(".html", true) || name.endsWith(".htm", true)) -> PersonalPlaylistParser.vkHtml(base, text)
            else -> {
                val rows = csv(provider, text, base)
                if (rows.isEmpty() && PersonalPlaylistParser.supported(provider) && name.endsWith(".txt", true)) parsePasted(provider, base, text) else rows
            }
        }
    }

    private fun JsonObject.string(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull.orEmpty().trim()
    private fun JsonObject.obj(key: String) = get(key) as? JsonObject
    private fun JsonObject.arr(key: String) = get(key) as? JsonArray
    private fun obj(el: JsonElement?) = el as? JsonObject
    private fun clean(value: String) = value.trim().take(300)
    private fun spotifyItem(el: JsonElement): ImportedSong? {
        val root = obj(el) ?: return null
        val song = root.obj("track") ?: root.obj("item") ?: root
        if (song.string("type") == "episode") return null
        val title = song.string("trackName").ifBlank { song.string("name") }.ifBlank { song.string("track") }.ifBlank { song.string("title") }
        val artist = song.string("artistName").ifBlank { song.string("artist") }.ifBlank {
            song.arr("artists")?.mapNotNull { obj(it)?.string("name")?.takeIf(String::isNotBlank) }?.joinToString(", ").orEmpty()
        }
        val album = song.string("albumName").ifBlank { song.obj("album")?.string("name").orEmpty() }.ifBlank { song.string("album") }
        val uri = song.string("trackUri").ifBlank { song.string("uri") }
        val id = song.string("id").ifBlank { uri.removePrefix("spotify:track:") }.takeIf { SPOTIFY_ID.matches(it) }
        if (title.isBlank()) return null
        return ImportedSong(clean(title), clean(artist), clean(album), song.string("duration_ms").toLongOrNull()?.coerceAtLeast(0) ?: 0, id)
    }
    private fun spotifyJson(text: String, name: String): List<ImportedPlaylist> {
        val root = Json.parseToJsonElement(text)
        val playlists = obj(root)?.arr("playlists")
        return if (playlists != null) playlists.mapNotNull { el ->
            val playlist = obj(el) ?: return@mapNotNull null
            val tracks = playlist.arr("items") ?: playlist.arr("tracks") ?: playlist.obj("tracks")?.arr("items")
            val songs = tracks.orEmpty().mapNotNull(::spotifyItem)
            songs.takeIf { it.isNotEmpty() }?.let { importedPlaylist(ImportProvider.SPOTIFY, playlist.string("name").ifBlank { name }, it) }
        } else {
            val items = root as? JsonArray ?: obj(root)?.arr("tracks") ?: obj(root)?.arr("items") ?: return emptyList()
            val tracks = items.mapNotNull(::spotifyItem)
            if (tracks.isEmpty()) emptyList() else listOf(importedPlaylist(ImportProvider.SPOTIFY, if (name.equals("YourLibrary", true)) "Liked songs" else name, tracks))
        }
    }
    private fun jsonTracks(provider: ImportProvider, text: String, name: String): List<ImportedPlaylist> {
        val root = Json.parseToJsonElement(text)
        val items = root as? JsonArray ?: obj(root)?.arr("data") ?: obj(root)?.arr("tracks") ?: obj(root)?.arr("audio") ?: obj(root)?.arr("items") ?: return emptyList()
        val songs = items.mapNotNull { item ->
            val row = obj(item) ?: return@mapNotNull null
            val attr = row.obj("attributes") ?: row
            val snippet = row.obj("snippet")
            val title = attr.string("name").ifBlank { attr.string("title") }.ifBlank { snippet?.string("title").orEmpty() }
            val artist = attr.string("artistName").ifBlank { attr.string("artist") }.ifBlank { snippet?.string("videoOwnerChannelTitle").orEmpty() }
            val id = row.obj("contentDetails")?.string("videoId").orEmpty().ifBlank { row.string("videoId") }.takeIf { VIDEO_ID.matches(it) }
            if (title.isBlank() && id == null) null else ImportedSong(clean(title), clean(artist), clean(attr.string("albumName").ifBlank { attr.string("album") }), attr.string("durationInMillis").toLongOrNull() ?: 0,
                if (provider == ImportProvider.YOUTUBE) id else null)
        }
        return if (songs.isEmpty()) emptyList() else listOf(importedPlaylist(provider, name, songs))
    }
    private fun appleXml(text: String, name: String): List<ImportedPlaylist> {
        require(!text.contains("<!ENTITY", ignoreCase = true)) { "XML entity declarations are not supported." }
        val factory = DocumentBuilderFactory.newInstance().apply {
            isExpandEntityReferences = false
            // Apple exports include a plist DOCTYPE. Do not fetch it or resolve external entities.
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false) }
        }
        val document = factory.newDocumentBuilder().apply {
            setEntityResolver { _, _ -> InputSource(StringReader("")) }
        }.parse(InputSource(StringReader(text)))
        fun Element.children(): List<Element> = (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }
        fun Element.dict(): Map<String, Element> {
            val children = children()
            return children.chunked(2).mapNotNull { pair -> pair.takeIf { it.size == 2 && it[0].tagName == "key" }?.let { it[0].textContent to it[1] } }.toMap()
        }
        fun Map<String, Element>.value(key: String) = get(key)?.textContent.orEmpty()
        val library = document.documentElement.children().firstOrNull { it.tagName == "dict" }?.dict() ?: return emptyList()
        val songsById = library["Tracks"]?.dict().orEmpty().mapNotNull { (id, element) ->
            val row = element.dict()
            val title = row.value("Name")
            if (title.isBlank() || row.value("Kind").contains("Podcast", true) || row["Podcast"]?.tagName == "true") null
            else id to ImportedSong(clean(title), clean(row.value("Artist").ifBlank { row.value("Album Artist") }), clean(row.value("Album")), row.value("Total Time").toLongOrNull()?.coerceAtLeast(0) ?: 0)
        }.toMap()
        val playlists = library["Playlists"]?.children().orEmpty().mapNotNull { element ->
            val playlist = element.dict()
            val items = playlist["Playlist Items"]?.children().orEmpty().mapNotNull { songsById[it.dict().value("Track ID")] }
            if (items.isEmpty() || playlist["Folder"]?.tagName == "true" || playlist["Master"]?.tagName == "true") null
            else importedPlaylist(ImportProvider.APPLE, playlist.value("Name").ifBlank { name }, items)
        }
        return if (songsById.isNotEmpty()) listOf(importedPlaylist(ImportProvider.APPLE, if (playlists.isEmpty()) name else "All library tracks", songsById.values.toList())) + playlists else playlists
    }

    /** CSV with quoted separators, quotes and multiline fields; common English/Russian headings. */
    private fun csv(provider: ImportProvider, text: String, name: String): List<ImportedPlaylist> {
        if (text.isBlank()) return emptyList()
        val firstLine = text.lineSequence().first().trim()
        val separator = listOf(',', ';', '\t').maxBy { candidate -> firstLine.count { it == candidate } }
        val rows = csvRows(text, separator)
        if (rows.size < 2) return emptyList()
        val header = rows.first().map { it.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]"), "") }
        fun column(vararg keys: String): Int = keys.firstNotNullOfOrNull { k -> header.indexOf(k).takeIf { it >= 0 } } ?: -1
        val titleCol = column("trackname", "songname", "tracktitle", "title", "name", "track", "song", "videotitle", "trackdescription", "название", "трек", "песня")
        val artistCol = column("artistname", "artist", "trackartist", "songartist", "artists", "artistnames", "author", "channel", "channelname", "исполнитель", "артист")
        val albumCol = column("albumname", "album", "альбом")
        val playlistCol = column("playlistname", "playlist", "плейлист")
        val idCol = column("videoid", "trackid", "spotifyuri", "uri", "id", "applemusictrackidentifier", "storeid")
        val linkCol = column("permalinkurl", "sourceurl", "trackurl", "url", "link", "spotifyuri")
        val durationCol = column("durationms", "durationinmillis", "total time".replace(" ", ""), "durationmilliseconds", "trackdurationmilliseconds")
        if (titleCol < 0 && !(provider == ImportProvider.YOUTUBE && idCol >= 0)) return emptyList()
        val groups = linkedMapOf<String, MutableList<ImportedSong>>()
        rows.drop(1).forEach { row ->
            fun at(index: Int) = row.getOrNull(index).orEmpty().trim()
            val title = at(titleCol)
            val id = when (provider) {
                ImportProvider.YOUTUBE -> at(idCol).takeIf { VIDEO_ID.matches(it) }
                ImportProvider.SPOTIFY -> at(idCol).removePrefix("spotify:track:").takeIf { SPOTIFY_ID.matches(it) }
                ImportProvider.APPLE -> at(idCol).takeIf { it.matches(Regex("[1-9][0-9]{1,14}")) }
                else -> null
            }
            if (title.isBlank() && id == null) return@forEach
            val playlist = at(playlistCol).ifBlank { name.removeSuffix("-videos") }
            groups.getOrPut(playlist) { mutableListOf() } += ImportedSong(clean(title), clean(at(artistCol)), clean(at(albumCol)), durationMs = at(durationCol).toLongOrNull()?.coerceAtLeast(0) ?: 0L, externalId = id, sourceLink = PersonalPlaylistParser.sourceLink(provider, at(linkCol)))
        }
        return groups.map { (playlist, songs) -> importedPlaylist(provider, playlist, songs) }
    }

    private fun csvRows(text: String, separator: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        fun cell() { row += field.toString(); field.clear() }
        fun line() { cell(); if (row.any(String::isNotBlank)) rows += row.toList(); row.clear() }
        while (i < text.length) {
            val ch = text[i++]
            when {
                ch == '"' && quoted && i < text.length && text[i] == '"' -> { field.append('"'); i++ }
                ch == '"' && quoted -> quoted = false
                ch == '"' && field.isEmpty() -> quoted = true
                !quoted && ch == separator -> cell()
                !quoted && (ch == '\r' || ch == '\n') -> { if (ch == '\r' && text.getOrNull(i) == '\n') i++; line() }
                else -> field.append(ch)
            }
            require(field.length <= 100_000 && row.size <= 256 && rows.size <= MAX_TRACKS + 2) { "CSV exceeds the supported size." }
        }
        require(!quoted) { "CSV contains an unclosed quoted field." }
        if (field.isNotEmpty() || row.isNotEmpty()) line()
        return rows
    }

    private fun m3u(provider: ImportProvider, text: String, name: String): List<ImportedPlaylist> {
        // Only metadata after EXTINF is imported; arbitrary stream/file URLs are ignored.
        val songs = text.lineSequence().filter { it.startsWith("#EXTINF:", true) }.mapNotNull { line ->
            val info = line.substringAfter(',', "").trim()
            if (info.isBlank()) null else {
                val artist = info.substringBefore(" - ", "")
                val title = if (artist.isBlank()) info else info.substringAfter(" - ")
                val duration = line.substringAfter(':').substringBefore(',').toLongOrNull()?.coerceIn(0, 86_400)?.times(1000) ?: 0
                ImportedSong(clean(title), clean(artist), durationMs = duration)
            }
        }.toList()
        return if (songs.isEmpty()) emptyList() else listOf(importedPlaylist(provider, name, songs))
    }
}

/** Durable online metadata, kept locally. No tokens or streaming URLs in this file. */
class ImportedLibraryStore(context: Context) {
    private val app = context.applicationContext
    private val file = AtomicFile(File(app.noBackupFilesDir, "online-library.json"))
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun read(): List<ImportedPlaylist> = withContext(Dispatchers.IO) { mutex.withLock { readLocked() } }
    suspend fun parse(provider: ImportProvider, uri: Uri): List<ImportedPlaylist> = withContext(Dispatchers.IO) {
        val name = app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        } ?: "playlist"
        app.contentResolver.openInputStream(uri)?.use { ImportedLibraryParser.parse(provider, name, it) } ?: error("Could not read the file.")
    }
    suspend fun add(incoming: List<ImportedPlaylist>): List<ImportedPlaylist> = mutate { current ->
        val combined = (current + incoming).distinctBy { it.id }
        require(combined.size <= MAX_PLAYLISTS && combined.sumOf { it.songs.size } <= MAX_TRACKS) { "Imported library limit reached." }
        combined
    }
    suspend fun remove(id: String): List<ImportedPlaylist> = mutate { it.filterNot { playlist -> playlist.id == id } }
    suspend fun setMatch(playlistId: String, index: Int, match: ImportedMatch?): List<ImportedPlaylist> = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId || index !in playlist.songs.indices) playlist
            else playlist.copy(songs = playlist.songs.toMutableList().apply { set(index, get(index).copy(match = match)) })
        }
    }
    suspend fun setMatches(playlistId: String, matches: Map<Int, ImportedMatch>): List<ImportedPlaylist> = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId) playlist else playlist.copy(songs = playlist.songs.mapIndexed { index, song ->
                matches[index]?.let { song.copy(match = it) } ?: song
            })
        }
    }
    suspend fun setEnriched(playlistId: String, updates: Map<Int, ImportedSong>): List<ImportedPlaylist> = mutate { current ->
        current.map { playlist ->
            if (playlist.id != playlistId) playlist else playlist.copy(songs = playlist.songs.mapIndexed { index, song ->
                updates[index] ?: song
            })
        }
    }
    private suspend fun mutate(change: (List<ImportedPlaylist>) -> List<ImportedPlaylist>): List<ImportedPlaylist> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current = change(readLocked())
            val stream = file.startWrite()
            try { stream.write(json.encodeToString(current).toByteArray(Charsets.UTF_8)); file.finishWrite(stream) }
            catch (e: Exception) { file.failWrite(stream); throw e }
            current
        }
    }
    private fun readLocked(): List<ImportedPlaylist> =
        if (!file.baseFile.exists()) emptyList() else json.decodeFromString<List<ImportedPlaylist>>(file.readFully().toString(Charsets.UTF_8))
}

/** Some servers use URLs as IDs (including WebDAV); persist only a stable digest. */
internal fun remoteTrackKey(id: String): String = MessageDigest.getInstance("SHA-256")
    .digest(id.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

/** Conservative auto-matching: exact normalized title and artist, optional duration corroboration. */
internal fun exactMatch(song: ImportedSong, candidates: List<RemoteTrack>): RemoteTrack? {
    fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    val title = normalize(song.title)
    val artist = normalize(song.artist)
    if (title.isBlank() || artist.isBlank()) return null
    val matches = candidates.filter {
        normalize(it.title) == title && normalize(it.artist) == artist &&
            (song.durationMs <= 0 || it.durationMs <= 0 || kotlin.math.abs(song.durationMs - it.durationMs) <= 10_000)
    }.distinctBy { it.accountId to it.id }
    return matches.singleOrNull()
}
