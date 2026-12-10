package dev.noloquideus.nothingplayer.radio

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

private val Context.radioFavoritesDataStore by preferencesDataStore(name = "radio_favorites")

class RadioFavoritesRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()

    val favorites: Flow<List<RadioStation>> = context.radioFavoritesDataStore.data.map { preferences ->
        preferences[KEY_FAVORITES].orEmpty().let { encoded ->
            runCatching { json.decodeFromString<List<RadioStation>>(encoded) }
                .getOrDefault(emptyList())
                .mapNotNull(RadioStation::normalized)
                .distinctBy { it.stationUuid }
        }
    }

    suspend fun isFavorite(uuid: String): Boolean = favorites.first().any { it.stationUuid == uuid }

    suspend fun toggle(station: RadioStation) = mutex.withLock {
        val normalized = station.normalized() ?: return@withLock
        val current = favorites.first().toMutableList()
        val index = current.indexOfFirst { it.stationUuid == normalized.stationUuid }
        if (index >= 0) current.removeAt(index) else current.add(0, normalized)
        context.radioFavoritesDataStore.edit { preferences ->
            preferences[KEY_FAVORITES] = json.encodeToString(current)
        }
    }

    suspend fun save(station: RadioStation) = mutex.withLock {
        val normalized = station.normalized() ?: return@withLock
        val current = favorites.first().toMutableList()
        val index = current.indexOfFirst { it.stationUuid == normalized.stationUuid }
        if (index >= 0) current[index] = normalized else current.add(0, normalized)
        context.radioFavoritesDataStore.edit { preferences ->
            preferences[KEY_FAVORITES] = json.encodeToString(current)
        }
    }

    private companion object {
        val KEY_FAVORITES = stringPreferencesKey("stations")
    }
}
