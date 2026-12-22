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

enum class ProgressSegmentStyle { FULL, DOT, SQUARE }
enum class ProgressBarStyle { EQUALIZER, WAVEFORM, RADIAL, LINE, RECTANGLE }
enum class ProgressReactionMode { OFF, PLAYED, ALL }

const val DEFAULT_PROGRESS_COLOR = 0xFFFF101B.toInt()
const val PROGRESS_THEME_ACCENT = 0

internal fun progressIntensity(value: Float): Float = if (value.isFinite()) value.coerceIn(.5f, 2f) else 1f
internal fun parseProgressColor(hex: String): Int? {
    val digits = hex.trim().removePrefix("#")
    return if (digits.length == 6 && digits.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) digits.toIntOrNull(16)?.or(0xFF000000.toInt()) else null
}

data class ProgressBarSettings(
    val useGlobal: Boolean = true,
    val segmentStyle: ProgressSegmentStyle = ProgressSegmentStyle.DOT,
    val barStyle: ProgressBarStyle = ProgressBarStyle.WAVEFORM,
    val intensity: Float = 1f,
    val colorArgb: Int = DEFAULT_PROGRESS_COLOR,
    val reactionMode: ProgressReactionMode = ProgressReactionMode.PLAYED,
)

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
