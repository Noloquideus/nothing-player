package dev.noloquideus.nothingplayer.radio

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class RadioStation(
    @SerialName("stationuuid") val stationUuid: String,
    val source: RadioSource = RadioSource.RADIO_BROWSER,
    val name: String,
    @SerialName("url_resolved") val streamUrl: String? = null,
    val favicon: String? = null,
    val country: String? = null,
    @SerialName("countrycode") val countryCode: String? = null,
    val tags: String? = null,
    val codec: String? = null,
    val bitrate: Int? = null,
    @SerialName("clickcount") val clickCount: Int? = null,
    @SerialName("frequency") val frequency: JsonElement? = null,
) {
    val cleanName: String get() = name.trim().ifBlank { "Unknown station" }
    val cleanTags: List<String>
        get() = tags.orEmpty().split(',').map(String::trim).filter(String::isNotBlank).take(4)
    val frequencyLabel: String?
        get() = (frequency as? JsonPrimitive)?.content?.trim()?.takeIf(String::isNotBlank)
    val isCustom: Boolean get() = stationUuid.startsWith("custom:")

    fun normalized(): RadioStation? {
        if (stationUuid.isBlank() || name.isBlank()) return null
        return copy(
            stationUuid = stationUuid.trim(),
            source = source,
            name = cleanName.take(400),
            streamUrl = streamUrl?.trim()?.takeIf(String::isNotBlank),
            favicon = favicon?.trim()?.takeIf(String::isNotBlank),
            country = country?.trim()?.takeIf(String::isNotBlank),
            countryCode = countryCode?.trim()?.takeIf(String::isNotBlank),
            tags = tags?.trim()?.takeIf(String::isNotBlank),
            codec = codec?.trim()?.takeIf(String::isNotBlank),
            bitrate = bitrate?.coerceIn(0, 1000),
            clickCount = clickCount?.coerceAtLeast(0),
        )
    }

    companion object {
        fun custom(name: String, url: String, country: String?, frequency: String?): RadioStation = RadioStation(
            stationUuid = "custom:${url.trim().hashCode()}",
            source = RadioSource.CUSTOM,
            name = name.trim().ifBlank { url.substringAfter("//").substringBefore('/').ifBlank { "Custom station" } },
            streamUrl = url.trim(),
            country = country?.trim()?.takeIf(String::isNotBlank),
            frequency = frequency?.trim()?.takeIf(String::isNotBlank)?.let(::JsonPrimitive),
        )
    }
}
