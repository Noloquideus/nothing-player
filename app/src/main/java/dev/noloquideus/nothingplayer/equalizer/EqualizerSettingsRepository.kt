package dev.noloquideus.nothingplayer.equalizer

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.eqDataStore by preferencesDataStore("equalizer_settings")

class EqualizerSettingsRepository(private val context: Context) {
    val settings: Flow<EqualizerSettings> = context.eqDataStore.data.map { p ->
        EqualizerSettings(
            enabled = p[ENABLED] ?: true,
            parametric = p[PARAMETRIC] ?: false,
            preset = p[PRESET]?.let { runCatching { EqualizerPreset.valueOf(it) }.getOrNull() } ?: EqualizerPreset.FLAT,
            gains = List(10) { i -> (p[GAIN_KEYS[i]] ?: 0f).coerceIn(-1f, 1f) },
            q = List(10) { i -> (p[Q_KEYS[i]] ?: 1f).coerceIn(0.1f, 10f) },
            preampDb = (p[PREAMP] ?: -3f).coerceIn(-12f, 0f),
            limiterEnabled = p[LIMITER] ?: true,
        )
    }

    suspend fun setEnabled(value: Boolean) = context.eqDataStore.edit { it[ENABLED] = value }
    suspend fun setParametric(value: Boolean) = context.eqDataStore.edit { it[PARAMETRIC] = value }
    suspend fun setPreset(preset: EqualizerPreset, gains: List<Float>) = context.eqDataStore.edit {
        it[PRESET] = preset.name
        gains.take(10).forEachIndexed { index, gain -> it[GAIN_KEYS[index]] = gain.coerceIn(-1f, 1f) }
    }
    suspend fun setGain(index: Int, gain: Float) = context.eqDataStore.edit {
        it[PRESET] = EqualizerPreset.CUSTOM.name
        it[GAIN_KEYS[index.coerceIn(0, 9)]] = gain.coerceIn(-1f, 1f)
    }
    suspend fun setQ(index: Int, q: Float) = context.eqDataStore.edit {
        it[Q_KEYS[index.coerceIn(0, 9)]] = q.coerceIn(0.1f, 10f)
    }
    suspend fun setPreamp(value: Float) = context.eqDataStore.edit { it[PREAMP] = value.coerceIn(-12f, 0f) }
    suspend fun setLimiterEnabled(value: Boolean) = context.eqDataStore.edit { it[LIMITER] = value }

    private companion object {
        val ENABLED = booleanPreferencesKey("enabled")
        val PARAMETRIC = booleanPreferencesKey("parametric")
        val PRESET = stringPreferencesKey("preset")
        val GAIN_KEYS = List(10) { floatPreferencesKey("gain_$it") }
        val Q_KEYS = List(10) { floatPreferencesKey("q_$it") }
        val PREAMP = floatPreferencesKey("preamp_db")
        val LIMITER = booleanPreferencesKey("limiter_enabled")
    }
}
