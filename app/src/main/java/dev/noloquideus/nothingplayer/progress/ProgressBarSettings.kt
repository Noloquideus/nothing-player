package dev.noloquideus.nothingplayer.progress

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ProgressSegmentStyle { FULL, DOT, SQUARE }
enum class ProgressBarStyle { EQUALIZER, WAVEFORM, RADIAL, LINE, RECTANGLE }

data class ProgressBarSettings(
    val useGlobal: Boolean = true,
    val segmentStyle: ProgressSegmentStyle = ProgressSegmentStyle.DOT,
    val barStyle: ProgressBarStyle = ProgressBarStyle.WAVEFORM,
)

private val Context.progressDataStore by preferencesDataStore("progress_bar_settings")

class ProgressBarSettingsRepository(private val context: Context) {
    val settings: Flow<ProgressBarSettings> = context.progressDataStore.data.map { p ->
        ProgressBarSettings(
            useGlobal = p[USE_GLOBAL] ?: true,
            segmentStyle = p[SEGMENTS]?.let { runCatching { ProgressSegmentStyle.valueOf(it) }.getOrNull() } ?: ProgressSegmentStyle.DOT,
            barStyle = p[STYLE]?.let { runCatching { ProgressBarStyle.valueOf(it) }.getOrNull() } ?: ProgressBarStyle.WAVEFORM,
        )
    }

    suspend fun setUseGlobal(value: Boolean) = context.progressDataStore.edit { it[USE_GLOBAL] = value }
    suspend fun setSegmentStyle(value: ProgressSegmentStyle) = context.progressDataStore.edit { it[SEGMENTS] = value.name }
    suspend fun setBarStyle(value: ProgressBarStyle) = context.progressDataStore.edit { it[STYLE] = value.name }
    suspend fun reset() = context.progressDataStore.edit { preferences ->
        preferences[USE_GLOBAL] = true
        preferences[SEGMENTS] = ProgressSegmentStyle.DOT.name
        preferences[STYLE] = ProgressBarStyle.WAVEFORM.name
    }

    private companion object {
        val USE_GLOBAL = booleanPreferencesKey("use_global")
        val SEGMENTS = stringPreferencesKey("segments")
        val STYLE = stringPreferencesKey("style")
    }
}
