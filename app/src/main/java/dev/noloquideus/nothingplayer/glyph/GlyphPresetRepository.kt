package dev.noloquideus.nothingplayer.glyph

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.glyphPresetDataStore by preferencesDataStore("glyph_presets")

class GlyphPresetRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val presets: Flow<List<CustomGlyphPreset>> = context.glyphPresetDataStore.data.map { preferences ->
        decode(preferences[PRESETS])
    }

    suspend fun upsert(preset: CustomGlyphPreset) {
        val normalized = preset.normalized() ?: return
        context.glyphPresetDataStore.edit { preferences ->
            val next = decode(preferences[PRESETS]).filterNot { it.id == normalized.id } + normalized
            preferences[PRESETS] = json.encodeToString(next)
        }
    }

    suspend fun delete(id: String) {
        context.glyphPresetDataStore.edit { preferences ->
            val next = decode(preferences[PRESETS]).filterNot { it.id == id }
            if (next.isEmpty()) preferences.remove(PRESETS) else preferences[PRESETS] = json.encodeToString(next)
        }
    }

    fun createId(): String = UUID.randomUUID().toString()

    private fun decode(raw: String?): List<CustomGlyphPreset> = raw
        ?.let { value -> runCatching { json.decodeFromString<List<CustomGlyphPreset>>(value) }.getOrNull() }
        ?.mapNotNull(CustomGlyphPreset::normalized)
        .orEmpty()

    private companion object {
        val PRESETS = stringPreferencesKey("presets_json")
    }
}
