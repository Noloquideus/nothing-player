package dev.noloquideus.nothingplayer.glyph

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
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

    /** Versioned JSON payload for backup/restore and future sharing UI. */
    suspend fun exportJson(): String = json.encodeToString(PresetBackup(1, presets.first()))

    suspend fun importJson(raw: String): Int {
        val incoming = runCatching { json.decodeFromString<PresetBackup>(raw).presets.mapNotNull(CustomGlyphPreset::normalized) }
            .getOrElse { return 0 }
        if (incoming.isEmpty()) return 0
        context.glyphPresetDataStore.edit { preferences ->
            val merged = (decode(preferences[PRESETS]) + incoming).distinctBy { it.id }
            preferences[PRESETS] = json.encodeToString(merged)
        }
        return incoming.size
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

@kotlinx.serialization.Serializable
private data class PresetBackup(val version: Int, val presets: List<CustomGlyphPreset>)
