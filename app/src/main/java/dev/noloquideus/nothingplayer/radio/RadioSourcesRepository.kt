package dev.noloquideus.nothingplayer.radio

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import dev.noloquideus.nothingplayer.network.SharedHttpClient

class RadioSourcesRepository(
    private val radioBrowser: RadioBrowserRepository,
    private val client: OkHttpClient = SharedHttpClient.metadata,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    suspend fun featured(source: RadioSource, limit: Int = DEFAULT_LIMIT): Result<List<RadioStation>> = when (source) {
        RadioSource.ALL -> featuredAll(limit)
        RadioSource.RADIO_BROWSER -> radioBrowser.featured(limit).map { it.map { station -> station.copy(source = source) } }
        RadioSource.ONLINE_RADIOS -> requestOnline(query = "", country = null, genre = null, limit = limit)
        RadioSource.SOMAFM -> Result.success(somaStations().take(limit))
        RadioSource.RADIO_PARADISE -> Result.success(paradiseStations().take(limit))
        RadioSource.CUSTOM -> Result.success(emptyList())
    }

    suspend fun search(
        source: RadioSource,
        query: String,
        country: String? = null,
        genre: String? = null,
        limit: Int = DEFAULT_LIMIT,
    ): Result<List<RadioStation>> = when (source) {
        RadioSource.ALL -> searchAll(query, country, genre, limit)
        RadioSource.RADIO_BROWSER -> radioBrowser.search(query, country, genre, limit).map { it.map { station -> station.copy(source = source) } }
        RadioSource.ONLINE_RADIOS -> requestOnline(query, country, genre, limit)
        RadioSource.SOMAFM -> filterStatic(somaStations(), query, country, genre, limit)
        RadioSource.RADIO_PARADISE -> filterStatic(paradiseStations(), query, country, genre, limit)
        RadioSource.CUSTOM -> Result.success(emptyList())
    }

    suspend fun featuredAll(limit: Int = DEFAULT_LIMIT): Result<List<RadioStation>> = aggregate(limit) { source ->
        featured(source, limit)
    }

    suspend fun searchAll(
        query: String,
        country: String? = null,
        genre: String? = null,
        limit: Int = DEFAULT_LIMIT,
    ): Result<List<RadioStation>> = aggregate(limit) { source ->
        search(source, query, country, genre, limit)
    }

    suspend fun variants(station: RadioStation): Result<List<RadioStation>> = when (station.source) {
        RadioSource.ALL -> Result.failure(IllegalArgumentException("Aggregate source stations must keep their provider source"))
        RadioSource.RADIO_BROWSER -> radioBrowser.search(name = station.cleanName, limit = 20).map { it.map { value -> value.copy(source = station.source) } }
        RadioSource.ONLINE_RADIOS -> requestOnline(query = station.cleanName, country = null, genre = null, limit = 20)
        RadioSource.SOMAFM -> Result.success(somaVariants(station))
        RadioSource.RADIO_PARADISE -> Result.success(paradiseVariants(station))
        RadioSource.CUSTOM -> Result.success(listOf(station))
    }

    suspend fun resolveStream(station: RadioStation): Result<String> = when (station.source) {
        RadioSource.ALL -> Result.failure(IllegalArgumentException("Aggregate source stations must keep their provider source"))
        RadioSource.RADIO_BROWSER -> radioBrowser.resolveStream(station)
        else -> station.streamUrl?.takeIf(String::isNotBlank)?.let(Result.Companion::success)
            ?: Result.failure(IllegalStateException("This station has no playable stream"))
    }

    private suspend fun aggregate(
        limit: Int,
        request: suspend (RadioSource) -> Result<List<RadioStation>>,
    ): Result<List<RadioStation>> = coroutineScope {
        val results = PROVIDER_SOURCES.map { source ->
            async {
                try {
                    request(source)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    Result.failure(error)
                }
            }
        }.awaitAll()

        val successful = results.mapNotNull { it.getOrNull() }
        if (successful.isEmpty()) {
            return@coroutineScope Result.failure(
                results.firstNotNullOfOrNull { it.exceptionOrNull() }
                    ?: IllegalStateException("No radio sources are available"),
            )
        }

        val streamKeys = HashSet<String>()
        val identityKeys = HashSet<String>()
        val merged = buildList {
            val maxProviderResults = successful.maxOfOrNull(List<RadioStation>::size) ?: 0
            for (index in 0 until maxProviderResults) {
                successful.forEach { providerStations ->
                    providerStations.getOrNull(index)?.let { station ->
                val streamKey = station.streamUrl
                    ?.trim()
                    ?.lowercase()
                    ?.removeSuffix("/")
                    ?.takeIf(String::isNotBlank)
                val identityKey = listOf(
                    station.cleanName.trim().lowercase(),
                    station.country.orEmpty().trim().lowercase(),
                ).joinToString("|")
                if ((streamKey == null || streamKeys.add(streamKey)) && identityKeys.add(identityKey)) {
                    add(station)
                }
                    }
                }
            }
        }
        Result.success(merged.take(limit.coerceIn(1, MAX_LIMIT)))
    }

    private suspend fun requestOnline(query: String, country: String?, genre: String?, limit: Int): Result<List<RadioStation>> = withContext(Dispatchers.IO) {
        try {
            val url = ONLINE_API.toHttpUrl().newBuilder()
                .addPathSegments("api/v1/stations")
                .addQueryParameter("limit", limit.coerceIn(1, MAX_LIMIT).toString())
                .apply {
                    query.trim().takeIf(String::isNotBlank)?.let { addQueryParameter("q", it) }
                    countryCode(country)?.let { addQueryParameter("country", it) }
                    onlineGenre(genre)?.let { addQueryParameter("genre", it) }
                }
                .build()
            val payload = request(url.toString())
            val response = json.decodeFromString<OnlineStationsResponse>(payload)
            Result.success(response.stations.mapNotNull { it.toStation()?.normalized() })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            Result.failure(error)
        }
    }

    private fun filterStatic(
        stations: List<RadioStation>,
        query: String,
        country: String?,
        genre: String?,
        limit: Int,
    ): Result<List<RadioStation>> {
        val result = stations.filter { station ->
            val text = listOf(station.cleanName, station.country.orEmpty(), station.tags.orEmpty()).joinToString(" ")
            query.isBlank() || text.contains(query.trim(), ignoreCase = true)
        }.filter { station ->
            country.isNullOrBlank() || station.country.orEmpty().contains(country, ignoreCase = true)
        }.filter { station ->
            genre.isNullOrBlank() || station.tags.orEmpty().contains(genre, ignoreCase = true)
        }.take(limit.coerceIn(1, MAX_LIMIT))
        return Result.success(result)
    }

    private fun somaVariants(station: RadioStation): List<RadioStation> {
        val preset = SOMA_PRESETS.firstOrNull { station.stationUuid.startsWith("somafm:${it.slug}") } ?: return listOf(station)
        return listOf(
            station.copy(stationUuid = "somafm:${preset.slug}:128-mp3", streamUrl = "https://ice5.somafm.com/${preset.slug}-128-mp3", codec = "MP3", bitrate = 128),
            station.copy(stationUuid = "somafm:${preset.slug}:128-aac", streamUrl = "https://ice5.somafm.com/${preset.slug}-128-aac", codec = "AAC", bitrate = 128),
            station.copy(stationUuid = "somafm:${preset.slug}:64-aac", streamUrl = "https://ice5.somafm.com/${preset.slug}-64-aac", codec = "AAC", bitrate = 64),
        )
    }

    private fun paradiseVariants(station: RadioStation): List<RadioStation> = listOf(
        station.copy(stationUuid = "radio-paradise:main:aac-320", streamUrl = "https://stream.radioparadise.com/aac-320", codec = "AAC", bitrate = 320),
        station.copy(stationUuid = "radio-paradise:main:mp3-192", streamUrl = "https://stream.radioparadise.com/mp3-192", codec = "MP3", bitrate = 192),
        station.copy(stationUuid = "radio-paradise:main:aac-128", streamUrl = "https://stream.radioparadise.com/aac-128", codec = "AAC", bitrate = 128),
        station.copy(stationUuid = "radio-paradise:main:mp3-128", streamUrl = "https://stream.radioparadise.com/mp3-128", codec = "MP3", bitrate = 128),
        station.copy(stationUuid = "radio-paradise:main:aac-64", streamUrl = "https://stream.radioparadise.com/aac-64", codec = "AAC", bitrate = 64),
    )

    private fun somaStations(): List<RadioStation> = SOMA_PRESETS.map { preset ->
        RadioStation(
            stationUuid = "somafm:${preset.slug}:128-mp3",
            source = RadioSource.SOMAFM,
            name = preset.name,
            streamUrl = "https://ice.somafm.com/${preset.slug}",
            country = "United States",
            tags = preset.genre,
            codec = "MP3",
            bitrate = 128,
        )
    }

    private fun paradiseStations(): List<RadioStation> = listOf(
        RadioStation("radio-paradise:main:aac-128", RadioSource.RADIO_PARADISE, "Radio Paradise · Main Mix", "https://stream.radioparadise.com/aac-128", country = "United States", tags = "Eclectic, Commercial-free", codec = "AAC", bitrate = 128),
    )

    private fun request(url: String): String {
        val request = Request.Builder().url(url).header("User-Agent", "NothingPlayer/Radio").get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Radio source returned HTTP ${response.code}")
            return response.body?.string().orEmpty().takeIf(String::isNotBlank) ?: error("Radio source returned an empty response")
        }
    }

    private fun OnlineStation.toStation(): RadioStation? = streamUrl?.trim()?.takeIf(String::isNotBlank)?.let { url ->
        RadioStation(
            stationUuid = "online:${id ?: url.hashCode()}",
            source = RadioSource.ONLINE_RADIOS,
            name = name,
            streamUrl = url,
            favicon = logoUrl,
            country = country,
            tags = tags.joinToString(", "),
            codec = contentType?.substringAfter("audio/", "")?.uppercase()?.takeIf(String::isNotBlank),
        )
    }

    private fun countryCode(country: String?): String? = when (country?.trim()?.lowercase()) {
        "russia" -> "ru"
        "united kingdom", "uk" -> "gb"
        "united states", "usa", "us" -> "us"
        "germany" -> "de"
        "france" -> "fr"
        "japan" -> "jp"
        else -> country?.trim()?.takeIf { it.length == 2 }?.lowercase()
    }

    private fun onlineGenre(genre: String?): String? = when (genre?.trim()?.lowercase()) {
        "electronic" -> "dance-electro"
        "rock" -> "rock"
        "pop" -> "pop"
        "jazz" -> "jazz-blues"
        "classical" -> "classical"
        "lo-fi", "lofi", "ambient", "phonk" -> null
        else -> genre?.trim()?.takeIf(String::isNotBlank)
    }

    @Serializable
    private data class OnlineStationsResponse(val stations: List<OnlineStation> = emptyList())

    @Serializable
    private data class OnlineStation(
        val id: Int? = null,
        val name: String = "",
        @SerialName("stream_url") val streamUrl: String? = null,
        @SerialName("logo_url") val logoUrl: String? = null,
        val country: String? = null,
        val tags: List<String> = emptyList(),
        @SerialName("content_type") val contentType: String? = null,
    )

    private data class SomaPreset(val slug: String, val name: String, val genre: String)

    private companion object {
        const val ONLINE_API = "https://www.onlineradios.app/"
        const val DEFAULT_LIMIT = 20
        const val MAX_LIMIT = 50
        val PROVIDER_SOURCES = listOf(
            RadioSource.RADIO_BROWSER,
            RadioSource.ONLINE_RADIOS,
            RadioSource.SOMAFM,
            RadioSource.RADIO_PARADISE,
        )
        val SOMA_PRESETS = listOf(
            SomaPreset("groovesalad", "SomaFM · Groove Salad", "Ambient, Downtempo"),
            SomaPreset("dronezone", "SomaFM · Drone Zone", "Ambient, Experimental"),
            SomaPreset("indiepop", "SomaFM · Indie Pop Rocks!", "Indie, Pop"),
            SomaPreset("deepspaceone", "SomaFM · Deep Space One", "Ambient, Space"),
            SomaPreset("spacestation", "SomaFM · Space Station Soma", "Electronic, Ambient"),
            SomaPreset("secretagent", "SomaFM · Secret Agent", "Soundtrack, Lounge"),
            SomaPreset("u80s", "SomaFM · Underground 80s", "Synthpop, New Wave"),
            SomaPreset("defcon", "SomaFM · DEF CON Radio", "Electronic, Techno"),
            SomaPreset("beatblender", "SomaFM · Beat Blender", "House, Downtempo"),
            SomaPreset("sonicuniverse", "SomaFM · Sonic Universe", "Jazz, Avant-garde"),
        )
    }
}
