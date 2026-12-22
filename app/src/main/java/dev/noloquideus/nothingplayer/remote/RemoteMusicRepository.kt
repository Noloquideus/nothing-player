package dev.noloquideus.nothingplayer.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.json.JSONArray
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class RemoteService { SUBSONIC, JELLYFIN, AUDIUS, JAMENDO, PLEX, WEBDAV, INTERNET_ARCHIVE, SOUNDCLOUD }

@Serializable
data class RemoteAccount(
    val id: String,
    val service: RemoteService,
    val name: String,
    val serverUrl: String,
    val username: String = "",
    val secret: String = "",
    val apiKey: Boolean = false,
    val userId: String = "",
    val clientSecret: String = "",
)

data class RemoteTrack(
    val id: String,
    val accountId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val streamUrl: String,
    val downloadAllowed: Boolean = false,
)

data class RemotePage(val tracks: List<RemoteTrack>, val hasMore: Boolean)

/** Credentials stay in Android Keystore encrypted app storage; passwords are never placed in logs. */
class RemoteMusicRepository(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("remote_music", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    var accounts: List<RemoteAccount> = loadAccounts()
        private set

    suspend fun connectSubsonic(server: String, username: String, passwordOrKey: String, apiKey: Boolean): RemoteAccount = withContext(Dispatchers.IO) {
        val base = normalizeServer(server)
        require(passwordOrKey.isNotBlank()) { "Enter a password or API key" }
        require(apiKey || username.isNotBlank()) { "Enter the username" }
        val account = RemoteAccount(UUID.randomUUID().toString(), RemoteService.SUBSONIC, "OpenSubsonic · ${base.hostLabel()}", base, username.trim(), passwordOrKey, apiKey)
        subsonicResponse(account, "ping")
        add(account)
        account
    }

    suspend fun connectJellyfin(server: String, username: String, password: String): RemoteAccount = withContext(Dispatchers.IO) {
        val base = normalizeServer(server)
        require(username.isNotBlank() && password.isNotBlank()) { "Enter your Jellyfin username and password" }
        val body = JSONObject().put("Username", username.trim()).put("Pw", password).toString()
        val request = Request.Builder().url("$base/Users/AuthenticateByName")
            .header("Authorization", "MediaBrowser Client=\"Nothing Player\", Device=\"Android\", DeviceId=\"${deviceId()}\", Version=\"0.9.0\"")
            .post(body.toRequestBody("application/json".toMediaType())).build()
        val response = requestJson(request)
        val token = response.optString("AccessToken")
        val userId = response.optJSONObject("User")?.optString("Id").orEmpty()
        require(token.isNotBlank() && userId.isNotBlank()) { "Jellyfin did not return an access token" }
        val account = RemoteAccount(UUID.randomUUID().toString(), RemoteService.JELLYFIN, "Jellyfin · ${base.hostLabel()}", base, username.trim(), token, userId = userId)
        add(account)
        account
    }

    suspend fun saveAudiusKey(key: String) = withContext(Dispatchers.IO) {
        val existing = accounts.firstOrNull { it.service == RemoteService.AUDIUS }
        val account = RemoteAccount(existing?.id ?: "audius", RemoteService.AUDIUS, "Audius", "https://api.audius.co/v1", secret = key.trim(), apiKey = true)
        add(account)
    }

    suspend fun connectJamendo(clientId: String): RemoteAccount = withContext(Dispatchers.IO) {
        require(clientId.isNotBlank()) { "Enter the Jamendo client ID" }
        val account = RemoteAccount("jamendo", RemoteService.JAMENDO, "Jamendo", "https://api.jamendo.com/v3.0", secret = clientId.trim(), apiKey = true)
        jamendoTracks(account, "", 0, 1)
        add(account)
        account
    }

    suspend fun connectPlex(server: String, token: String): RemoteAccount = withContext(Dispatchers.IO) {
        val base = normalizeServer(server)
        require(token.isNotBlank()) { "Enter the Plex token" }
        val account = RemoteAccount(UUID.randomUUID().toString(), RemoteService.PLEX, "Plex · ${base.hostLabel()}", base, secret = token.trim(), apiKey = true)
        requestText(Request.Builder().url("$base/library/sections").header("X-Plex-Token", account.secret).build())
        add(account)
        account
    }

    suspend fun connectWebDav(server: String, username: String, appPassword: String): RemoteAccount = withContext(Dispatchers.IO) {
        val base = normalizeServer(server)
        require(username.isNotBlank() && appPassword.isNotBlank()) { "Enter the WebDAV username and app password" }
        val account = RemoteAccount(UUID.randomUUID().toString(), RemoteService.WEBDAV, "WebDAV · ${base.hostLabel()}", base, username.trim(), appPassword.trim())
        webDavTracks(account, "", 0, 1)
        add(account)
        account
    }

    suspend fun connectSoundCloud(clientId: String, clientSecret: String): RemoteAccount = withContext(Dispatchers.IO) {
        require(clientId.isNotBlank() && clientSecret.isNotBlank()) { "Enter the SoundCloud client ID and client secret" }
        val basic = Base64.encodeToString("${clientId.trim()}:${clientSecret.trim()}".toByteArray(), Base64.NO_WRAP)
        val body = "grant_type=client_credentials".toRequestBody("application/x-www-form-urlencoded".toMediaType())
        val tokenJson = requestJson(Request.Builder().url("https://secure.soundcloud.com/oauth/token").header("Authorization", "Basic $basic").header("Accept", "application/json").post(body).build())
        val token = tokenJson.optString("access_token")
        require(token.isNotBlank()) { "SoundCloud did not return an access token" }
        val account = RemoteAccount("soundcloud", RemoteService.SOUNDCLOUD, "SoundCloud", "https://api.soundcloud.com", username = clientId.trim(), secret = token, clientSecret = clientSecret.trim())
        add(account)
        account
    }

    suspend fun connectInternetArchive(): RemoteAccount = withContext(Dispatchers.IO) {
        val account = RemoteAccount("internet-archive", RemoteService.INTERNET_ARCHIVE, "Internet Archive", "https://archive.org")
        add(account)
        account
    }

    fun remove(id: String) {
        accounts = accounts.filterNot { it.id == id }
        saveAccounts()
    }

    suspend fun tracks(accountId: String, query: String, offset: Int, limit: Int = 50): RemotePage = withContext(Dispatchers.IO) {
        val account = accounts.firstOrNull { it.id == accountId }
            ?: if (accountId == "audius") RemoteAccount("audius", RemoteService.AUDIUS, "Audius", "https://api.audius.co/v1") else error("Source is not connected")
        when (account.service) {
            RemoteService.SUBSONIC -> subsonicTracks(account, query, offset, limit)
            RemoteService.JELLYFIN -> jellyfinTracks(account, query, offset, limit)
            RemoteService.AUDIUS -> audiusTracks(account, query, offset, limit)
            RemoteService.JAMENDO -> jamendoTracks(account, query, offset, limit)
            RemoteService.PLEX -> plexTracks(account, query, offset, limit)
            RemoteService.WEBDAV -> webDavTracks(account, query, offset, limit)
            RemoteService.INTERNET_ARCHIVE -> internetArchiveTracks(account, query, offset, limit)
            RemoteService.SOUNDCLOUD -> soundCloudTracks(account, query, offset, limit)
        }
    }

    private fun subsonicTracks(account: RemoteAccount, query: String, offset: Int, limit: Int): RemotePage {
        val root = subsonicResponse(account, "search3", mapOf(
            "query" to query, "artistCount" to "0", "albumCount" to "0", "songCount" to limit.toString(), "songOffset" to offset.toString(),
        ))
        val songs = root.optJSONObject("searchResult3")?.optJSONArray("song")
        val tracks = (0 until (songs?.length() ?: 0)).mapNotNull { index ->
            val song = songs?.optJSONObject(index) ?: return@mapNotNull null
            val id = song.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val art = song.optString("coverArt").takeIf(String::isNotBlank)?.let { subsonicUrl(account, "getCoverArt", mapOf("id" to it)) }
            RemoteTrack(id, account.id, song.optString("title", "Unknown track"), song.optString("artist", "Unknown artist"),
                song.optString("album"), song.optLong("duration") * 1000L, art, subsonicUrl(account, "stream", mapOf("id" to id)))
        }
        return RemotePage(tracks, tracks.size == limit)
    }

    private fun jellyfinTracks(account: RemoteAccount, query: String, offset: Int, limit: Int): RemotePage {
        val builder = ("${account.serverUrl}/Users/${account.userId}/Items").toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("Recursive", "true").addQueryParameter("IncludeItemTypes", "Audio")
            .addQueryParameter("SortBy", "SortName").addQueryParameter("StartIndex", offset.toString())
            .addQueryParameter("Limit", limit.toString())
        if (query.isNotBlank()) builder.addQueryParameter("SearchTerm", query)
        val root = requestJson(Request.Builder().url(builder.build()).header("Authorization", "MediaBrowser Token=\"${account.secret}\"").build())
        val items = root.optJSONArray("Items")
        val tracks = (0 until (items?.length() ?: 0)).mapNotNull { index ->
            val item = items?.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("Id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val artist = item.optJSONArray("Artists")?.optString(0)?.takeIf(String::isNotBlank) ?: item.optString("AlbumArtist", "Unknown artist")
            val image = if (item.optJSONObject("ImageTags")?.has("Primary") == true) "${account.serverUrl}/Items/$id/Images/Primary?ApiKey=${account.secret}" else null
            RemoteTrack(id, account.id, item.optString("Name", "Unknown track"), artist, item.optString("Album"),
                item.optLong("RunTimeTicks") / 10_000L, image, "${account.serverUrl}/Audio/$id/stream?ApiKey=${account.secret}")
        }
        return RemotePage(tracks, offset + tracks.size < root.optInt("TotalRecordCount", offset + tracks.size))
    }

    private fun audiusTracks(account: RemoteAccount, query: String, offset: Int, limit: Int): RemotePage {
        val path = if (query.isBlank()) "tracks/trending" else "tracks/search"
        val builder = "${account.serverUrl}/$path".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("limit", limit.toString()).addQueryParameter("offset", offset.toString())
        if (query.isNotBlank()) builder.addQueryParameter("query", query)
        val request = Request.Builder().url(builder.build()).apply { if (account.secret.isNotBlank()) header("x-api-key", account.secret) }.build()
        val data = requestJson(request).optJSONArray("data")
        val tracks = (0 until (data?.length() ?: 0)).mapNotNull { index ->
            val item = data?.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            if (item.has("is_streamable") && !item.optBoolean("is_streamable")) return@mapNotNull null
            val artist = item.optJSONObject("user")?.optString("name").orEmpty().ifBlank { "Unknown artist" }
            val art = item.optJSONObject("artwork")?.optString("480x480")?.takeIf(String::isNotBlank)
            RemoteTrack(id, account.id, item.optString("title", "Unknown track"), artist, durationMs = item.optLong("duration") * 1000L,
                artworkUrl = art, streamUrl = "${account.serverUrl}/tracks/$id/stream", downloadAllowed = audiusDownloadAllowed(item))
        }
        return RemotePage(tracks, tracks.size == limit)
    }

    private fun jamendoTracks(account: RemoteAccount, query: String, offset: Int, limit: Int): RemotePage {
        val builder = "${account.serverUrl}/tracks/".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("client_id", account.secret).addQueryParameter("format", "json")
            .addQueryParameter("limit", limit.toString()).addQueryParameter("offset", offset.toString())
        if (query.isNotBlank()) builder.addQueryParameter("search", query)
        val data = requestJson(Request.Builder().url(builder.build()).build()).optJSONArray("results")
        val tracks = (0 until (data?.length() ?: 0)).mapNotNull { index ->
            val item = data?.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val stream = item.optString("audio").ifBlank { item.optString("audiodownload") }.takeIf(String::isNotBlank) ?: return@mapNotNull null
            RemoteTrack(id, account.id, item.optString("name", "Unknown track"), item.optString("artist_name", "Unknown artist"), item.optString("album_name"), item.optLong("duration") * 1000L, item.optString("album_image").takeIf(String::isNotBlank), stream, jamendoDownloadAllowed(item))
        }
        return RemotePage(tracks, tracks.size == limit)
    }

    /** Refresh creator permissions at download time, never use a streaming URL as a file. */
    suspend fun authorizedDownload(accountId: String, id: String): AuthorizedRemoteDownload = withContext(Dispatchers.IO) {
        val account = accounts.firstOrNull { it.id == accountId } ?: if (accountId == "audius") RemoteAccount("audius", RemoteService.AUDIUS, "Audius", "https://api.audius.co/v1") else error("Source is not connected")
        require(id.matches(Regex("[A-Za-z0-9_-]{1,80}"))) { "Invalid track ID" }
        when (account.service) {
            RemoteService.AUDIUS -> {
                val base = "https://api.audius.co/v1/tracks/" + id
                val item = requestJson(Request.Builder().url(base).apply {
                    if (account.secret.isNotBlank()) header("x-api-key", account.secret)
                }.build()).optJSONObject("data") ?: error("Track is no longer available")
                require(audiusDownloadAllowed(item)) { "Artist has not enabled public downloads" }
                // API key is only used for metadata. The public download endpoint handles redirects.
                AuthorizedRemoteDownload(base, base + "/download", item.optString("title"), item.optJSONObject("user")?.optString("name").orEmpty(), item.optJSONObject("artwork")?.optString("480x480"))
            }
            RemoteService.JAMENDO -> {
                val url = "https://api.jamendo.com/v3.0/tracks/".toHttpUrlOrNull()!!.newBuilder()
                    .addQueryParameter("client_id", account.secret).addQueryParameter("id", id)
                    .addQueryParameter("format", "json").addQueryParameter("audiodlformat", "mp32").build()
                val item = requestJson(Request.Builder().url(url).build()).optJSONArray("results")?.optJSONObject(0)
                    ?: error("Track is no longer available")
                require(jamendoDownloadAllowed(item)) { "Artist has not enabled public downloads" }
                val download = item.optString("audiodownload").toHttpUrlOrNull() ?: error("No authorized download available")
                require(download.isHttps && (download.host == "jamendo.com" || download.host.endsWith(".jamendo.com")))
                AuthorizedRemoteDownload("https://www.jamendo.com/track/" + id, download.toString(), item.optString("name"), item.optString("artist_name"), item.optString("album_image"))
            }
            else -> error("This source does not offer verified public downloads")
        }
    }

    private fun plexTracks(account: RemoteAccount, query: String, offset: Int, limit: Int): RemotePage {
        val sections = JSONObject(requestText(Request.Builder().url("${account.serverUrl}/library/sections").header("X-Plex-Token", account.secret).header("Accept", "application/json").build()))
            .optJSONObject("MediaContainer")?.optJSONArray("Directory")
        val music = (0 until (sections?.length() ?: 0)).mapNotNull { sections?.optJSONObject(it) }
            .firstOrNull { it.optString("type") == "artist" || it.optString("type") == "music" }
            ?: return RemotePage(emptyList(), false)
        val builder = "${account.serverUrl}${music.optString("key")}/all".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("type", "10").addQueryParameter("X-Plex-Token", account.secret)
            .addQueryParameter("X-Plex-Container-Start", offset.toString()).addQueryParameter("X-Plex-Container-Size", limit.toString())
        if (query.isNotBlank()) builder.addQueryParameter("title", query)
        val root = JSONObject(requestText(Request.Builder().url(builder.build()).header("X-Plex-Token", account.secret).header("Accept", "application/json").build())).optJSONObject("MediaContainer")
        val metadata = root?.optJSONArray("Metadata")
        val tracks = (0 until (metadata?.length() ?: 0)).mapNotNull { index ->
            val item = metadata?.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("ratingKey").takeIf(String::isNotBlank) ?: return@mapNotNull null
            RemoteTrack(id, account.id, item.optString("title", "Unknown track"), item.optString("grandparentTitle", item.optString("parentTitle", "Unknown artist")), item.optString("parentTitle"), item.optLong("duration"), null, "${account.serverUrl}/library/metadata/$id?X-Plex-Token=${account.secret}")
        }
        return RemotePage(tracks, (offset + tracks.size) < (root?.optInt("totalSize", offset + tracks.size) ?: offset + tracks.size))
    }

    private fun webDavTracks(account: RemoteAccount, query: String, offset: Int, limit: Int): RemotePage {
        val credentials = Base64.encodeToString("${account.username}:${account.secret}".toByteArray(), Base64.NO_WRAP)
        val body = "".toRequestBody("application/xml".toMediaType())
        val text = requestText(Request.Builder().url(account.serverUrl).header("Authorization", "Basic $credentials").header("Depth", "1").method("PROPFIND", body).build())
        val hrefs = Regex("<d:href>(.*?)</d:href>|<href>(.*?)</href>", RegexOption.IGNORE_CASE).findAll(text).mapNotNull { it.groupValues.drop(1).firstOrNull(String::isNotBlank) }.toList()
        val tracks = hrefs.mapNotNull { raw ->
            val decoded = raw.replace("&amp;", "&")
            val name = decoded.substringAfterLast('/').substringBefore('?')
            if (name.substringAfterLast('.', "").lowercase() !in setOf("mp3", "flac", "wav", "m4a", "aac", "ogg", "opus")) return@mapNotNull null
            if (query.isNotBlank() && !name.contains(query, true)) return@mapNotNull null
            val url = if (decoded.startsWith("http")) decoded else account.serverUrl.trimEnd('/') + "/" + decoded.trimStart('/')
            RemoteTrack(url, account.id, name.substringBeforeLast('.'), "WebDAV", streamUrl = url)
        }.drop(offset).take(limit)
        return RemotePage(tracks, tracks.size == limit)
    }

    private fun internetArchiveTracks(account: RemoteAccount, query: String, offset: Int, limit: Int): RemotePage {
        val q = if (query.isBlank()) "mediatype:audio" else "mediatype:audio AND (title:(${query}) OR creator:(${query}))"
        val search = "${account.serverUrl}/advancedsearch.php".toHttpUrlOrNull()!!.newBuilder().addQueryParameter("q", q).addQueryParameter("fl[]", "identifier,title,creator").addQueryParameter("output", "json").addQueryParameter("rows", limit.toString()).addQueryParameter("page", (offset / limit + 1).toString()).build()
        val docs = requestJson(Request.Builder().url(search).build()).optJSONObject("response")?.optJSONArray("docs")
        val tracks = (0 until (docs?.length() ?: 0)).mapNotNull { index ->
            val item = docs?.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("identifier").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val meta = runCatching { requestJson(Request.Builder().url("${account.serverUrl}/metadata/$id").build()) }.getOrNull()
            val files = meta?.optJSONArray("files") ?: return@mapNotNull null
            val file = (0 until files.length()).mapNotNull { files.optJSONObject(it) }.firstOrNull { f -> f.optString("name").substringAfterLast('.', "").lowercase() in setOf("mp3", "flac", "ogg", "wav", "m4a") } ?: return@mapNotNull null
            val fileName = file.optString("name")
            RemoteTrack("$id:$fileName", account.id, item.optString("title", id), item.optString("creator", "Internet Archive"), streamUrl = "${account.serverUrl}/download/$id/${fileName.split('/').joinToString("/")}")
        }
        return RemotePage(tracks, tracks.size == limit)
    }

    private fun soundCloudTracks(account: RemoteAccount, query: String, offset: Int, limit: Int): RemotePage {
        val builder = "${account.serverUrl}/tracks".toHttpUrlOrNull()!!.newBuilder().addQueryParameter("limit", limit.toString()).addQueryParameter("offset", offset.toString()).addQueryParameter("access", "playable")
        if (query.isNotBlank()) builder.addQueryParameter("q", query)
        val root = requestArray(Request.Builder().url(builder.build()).header("Authorization", "OAuth ${account.secret}").build())
        val tracks = (0 until root.length()).mapNotNull { index ->
            val item = root.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val stream = item.optString("stream_url").takeIf(String::isNotBlank) ?: "${account.serverUrl}/tracks/$id/stream"
            RemoteTrack(id, account.id, item.optString("title", "Unknown track"), item.optJSONObject("user")?.optString("username", "Unknown artist") ?: "Unknown artist", durationMs = item.optLong("duration"), artworkUrl = item.optString("artwork_url").takeIf(String::isNotBlank), streamUrl = stream)
        }
        return RemotePage(tracks, tracks.size == limit)
    }

    private fun subsonicResponse(account: RemoteAccount, path: String, params: Map<String, String> = emptyMap()): JSONObject {
        val root = requestJson(Request.Builder().url(subsonicUrl(account, path, params)).build()).optJSONObject("subsonic-response")
            ?: error("Invalid OpenSubsonic response")
        if (root.optString("status") != "ok") error(root.optJSONObject("error")?.optString("message") ?: "OpenSubsonic request failed")
        return root
    }

    private fun subsonicUrl(account: RemoteAccount, path: String, params: Map<String, String>): String {
        val builder = "${account.serverUrl}/rest/$path.view".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("v", "1.16.1").addQueryParameter("c", "NothingPlayer").addQueryParameter("f", "json")
        if (account.apiKey) builder.addQueryParameter("apiKey", account.secret)
        else {
            val salt = UUID.randomUUID().toString().replace("-", "")
            val token = MessageDigest.getInstance("MD5").digest((account.secret + salt).toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            builder.addQueryParameter("u", account.username).addQueryParameter("s", salt).addQueryParameter("t", token)
        }
        params.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        return builder.build().toString()
    }

    private fun requestJson(request: Request): JSONObject = client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) error("Server returned HTTP ${response.code}")
        JSONObject(response.body?.string().orEmpty())
    }

    private fun requestText(request: Request): String = client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) error("Server returned HTTP ${response.code}")
        response.body?.string().orEmpty()
    }

    private fun requestArray(request: Request): JSONArray = client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) error("Server returned HTTP ${response.code}")
        JSONArray(response.body?.string().orEmpty())
    }

    private fun add(account: RemoteAccount) {
        accounts = accounts.filterNot { it.id == account.id || (it.service == RemoteService.AUDIUS && account.service == RemoteService.AUDIUS) } + account
        saveAccounts()
    }

    private fun saveAccounts() {
        val plaintext = json.encodeToString(accounts).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val blob = cipher.iv + cipher.doFinal(plaintext)
        prefs.edit().putString("accounts", Base64.encodeToString(blob, Base64.NO_WRAP)).apply()
    }

    private fun loadAccounts(): List<RemoteAccount> = runCatching {
        val encoded = prefs.getString("accounts", null) ?: return emptyList()
        val blob = Base64.decode(encoded, Base64.DEFAULT)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, blob.copyOfRange(0, 12)))
        json.decodeFromString<List<RemoteAccount>>(cipher.doFinal(blob.copyOfRange(12, blob.size)).toString(Charsets.UTF_8))
    }.getOrDefault(emptyList())

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("remote_music_accounts", null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("remote_music_accounts", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    private fun normalizeServer(server: String): String {
        val trimmed = server.trim().trimEnd('/')
        val url = trimmed.toHttpUrlOrNull() ?: error("Enter a full server URL, including http:// or https://")
        require(url.scheme == "https" || url.scheme == "http") { "Unsupported server URL" }
        require(url.username.isEmpty() && url.password.isEmpty()) { "Do not put credentials in the server URL" }
        return trimmed
    }

    private fun String.hostLabel(): String = toHttpUrlOrNull()?.host.orEmpty()

    private fun deviceId(): String = prefs.getString("device_id", null) ?: UUID.randomUUID().toString().also {
        prefs.edit().putString("device_id", it).apply()
    }
}

internal fun audiusDownloadAllowed(item: JSONObject): Boolean =
    item.optBoolean("is_downloadable", false) && item.has("is_download_gated") &&
        !item.optBoolean("is_download_gated", true) &&
        item.optJSONObject("access")?.optBoolean("download", false) == true &&
        item.isNull("download_conditions")

internal fun jamendoDownloadAllowed(item: JSONObject): Boolean =
    item.optBoolean("audiodownload_allowed", false) && item.optString("audiodownload").isNotBlank()

data class AuthorizedRemoteDownload(val sourceUrl: String, val downloadUrl: String, val title: String, val artist: String, val artworkUrl: String? = null)
