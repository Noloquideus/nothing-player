package dev.noloquideus.nothingplayer.glyph

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.glyphDataStore by preferencesDataStore("glyph_settings")

class GlyphSettingsRepository(private val context: Context) {
    val settings: Flow<GlyphSettings> = context.glyphDataStore.data.map { preferences ->
        GlyphSettings(
            mode = preferences[MODE]?.let { runCatching { GlyphMode.valueOf(it) }.getOrNull() } ?: GlyphMode.BEAT,
            intensity = (preferences[INTENSITY] ?: 0.75f).coerceIn(0f, 1f),
            enabled = preferences[ENABLED] ?: true,
        )
    }

    suspend fun setMode(mode: GlyphMode) = context.glyphDataStore.edit { it[MODE] = mode.name }
    suspend fun setIntensity(value: Float) = context.glyphDataStore.edit { it[INTENSITY] = value.coerceIn(0f, 1f) }
    suspend fun setEnabled(value: Boolean) = context.glyphDataStore.edit { it[ENABLED] = value }

    private companion object {
        val MODE = stringPreferencesKey("mode")
        val INTENSITY = floatPreferencesKey("intensity")
        val ENABLED = booleanPreferencesKey("enabled")
    }
}
