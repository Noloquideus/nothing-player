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
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class RemoteService { SUBSONIC, JELLYFIN, AUDIUS }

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
                artworkUrl = art, streamUrl = "${account.serverUrl}/tracks/$id/stream")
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
