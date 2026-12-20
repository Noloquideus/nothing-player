package dev.noloquideus.nothingplayer.equalizer

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.eqDataStore by preferencesDataStore("equalizer_settings")

class EqualizerSettingsRepository(private val context: Context) {
    val settings: Flow<EqualizerSettings> = context.eqDataStore.data.map { p ->
        // Prefer the typed key when present, but fall back to the legacy flag
        // so installations upgraded from older builds keep their selection.
        val engine = AudioEngineType.fromStorageKey(p[ENGINE])?.takeIf { it.implemented }
            ?: AudioEngineType.fromLegacy(p[ANDROID_AUDIO_FX] ?: false)
        val bandCount = (p[BAND_COUNT] ?: 10).coerceIn(1, MAX_BANDS)
        EqualizerSettings(
            // Versioned keys prevent old builds from silently re-enabling the
            // EQ with the legacy -3 dB preamp after an update.
            enabled = p[ENABLED_V2] ?: false,
            androidAudioFx = engine == AudioEngineType.ANDROID_AUDIO_FX,
            // Nothing DSP owns the in-process effects chain. Keep it enabled
            // for legacy installations as well, otherwise the UI can show
            // Nothing DSP while silently hiding/bypassing all effects.
            parametric = engine == AudioEngineType.NOTHING_DSP,
            preset = p[PRESET]?.let { runCatching { EqualizerPreset.valueOf(it) }.getOrNull() } ?: EqualizerPreset.FLAT,
            gains = List(bandCount) { i -> (p[GAIN_KEYS[i]] ?: 0f).coerceIn(-1f, 1f) },
            frequenciesHz = List(bandCount) { i -> (p[FREQUENCY_KEYS[i]] ?: DEFAULT_FREQUENCIES_HZ.getOrElse(i) { DEFAULT_FREQUENCIES_HZ.last() }).coerceIn(20f, 20_000f) },
            q = List(bandCount) { i -> (p[Q_KEYS[i]] ?: 1f).coerceIn(0.1f, 10f) },
            filterTypes = List(bandCount) { i -> p[FILTER_KEYS[i]]?.let { runCatching { ParametricFilterType.valueOf(it) }.getOrNull() } ?: ParametricFilterType.BELL },
            bandEnabled = List(bandCount) { i -> p[ENABLED_BAND_KEYS[i]] ?: true },
            preampDb = (p[PREAMP_V2] ?: 0f).coerceIn(-12f, 6f),
            bassBoostDb = (p[BASS_BOOST] ?: 0f).coerceIn(0f, 6f),
            loudnessEnabled = p[LOUDNESS_ENABLED] ?: false,
            dynamicBassEnabled = p[DYNAMIC_BASS_ENABLED] ?: false,
            clarityEnabled = p[CLARITY_ENABLED] ?: false,
            compressorEnabled = p[COMPRESSOR_ENABLED] ?: false,
            compressorThresholdDb = (p[COMPRESSOR_THRESHOLD] ?: -18f).coerceIn(-36f, 0f),
            compressorRatio = (p[COMPRESSOR_RATIO] ?: 2f).coerceIn(1f, 6f),
            stereoWidth = (p[STEREO_WIDTH] ?: 1f).coerceIn(0.8f, 1.2f),
            limiterEnabled = p[LIMITER] ?: true,
            selectedEngine = engine,
        )
    }

    suspend fun setEnabled(value: Boolean) = context.eqDataStore.edit { it[ENABLED_V2] = value }
    suspend fun setEngine(value: AudioEngineType) {
        if (!value.implemented) return
        context.eqDataStore.edit {
            it[ENGINE] = value.storageKey
            // Keep the legacy key synchronized for older app versions and
            // for serialized track settings that still use this flag.
            it[ANDROID_AUDIO_FX] = value == AudioEngineType.ANDROID_AUDIO_FX
            it[PARAMETRIC] = value == AudioEngineType.NOTHING_DSP
        }
    }

    /** Compatibility wrapper for callers that still expose the old boolean API. */
    suspend fun setAndroidAudioFx(value: Boolean) = setEngine(
        if (value) AudioEngineType.ANDROID_AUDIO_FX else AudioEngineType.NOTHING_DSP,
    )

