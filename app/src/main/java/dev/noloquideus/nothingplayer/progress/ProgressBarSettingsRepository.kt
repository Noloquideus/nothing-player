package dev.noloquideus.nothingplayer.progress

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.progressDataStore by preferencesDataStore("progress_bar_settings")

class ProgressBarSettingsRepository(private val context: Context) {
    val settings: Flow<ProgressBarSettings> = context.progressDataStore.data.map { p ->
        ProgressBarSettings(
            useGlobal = p[USE_GLOBAL] ?: true,
            segmentStyle = p[SEGMENTS]?.let { runCatching { ProgressSegmentStyle.valueOf(it) }.getOrNull() } ?: ProgressSegmentStyle.DOT,
            barStyle = p[STYLE]?.let { runCatching { ProgressBarStyle.valueOf(it) }.getOrNull() } ?: ProgressBarStyle.WAVEFORM,
            intensity = progressIntensity(p[INTENSITY] ?: 1f),
            colorArgb = p[COLOR] ?: DEFAULT_PROGRESS_COLOR,
            reactionMode = p[REACTION]?.let { runCatching { ProgressReactionMode.valueOf(it) }.getOrNull() } ?: ProgressReactionMode.PLAYED,
        )
    }

    suspend fun setUseGlobal(value: Boolean) = context.progressDataStore.edit { it[USE_GLOBAL] = value }
    suspend fun setSegmentStyle(value: ProgressSegmentStyle) = context.progressDataStore.edit { it[SEGMENTS] = value.name }
    suspend fun setBarStyle(value: ProgressBarStyle) = context.progressDataStore.edit { it[STYLE] = value.name }
    suspend fun setIntensity(value: Float) = context.progressDataStore.edit { it[INTENSITY] = progressIntensity(value) }
    suspend fun setColor(value: Int) = context.progressDataStore.edit { it[COLOR] = if (value == PROGRESS_THEME_ACCENT) value else value or 0xFF000000.toInt() }
    suspend fun setReactionMode(value: ProgressReactionMode) = context.progressDataStore.edit { it[REACTION] = value.name }
    suspend fun reset() = context.progressDataStore.edit { preferences ->
        preferences[USE_GLOBAL] = true
        preferences[SEGMENTS] = ProgressSegmentStyle.DOT.name
        preferences[STYLE] = ProgressBarStyle.WAVEFORM.name
        preferences.remove(INTENSITY)
        preferences.remove(COLOR)
        preferences.remove(REACTION)
    }

    private companion object {
        val USE_GLOBAL = booleanPreferencesKey("use_global")
        val SEGMENTS = stringPreferencesKey("segments")
        val STYLE = stringPreferencesKey("style")
        val INTENSITY = floatPreferencesKey("progress_intensity")
        val COLOR = intPreferencesKey("progress_color")
        val REACTION = stringPreferencesKey("progress_reaction_mode")
    }
}
