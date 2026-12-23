package dev.noloquideus.nothingplayer.remote

import java.net.URI
import java.net.URLDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlinx.serialization.json.*
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.TimeUnit

data class SpotifyAuthorization(
    val clientId: String,
    val redirectUri: String,
    val state: String,
    val verifier: String,
    val createdAt: Long,
    val url: String,
)

fun pkceChallenge(verifier: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

data class DirectLibraryImport(val playlists: List<ImportedPlaylist>, val skippedPlaylists: Int = 0)

/** Read-only metadata imports through official APIs. Access tokens and API keys are never persisted. */
class LibraryImportClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(35, TimeUnit.SECONDS)
        .followRedirects(false).followSslRedirects(false).build()
    private val random = SecureRandom()

    fun spotifyAuthorization(clientId: String, packageName: String): SpotifyAuthorization = spotifyAuthorizationForRedirect(clientId,spotifyRedirect(packageName))

    fun spotifyAuthorizationForRedirect(clientId:String,redirect:String):SpotifyAuthorization {
        require(clientId.matches(Regex("[A-Za-z0-9]{16,80}"))) { "Enter a valid Spotify Client ID." }
        val uri=URI(redirect)
        require(uri.rawQuery==null&&uri.rawFragment==null&&(uri.scheme!="http"||uri.host=="127.0.0.1"&&uri.port in 1..65535)){"Only an explicit loopback or app redirect is allowed"}
        val state = randomToken()
        val verifier = randomToken()
        val url = "https://accounts.spotify.com/authorize".toHttpUrl().newBuilder()
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("response_type", "code")
            .addQueryParameter("redirect_uri", redirect)
            .addQueryParameter("scope", "user-library-read playlist-read-private playlist-read-collaborative")
            .addQueryParameter("state", state)
            .addQueryParameter("code_challenge_method", "S256")
            .addQueryParameter("code_challenge", pkceChallenge(verifier))
            .build().toString()
        return SpotifyAuthorization(clientId, redirect, state, verifier, (System.nanoTime()/1_000_000L), url)
    }

    fun validateCallback(pending: SpotifyAuthorization, callbackUrl:String):String {
        val expected=URI(pending.redirectUri)
        val callback=URI(callbackUrl)
        require(callback.scheme==expected.scheme&&callback.host==expected.host&&callback.port==expected.port&&callback.path.orEmpty()==expected.path.orEmpty()&&callback.userInfo==null&&callback.rawFragment==null){"Invalid Spotify callback."}
        val params=mutableMapOf<String,String>()
        callback.rawQuery.orEmpty().split('&').filter(String::isNotBlank).forEach{item->
            val k=URLDecoder.decode(item.substringBefore('='),Charsets.UTF_8)
            val v=URLDecoder.decode(item.substringAfter('=',""),Charsets.UTF_8)
            require(params.put(k,v)==null){"Duplicate callback parameter"}
        }
        require(params["state"]==pending.state&&(System.nanoTime()/1_000_000L)-pending.createdAt in 0..600_000L){"Spotify sign-in expired or could not be verified."}
        require(params["error"]==null){"Spotify authorization was declined."}
        return params["code"]?.takeIf{it.isNotBlank()&&it.length<=2048}?:error("Spotify did not return an authorization code.")
    }

    suspend fun importSpotify(auth: SpotifyAuthorization, code: String): DirectLibraryImport = withContext(Dispatchers.IO) {
        val token = requestJson(Request.Builder().url("https://accounts.spotify.com/api/token").post(FormBody.Builder()
            .add("grant_type", "authorization_code").add("code", code).add("client_id", auth.clientId)
            .add("redirect_uri", auth.redirectUri).add("code_verifier", auth.verifier).build()).build()).text("access_token")
        require(token.isNotBlank()) { "Spotify did not return an access token." }
        suspend fun api(path: String, offset: Int? = null): JsonObject {
            val url = "https://api.spotify.com/v1/$path".toHttpUrl().newBuilder().apply {
                if (offset != null) { addQueryParameter("offset", offset.toString()); addQueryParameter("limit", "50") }
            }.build()
            return requestJson(Request.Builder().url(url).header("Authorization", "Bearer $token").build())
        }
        suspend fun pages(path: String, limit: Int): List<JsonObject> {
            val result = mutableListOf<JsonObject>()
            var offset = 0
            repeat(400) {
                val page = api(path, offset)
                val items = page.array("items")
                require(items.size <= 50 && result.size + items.size <= limit) { "Spotify library exceeds the import limit." }
                result += items.mapNotNull { it as? JsonObject }
                if (page.text("next").isBlank() || items.isEmpty()) return result
                offset += items.size
            }
            error("Spotify pagination limit reached.")
        }
        val accountId = api("me").text("id")
        require(accountId.isNotBlank()) { "Could not identify your Spotify account." }
        val all = mutableListOf<ImportedPlaylist>()
        val saved = pages("me/tracks", 15_000).mapNotNull(::spotifySong)
        if (saved.isNotEmpty()) all += importedPlaylist(ImportProvider.SPOTIFY, "Liked songs", saved)
        var skipped = 0
        for (playlist in pages("me/playlists", 300)) {
            // Transfer the user's own playlists, not other users' playlist catalogues.
            if (playlist.obj("owner")?.text("id") != accountId) { skipped++; continue }
            val id = playlist.text("id")
            if (!id.matches(Regex("[A-Za-z0-9]{22}"))) { skipped++; continue }
            val songs = try {
                pages("playlists/$id/items", 15_000).mapNotNull(::spotifySong)
            } catch (e: ImportHttpException) {
                if (e.status == 403 || e.status == 404) { skipped++; continue } else throw e
            }
            if (songs.isNotEmpty()) all += importedPlaylist(ImportProvider.SPOTIFY, playlist.text("name"), songs)
            require(all.sumOf { it.songs.size } <= 15_000) { "Spotify library exceeds the import limit." }
        }
        require(all.isNotEmpty()) { "No Spotify songs or accessible owned playlists found." }
        DirectLibraryImport(all, skipped)
    }

    suspend fun importYouTubePlaylist(playlistLink: String, key: String): ImportedPlaylist = withContext(Dispatchers.IO) {
        val id = parsePlaylistId(playlistLink) ?: error("Enter a YouTube Music playlist URL or ID.")
        require(key.isNotBlank()) { "A YouTube Data API key is required." }
        suspend fun api(endpoint: String, params: Map<String, String>): JsonObject {
            val url = "https://www.googleapis.com/youtube/v3/$endpoint".toHttpUrl().newBuilder()
                .addQueryParameter("key", key.trim()).apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }.build()
            return requestJson(Request.Builder().url(url).build())
        }
        val label = (api("playlists", mapOf("part" to "snippet", "id" to id)).array("items").firstOrNull() as? JsonObject)
            ?.obj("snippet")?.text("title").orEmpty().ifBlank { "YouTube playlist" }
        val songs = mutableListOf<ImportedSong>()
        var pageToken = ""
        val visited = hashSetOf<String>()
        repeat(300) {
            require(visited.add(pageToken)) { "YouTube returned duplicate page tokens." }
            val params = mutableMapOf("part" to "snippet,contentDetails", "playlistId" to id, "maxResults" to "50")
            if (pageToken.isNotBlank()) params["pageToken"] = pageToken
            val page = api("playlistItems", params)
            for (item in page.array("items").mapNotNull { it as? JsonObject }) {
                val snippet = item.obj("snippet") ?: continue
                val videoId = item.obj("contentDetails")?.text("videoId").orEmpty().takeIf { VIDEO_ID.matches(it) } ?: continue
                val title = snippet.text("title").takeUnless { it.equals("Private video", true) || it.equals("Deleted video", true) }.orEmpty()
                val author = snippet.text("videoOwnerChannelTitle")
                songs += ImportedSong(title, author.removeSuffix(" - Topic"), externalId = videoId)
            }
            require(songs.size <= 15_000) { "Playlist exceeds the import limit." }
            pageToken = page.text("nextPageToken")
            if (pageToken.isBlank()) {
                require(songs.isNotEmpty()) { "No accessible playlist items were found." }
                return@withContext importedPlaylist(ImportProvider.YOUTUBE, label, songs)
            }
        }
        error("YouTube pagination limit reached.")
    }

    /** Enrich exported YouTube Music video IDs only when the user supplies a Data API key. */
    suspend fun enrichYouTube(playlists: List<ImportedPlaylist>, key: String): List<ImportedPlaylist> = withContext(Dispatchers.IO) {
        if (key.isBlank()) return@withContext playlists
        val ids = playlists.flatMap { it.songs }.filter { it.title.isBlank() }.mapNotNull { it.externalId?.takeIf(VIDEO_ID::matches) }.distinct()
        val details = mutableMapOf<String, Pair<String, String>>()
        for (batch in ids.chunked(50)) {
            val url = "https://www.googleapis.com/youtube/v3/videos".toHttpUrl().newBuilder()
                .addQueryParameter("part", "snippet").addQueryParameter("id", batch.joinToString(",")).addQueryParameter("key", key.trim()).build()
            val response = requestJson(Request.Builder().url(url).build())
            response.array("items").mapNotNull { it as? JsonObject }.forEach {
                val snippet = it.obj("snippet") ?: return@forEach
                details[it.text("id")] = snippet.text("title") to snippet.text("channelTitle").removeSuffix(" - Topic")
            }
        }
        playlists.map { p ->
            importedPlaylist(p.provider, p.name, p.songs.map { s ->
                val detail = s.externalId?.let(details::get)
                if (detail == null || s.title.isNotBlank()) s else s.copy(title = detail.first, artist = detail.second)
            })
        }
    }

    /** Authorized MusicKit tokens are supplied by the user; no browser/session scraping. */
    suspend fun importAppleLibrary(developerToken:String,userToken:String):DirectLibraryImport=withContext(Dispatchers.IO){
        require(developerToken.length in 10..8192&&userToken.length in 10..8192){"Developer and Music User tokens are required"}
        val origin="https://api.music.apple.com"
        suspend fun pages(path:String,max:Int):List<JsonObject>{
            var next=path
            val visited=hashSetOf<String>()
            val result=mutableListOf<JsonObject>()
            repeat(400){
                val url=(if(next.startsWith("/"))origin+next else next).toHttpUrl()
                require(url.scheme=="https"&&url.host=="api.music.apple.com"&&url.encodedPath.startsWith("/v1/me/library/")&&url.username.isEmpty()&&url.password.isEmpty()){"Invalid Apple Music pagination link"}
                require(visited.add(url.toString())){"Duplicate Apple Music page"}
                val obj=requestJson(Request.Builder().url(url).header("Authorization","Bearer $developerToken").header("Music-User-Token",userToken).build())
                result+=obj.array("data").mapNotNull{it as? JsonObject}
                require(result.size<=max){"Apple Music library exceeds the import limit"}
                next=obj.text("next")
                if(next.isBlank())return result
            }
            error("Apple Music pagination limit reached")
        }
        fun song(row:JsonObject):ImportedSong? {
            val a=row.obj("attributes")?:return null
            val name=a.text("name").takeIf(String::isNotBlank)?:return null
            val catalog=a.obj("playParams")?.text("catalogId")?.takeIf{it.matches(Regex("[1-9][0-9]{1,14}"))}
            return ImportedSong(name,a.text("artistName"),a.text("albumName"),a.text("durationInMillis").toLongOrNull()?:0,catalog)
        }
        val results=mutableListOf<ImportedPlaylist>()
        val songs=pages("/v1/me/library/songs?limit=100",15000).mapNotNull(::song)
        if(songs.isNotEmpty())results+=importedPlaylist(ImportProvider.APPLE,"Library songs",songs)
        var skipped=0
        for(item in pages("/v1/me/library/playlists?limit=100",300)){
            val id=item.text("id")
            if(!id.matches(Regex("[A-Za-z0-9._-]{1,200}"))){skipped++;continue}
            val list=try{pages("/v1/me/library/playlists/$id/tracks?limit=100",15000).mapNotNull(::song)}catch(e:ImportHttpException){if(e.status in setOf(403,404)){skipped++;continue}else throw e}
            if(list.isNotEmpty())results+=importedPlaylist(ImportProvider.APPLE,item.obj("attributes")?.text("name").orEmpty().ifBlank{"Playlist"},list)
            require(results.sumOf{it.songs.size}<=15000){"Apple Music library exceeds import limit"}
        }
        require(results.isNotEmpty()){"No Apple Music library songs returned"}
        DirectLibraryImport(results,skipped)
    }

    private fun randomToken(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))
    private suspend fun requestJson(request: Request): JsonObject = suspendCancellableCoroutine { continuation ->
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(IOException("Could not reach the service. Check your connection."))
            }
            override fun onResponse(call: Call, response: Response) {
                val result = runCatching {
                    response.use {
                        if (!it.isSuccessful) throw ImportHttpException(it.code)
                        val body = it.body ?: error("Service returned no data.")
                        // Never log auth headers or the service's response.
                        val source = body.source()
                        require(!source.request(8L * 1024 * 1024 + 1)) { "Service response is too large." }
                        Json.parseToJsonElement(source.readUtf8()) as? JsonObject ?: error("Service returned invalid data.")
                    }
                }
                if (continuation.isActive) result.onSuccess { continuation.resume(it) }.onFailure { continuation.resumeWithException(it) }
            }
        })
    }

    private fun JsonObject.text(name: String): String = (get(name) as? JsonPrimitive)?.contentOrNull.orEmpty()
    private fun JsonObject.obj(name: String) = get(name) as? JsonObject
    private fun JsonObject.array(name: String) = (get(name) as? JsonArray).orEmpty()
    private fun spotifySong(root: JsonObject): ImportedSong? {
        val song = root.obj("item") ?: root.obj("track") ?: return null
        if (song.text("type") == "episode") return null
        val title = song.text("name").takeIf(String::isNotBlank) ?: return null
        return ImportedSong(title, song.array("artists").mapNotNull { (it as? JsonObject)?.text("name") }.joinToString(", "),
            song.obj("album")?.text("name").orEmpty(), song.text("duration_ms").toLongOrNull() ?: 0,
            song.text("id").takeIf { it.matches(Regex("[A-Za-z0-9]{22}")) })
    }

    companion object {
        const val SPOTIFY_HOST = "import"
        fun spotifyRedirect(packageName: String) = "$packageName.spotify://$SPOTIFY_HOST"
        fun parsePlaylistId(value: String): String? {
            val clean = value.trim()
            val pattern = Regex("[A-Za-z0-9_-]{10,100}")
            if (pattern.matches(clean)) return clean
            val uri = runCatching { clean.toHttpUrl() }.getOrNull() ?: return null
            if (uri.scheme != "https" || uri.host !in setOf("music.youtube.com", "www.youtube.com", "youtube.com", "m.youtube.com")) return null
            return uri.queryParameter("list")?.takeIf(pattern::matches)
        }
    }
}

class ImportHttpException(val status: Int) : Exception(when (status) {
    401 -> "The service authorization expired. Sign in again."
    403 -> "The service denied access. Check API permissions, subscription or account access."
    404 -> "The requested playlist is unavailable."
    429 -> "The service rate limit was reached. Please try again later."
    else -> "Service request failed (HTTP $status)."
})
