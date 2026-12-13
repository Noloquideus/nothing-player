package dev.noloquideus.nothingplayer.radio

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import dev.noloquideus.nothingplayer.network.SharedHttpClient

class RadioBrowserRepository(
    private val client: OkHttpClient = SharedHttpClient.metadata,
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    suspend fun featured(limit: Int = DEFAULT_LIMIT): Result<List<RadioStation>> =
        getStations("/json/stations/topclick/${limit.coerceIn(1, MAX_LIMIT)}?hidebroken=true")

    suspend fun search(
        name: String = "",
        country: String? = null,
        tag: String? = null,
        limit: Int = MAX_LIMIT,
    ): Result<List<RadioStation>> {
        val url = API_PATH.toHttpUrl().newBuilder().addPathSegments("json/stations/search")
            .addQueryParameter("hidebroken", "true")
            .addQueryParameter("order", "clickcount")
            .addQueryParameter("reverse", "true")
            .addQueryParameter("limit", limit.coerceIn(1, MAX_LIMIT).toString())
            .apply {
                name.trim().takeIf(String::isNotBlank)?.let { addQueryParameter("name", it) }
                country?.trim()?.takeIf(String::isNotBlank)?.let { addQueryParameter("country", it) }
                tag?.trim()?.takeIf(String::isNotBlank)?.let { addQueryParameter("tag", it) }
            }
            .build()
            .toString()
        return getStations(url.removePrefix(API_PATH))
    }

    suspend fun resolveStream(station: RadioStation): Result<String> = withContext(Dispatchers.IO) {
        try {
            val response = request("/json/url/${station.stationUuid}")
            val payload = json.decodeFromString<ResolvedStream>(response)
            payload.url.trim().takeIf(String::isNotBlank)?.let { Result.success(it) }
                ?: station.streamUrl?.trim()?.takeIf(String::isNotBlank)?.let { Result.success(it) }
                ?: Result.failure(IllegalStateException("This station has no playable stream"))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            station.streamUrl?.trim()?.takeIf(String::isNotBlank)?.let { Result.success(it) }
                ?: Result.failure(error)
        }
    }

    private suspend fun getStations(path: String): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        try {
            val payload = request(path)
            val stations = json.decodeFromString<List<RadioStation>>(payload)
                .mapNotNull(RadioStation::normalized)
                .distinctBy { it.stationUuid }
            Result.success(stations)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (firstError: Throwable) {
            try {
                val mirrors = json.decodeFromString<List<ServerMirror>>(request("/json/servers"))
                    .mapNotNull { it.name?.trim()?.takeIf(String::isNotBlank) }
                    .distinct()
                    .take(3)
                for (mirror in mirrors) {
                    runCatching {
                        val payload = request(path, mirror)
                        return@withContext Result.success(
                            json.decodeFromString<List<RadioStation>>(payload)
                                .mapNotNull(RadioStation::normalized)
                                .distinctBy { it.stationUuid },
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // Return the original API failure below.
            }
            Result.failure(firstError)
        }
    }

    private fun request(path: String, host: String = API_HOST): String {
        val url = if (path.startsWith("http")) path else "https://$host${if (path.startsWith('/')) path else "/$path"}"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "NothingPlayer/Radio")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Radio Browser returned HTTP ${response.code}")
            return response.body?.string().orEmpty().takeIf(String::isNotBlank)
                ?: error("Radio Browser returned an empty response")
        }
    }

    @Serializable
    private data class ServerMirror(@SerialName("name") val name: String? = null)

    @Serializable
    private data class ResolvedStream(val url: String = "")

    private companion object {
        const val API_HOST = "all.api.radio-browser.info"
        const val API_PATH = "https://$API_HOST/"
        const val DEFAULT_LIMIT = 20
        const val MAX_LIMIT = 50
    }
}
