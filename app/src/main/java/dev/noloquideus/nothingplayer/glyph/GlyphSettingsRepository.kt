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
            customPresetId = preferences[CUSTOM_PRESET_ID],
            intensity = (preferences[INTENSITY] ?: 0.75f).coerceIn(0f, 1f),
            batterySaver = preferences[BATTERY_SAVER] ?: true,
            nightMode = preferences[NIGHT_MODE] ?: true,
            nightIntensity = (preferences[NIGHT_INTENSITY] ?: 0.35f).coerceIn(0.05f, 1f),
            phoneProfile = GlyphPhoneIdentity.selected(preferences[PHONE_PROFILE], GlyphPhoneDetection.profile),
            autoPhoneProfile = GlyphPhoneIdentity.isAutomatic(preferences[PHONE_PROFILE]),
        )
    }

    suspend fun setMode(mode: GlyphMode) = context.glyphDataStore.edit { it[MODE] = mode.name }
    suspend fun setCustomPresetId(id: String?) = context.glyphDataStore.edit {
        if (id == null) it.remove(CUSTOM_PRESET_ID) else it[CUSTOM_PRESET_ID] = id
    }
    suspend fun setIntensity(value: Float) = context.glyphDataStore.edit { it[INTENSITY] = value.coerceIn(0f, 1f) }
    suspend fun setBatterySaver(value: Boolean) = context.glyphDataStore.edit { it[BATTERY_SAVER] = value }
    suspend fun setNightMode(value: Boolean) = context.glyphDataStore.edit { it[NIGHT_MODE] = value }
    suspend fun setNightIntensity(value: Float) = context.glyphDataStore.edit { it[NIGHT_INTENSITY] = value.coerceIn(0.05f, 1f) }
    suspend fun setPhoneProfile(profile: GlyphPhoneProfile?) = context.glyphDataStore.edit {
        val detected = GlyphPhoneDetection.profile
        val previous = GlyphPhoneIdentity.selected(it[PHONE_PROFILE], detected)
        if (profile == null) it.remove(PHONE_PROFILE) else it[PHONE_PROFILE] = profile.name
        if (previous != GlyphPhoneIdentity.selected(it[PHONE_PROFILE], detected)) it.remove(CUSTOM_PRESET_ID)
    }

    private companion object {
        val MODE = stringPreferencesKey("mode")
        val CUSTOM_PRESET_ID = stringPreferencesKey("custom_preset_id")
        val INTENSITY = floatPreferencesKey("intensity")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver")
        val NIGHT_MODE = booleanPreferencesKey("night_mode")
        val NIGHT_INTENSITY = floatPreferencesKey("night_intensity")
        val PHONE_PROFILE = stringPreferencesKey("phone_profile")
    }
}