    suspend fun setParametric(value: Boolean) = context.eqDataStore.edit { it[PARAMETRIC] = value }
    suspend fun setPreset(preset: EqualizerPreset, gains: List<Float>) = context.eqDataStore.edit {
        it[PRESET] = preset.name
        val count = gains.size.coerceIn(1, MAX_BANDS)
        it[BAND_COUNT] = count
        gains.take(count).forEachIndexed { index, gain -> it[GAIN_KEYS[index]] = gain.coerceIn(-1f, 1f) }
    }
    suspend fun setGain(index: Int, gain: Float) = context.eqDataStore.edit {
        it[PRESET] = EqualizerPreset.CUSTOM.name
        it[BAND_COUNT] = maxOf(it[BAND_COUNT] ?: 10, index.coerceIn(0, MAX_BANDS - 1) + 1)
        it[GAIN_KEYS[index.coerceIn(0, MAX_BANDS - 1)]] = gain.coerceIn(-1f, 1f)
    }
    suspend fun setQ(index: Int, q: Float) = context.eqDataStore.edit {
        it[BAND_COUNT] = maxOf(it[BAND_COUNT] ?: 10, index.coerceIn(0, MAX_BANDS - 1) + 1)
        it[Q_KEYS[index.coerceIn(0, MAX_BANDS - 1)]] = q.coerceIn(0.1f, 10f)
    }
    suspend fun setFrequency(index: Int, frequency: Float) = context.eqDataStore.edit {
        it[BAND_COUNT] = maxOf(it[BAND_COUNT] ?: 10, index.coerceIn(0, MAX_BANDS - 1) + 1)
        it[FREQUENCY_KEYS[index.coerceIn(0, MAX_BANDS - 1)]] = frequency.coerceIn(20f, 20_000f)
        it[PRESET] = EqualizerPreset.CUSTOM.name
    }
    suspend fun setFilterType(index: Int, type: ParametricFilterType) = context.eqDataStore.edit {
        it[BAND_COUNT] = maxOf(it[BAND_COUNT] ?: 10, index.coerceIn(0, MAX_BANDS - 1) + 1)
        it[FILTER_KEYS[index.coerceIn(0, MAX_BANDS - 1)]] = type.name
        it[PRESET] = EqualizerPreset.CUSTOM.name
    }
    suspend fun setBandEnabled(index: Int, enabled: Boolean) = context.eqDataStore.edit {
        it[BAND_COUNT] = maxOf(it[BAND_COUNT] ?: 10, index.coerceIn(0, MAX_BANDS - 1) + 1)
        it[ENABLED_BAND_KEYS[index.coerceIn(0, MAX_BANDS - 1)]] = enabled
    }
    suspend fun setPreamp(value: Float) = context.eqDataStore.edit { it[PREAMP_V2] = value.coerceIn(-12f, 6f) }
    suspend fun setBassBoost(value: Float) = context.eqDataStore.edit { it[BASS_BOOST] = value.coerceIn(0f, 6f) }
    suspend fun setLoudnessEnabled(value: Boolean) = context.eqDataStore.edit { it[LOUDNESS_ENABLED] = value }
    suspend fun setDynamicBassEnabled(value: Boolean) = context.eqDataStore.edit { it[DYNAMIC_BASS_ENABLED] = value }
    suspend fun setClarityEnabled(value: Boolean) = context.eqDataStore.edit { it[CLARITY_ENABLED] = value }
    suspend fun setCompressorEnabled(value: Boolean) = context.eqDataStore.edit { it[COMPRESSOR_ENABLED] = value }
    suspend fun setCompressorThreshold(value: Float) = context.eqDataStore.edit { it[COMPRESSOR_THRESHOLD] = value.coerceIn(-36f, 0f) }
    suspend fun setCompressorRatio(value: Float) = context.eqDataStore.edit { it[COMPRESSOR_RATIO] = value.coerceIn(1f, 6f) }
    suspend fun setStereoWidth(value: Float) = context.eqDataStore.edit { it[STEREO_WIDTH] = value.coerceIn(0.8f, 1.2f) }
    suspend fun setLimiterEnabled(value: Boolean) = context.eqDataStore.edit { it[LIMITER] = value }
    suspend fun reset() = context.eqDataStore.edit { it.clear() }

    private companion object {
        val ENABLED_V2 = booleanPreferencesKey("enabled_v2")
        val ENGINE = stringPreferencesKey("audio_engine")
        val ANDROID_AUDIO_FX = booleanPreferencesKey("android_audio_fx")
        val PARAMETRIC = booleanPreferencesKey("parametric")
        val PRESET = stringPreferencesKey("preset")
        const val MAX_BANDS = 16
        val BAND_COUNT = intPreferencesKey("band_count")
        val GAIN_KEYS = List(MAX_BANDS) { floatPreferencesKey("gain_$it") }
        val Q_KEYS = List(MAX_BANDS) { floatPreferencesKey("q_$it") }
        val FREQUENCY_KEYS = List(MAX_BANDS) { floatPreferencesKey("frequency_$it") }
        val FILTER_KEYS = List(MAX_BANDS) { stringPreferencesKey("filter_type_$it") }
        val ENABLED_BAND_KEYS = List(MAX_BANDS) { booleanPreferencesKey("band_enabled_$it") }
        val PREAMP_V2 = floatPreferencesKey("preamp_db_v2")
        val BASS_BOOST = floatPreferencesKey("bass_boost_db")
        val LOUDNESS_ENABLED = booleanPreferencesKey("loudness_enabled")
        val DYNAMIC_BASS_ENABLED = booleanPreferencesKey("dynamic_bass_enabled")
        val CLARITY_ENABLED = booleanPreferencesKey("clarity_enabled")
        val COMPRESSOR_ENABLED = booleanPreferencesKey("compressor_enabled")
        val COMPRESSOR_THRESHOLD = floatPreferencesKey("compressor_threshold_db")
        val COMPRESSOR_RATIO = floatPreferencesKey("compressor_ratio")
        val STEREO_WIDTH = floatPreferencesKey("stereo_width")
        val LIMITER = booleanPreferencesKey("limiter_enabled")
    }
}
