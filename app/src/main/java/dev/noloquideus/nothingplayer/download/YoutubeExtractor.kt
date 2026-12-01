package dev.noloquideus.nothingplayer.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

class YoutubeExtractor(
    private val client: OkHttpClient = defaultClient(),
) {
    suspend fun extract(videoId: YoutubeVideoId): ExtractedAudio = withContext(Dispatchers.IO) {
        try {
            val bootstrap = fetchBootstrap(videoId)
            val response = fetchPlayer(videoId, bootstrap)
            parsePlayer(videoId, response)
        } catch (failure: DownloadFailure) {
            throw failure
        } catch (error: IOException) {
            coroutineContext.ensureActive()
            throw DownloadFailure.Network(error)
        } catch (error: Exception) {
            throw DownloadFailure.ChangedResponse()
        }
    }

    private suspend fun fetchBootstrap(videoId: YoutubeVideoId): Bootstrap {
        val request = Request.Builder()
            .url(YoutubeUrl.canonical(videoId))
            .header("User-Agent", WEB_USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.8")
            .build()
        val html = executeBounded(request, MAX_WATCH_BYTES)
        val apiKey = Regex("\\\"INNERTUBE_API_KEY\\\":\\\"([^\\\"]+)\\\"")
            .find(html)?.groupValues?.get(1) ?: throw DownloadFailure.ChangedResponse()
        if (!apiKey.matches(Regex("^[A-Za-z0-9_-]{20,80}$"))) throw DownloadFailure.UnsafeResponse()
        return Bootstrap(apiKey)
    }

    private suspend fun fetchPlayer(videoId: YoutubeVideoId, bootstrap: Bootstrap): String {
        val body = buildJsonObject {
            put("context", buildJsonObject {
                put("client", buildJsonObject {
                    put("clientName", "ANDROID")
                    put("clientVersion", ANDROID_CLIENT_VERSION)
                    put("androidSdkVersion", 36)
                    put("hl", "en")
                    put("gl", "US")
                })
            })
            put("videoId", videoId.value)
            put("contentCheckOk", false)
            put("racyCheckOk", false)
        }.toString()
        val endpoint = "https://www.youtube.com/youtubei/v1/player?key=${bootstrap.apiKey}"
        val request = Request.Builder()
            .url(endpoint)
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .header("User-Agent", ANDROID_USER_AGENT)
            .header("X-YouTube-Client-Name", "3")
            .header("X-YouTube-Client-Version", ANDROID_CLIENT_VERSION)
            .build()
        return executeBounded(request, MAX_PLAYER_BYTES)
    }

    private fun parsePlayer(videoId: YoutubeVideoId, raw: String): ExtractedAudio {
        val root = JSON.parseToJsonElement(raw).jsonObject
        val status = root.objectOrNull("playabilityStatus")
        val state = status?.string("status") ?: throw DownloadFailure.ChangedResponse()
        if (state != "OK") {
            val reason = status.string("reason")
            when {
                state == "LOGIN_REQUIRED" || reason.contains("age", true) -> throw DownloadFailure.Restricted()
                else -> throw DownloadFailure.Unavailable(reason.ifBlank { "Video is unavailable" }.take(180))
            }
        }
        val details = root.objectOrNull("videoDetails") ?: throw DownloadFailure.ChangedResponse()
        if (details.boolean("isLiveContent")) throw DownloadFailure.Live()
        val formats = root.objectOrNull("streamingData")
            ?.arrayOrNull("adaptiveFormats")
            ?.mapNotNull { it as? JsonObject }
            ?.filter { it.string("mimeType").startsWith("audio/") }
            ?.filter { it.string("mimeType").startsWith("audio/webm") || it.string("mimeType").startsWith("audio/mp4") }
            .orEmpty()
        val selected = formats.mapNotNull { format ->
            val url = format.string("url").toHttpUrlOrNull() ?: return@mapNotNull null
            if (!isSafeMediaUrl(url)) return@mapNotNull null
            format to url
        }.maxByOrNull { (format, _) -> format.long("bitrate") }
            ?: if (formats.isNotEmpty()) throw DownloadFailure.Verification() else throw DownloadFailure.ChangedResponse()
        val format = selected.first
        val streamUrl = selected.second
        val declaredLength = format.string("contentLength").toLongOrNull()
        if (declaredLength != null && declaredLength !in 1..MAX_AUDIO_BYTES) throw DownloadFailure.Storage()
        val thumbnail = details.objectOrNull("thumbnail")?.arrayOrNull("thumbnails")
            ?.mapNotNull { (it as? JsonObject)?.string("url")?.toHttpUrlOrNull() }
            ?.lastOrNull(::isSafeThumbnail)
        return ExtractedAudio(
            videoId = videoId,
            title = details.string("title").ifBlank { "YouTube audio" }.take(300),
            artist = details.string("author").ifBlank { "Unknown artist" }.take(200),
            durationMs = details.string("lengthSeconds").toLongOrNull()?.times(1000L) ?: 0L,
            thumbnailUrl = thumbnail,
            streamUrl = streamUrl,
            mimeType = format.string("mimeType").substringBefore(';'),
            bitrate = format.long("bitrate"),
            contentLength = declaredLength,
            requestHeaders = mapOf("User-Agent" to ANDROID_USER_AGENT, "Referer" to "https://www.youtube.com/"),
        )
    }

    private suspend fun executeBounded(request: Request, maxBytes: Long): String {
        val call = client.newCall(request)
        val job = coroutineContext.job
        val cancellation = job.invokeOnCompletion { if (job.isCancelled) call.cancel() }
        try {
            call.execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 403) throw DownloadFailure.Verification()
                throw DownloadFailure.Network(IOException("HTTP ${response.code} from ${response.request.url.host}"))
            }
            val finalUrl = response.request.url
            if (finalUrl.scheme != "https" || !isYoutubeHost(finalUrl.host)) throw DownloadFailure.UnsafeResponse()
            val body = response.body ?: throw DownloadFailure.Network()
            if (body.contentLength() > maxBytes) throw DownloadFailure.UnsafeResponse()
            val source = body.source()
            if (source.request(maxBytes + 1)) throw DownloadFailure.UnsafeResponse()
            return source.readByteString().utf8()
            }
        } finally {
            cancellation.dispose()
        }
    }

    private fun validateMediaUrl(url: HttpUrl) {
        if (!isSafeMediaUrl(url)) {
            throw DownloadFailure.UnsafeResponse()
        }
    }

    private fun isSafeMediaUrl(url: HttpUrl) = url.scheme == "https" && url.host.endsWith(".googlevideo.com")

    private fun isSafeThumbnail(url: HttpUrl) = url.scheme == "https" &&
        (url.host == "i.ytimg.com" || url.host.endsWith(".ytimg.com") || url.host.endsWith(".ggpht.com"))

    private fun isYoutubeHost(host: String) = host == "youtube.com" || host.endsWith(".youtube.com")

    private data class Bootstrap(val apiKey: String)

    private companion object {
        val JSON = Json { ignoreUnknownKeys = true; isLenient = false }
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val WEB_USER_AGENT = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/131.0.0.0 Safari/537.36"
        const val ANDROID_CLIENT_VERSION = "20.10.38"
        const val ANDROID_USER_AGENT = "com.google.android.youtube/$ANDROID_CLIENT_VERSION (Linux; U; Android 11) gzip"
        const val MAX_WATCH_BYTES = 4L * 1024 * 1024
        const val MAX_PLAYER_BYTES = 4L * 1024 * 1024
        const val MAX_AUDIO_BYTES = 1024L * 1024 * 1024

        fun defaultClient() = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(45, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()
    }
}

private fun JsonObject.objectOrNull(name: String) = this[name] as? JsonObject
private fun JsonObject.arrayOrNull(name: String) = this[name] as? JsonArray
private fun JsonObject.string(name: String) = (this[name] as? JsonPrimitive)?.contentOrNull.orEmpty()
private fun JsonObject.long(name: String) = (this[name] as? JsonPrimitive)?.longOrNull ?: 0L
private fun JsonObject.boolean(name: String) = string(name).toBooleanStrictOrNull() ?: false
