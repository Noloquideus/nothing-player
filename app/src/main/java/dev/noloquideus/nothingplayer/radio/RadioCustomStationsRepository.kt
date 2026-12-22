package dev.noloquideus.nothingplayer.radio

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

// Old store name and key are retained so previously added custom URLs survive upgrades.
// Non-custom legacy entries are not shown or changed.
private val Context.radioCustomStationsStore by preferencesDataStore(name = "radio_favorites")

class RadioCustomStationsRepository(context: Context) {
    private val store = context.applicationContext.radioCustomStationsStore
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    val customStations: Flow<List<RadioStation>> = store.data.map { preferences ->
        decode(preferences[KEY_STATIONS].orEmpty()).filter(RadioStation::isCustom)
    }

    suspend fun save(station: RadioStation) {
        val normalized = station.normalized()?.takeIf(RadioStation::isCustom) ?: return
        store.edit { preferences ->
            val current = decode(preferences[KEY_STATIONS].orEmpty()).toMutableList()
            val index = current.indexOfFirst { it.stationUuid == normalized.stationUuid }
            if (index >= 0) current[index] = normalized else current.add(0, normalized)
            preferences[KEY_STATIONS] = json.encodeToString(current)
        }
    }

    suspend fun remove(station: RadioStation) {
        if (!station.isCustom) return
        store.edit { preferences ->
            val remaining = decode(preferences[KEY_STATIONS].orEmpty()).filterNot { it.isCustom && it.stationUuid == station.stationUuid }
            preferences[KEY_STATIONS] = json.encodeToString(remaining)
        }
    }

    private fun decode(encoded: String): List<RadioStation> =
        runCatching { json.decodeFromString<List<RadioStation>>(encoded) }
            .getOrDefault(emptyList()).mapNotNull(RadioStation::normalized).distinctBy { it.stationUuid }

    private companion object {
        val KEY_STATIONS = stringPreferencesKey("stations")
    }
}
