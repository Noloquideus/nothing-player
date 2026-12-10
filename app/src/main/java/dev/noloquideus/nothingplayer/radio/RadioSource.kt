package dev.noloquideus.nothingplayer.radio

import kotlinx.serialization.Serializable

@Serializable
enum class RadioSource(
    val title: String,
    val attributionUrl: String? = null,
) {
    ALL("All sources"),
    RADIO_BROWSER("Radio Browser", "https://www.radio-browser.info/"),
    ONLINE_RADIOS("Online Radios", "https://www.onlineradios.app/radio-api"),
    SOMAFM("SomaFM", "https://somafm.com/"),
    RADIO_PARADISE("Radio Paradise", "https://radioparadise.com/"),
    CUSTOM("Custom station"),
}
