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
        // Prefer the typed key when present, but fall back to the legacy flag
        // so installations upgraded from older builds keep their selection.
        val engine = selectedEngine(p)
        val bandCount = EqualizerBandBank.count(p, engine)
        val bands = List(bandCount) { EqualizerBandBank.band(p, engine, it) }
        EqualizerSettings(
            // Versioned keys prevent old builds from silently re-enabling the
            // EQ with the legacy -3 dB preamp after an update.
            enabled = p[ENABLED_V2] ?: false,
            androidAudioFx = engine == AudioEngineType.ANDROID_AUDIO_FX,
            // Nothing DSP owns the in-process effects chain. Keep it enabled
            // for legacy installations as well, otherwise the UI can show
            // Nothing DSP while silently hiding/bypassing all effects.
            parametric = engine == AudioEngineType.NOTHING_DSP,
            preset = EqualizerBandBank.preset(p, engine),
            gains = bands.map(EditableEqBand::gain),
            frequenciesHz = bands.map(EditableEqBand::frequency),
            q = bands.map(EditableEqBand::q),
            filterTypes = bands.map(EditableEqBand::type),
            bandEnabled = bands.map(EditableEqBand::enabled),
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
            EqualizerBandBank.initialize(it, selectedEngine(it))
            EqualizerBandBank.initialize(it, value)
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
    suspend fun setBandCount(count: Int) = context.eqDataStore.edit {
        EqualizerBandBank.resize(it, selectedEngine(it), count)
    }
    suspend fun setPreset(preset: EqualizerPreset, gains: List<Float>) = context.eqDataStore.edit {
        EqualizerBandBank.applyPreset(it, selectedEngine(it), preset, gains)
    }
    suspend fun setGain(index: Int, gain: Float) = editBand(index) { it.copy(gain = gain) }
    suspend fun setQ(index: Int, q: Float) = editBand(index) { it.copy(q = q) }
    suspend fun setFrequency(index: Int, frequency: Float) = editBand(index) { it.copy(frequency = frequency) }
    suspend fun setFilterType(index: Int, type: ParametricFilterType) = editBand(index) { it.copy(type = type) }
    suspend fun setBandEnabled(index: Int, enabled: Boolean) = editBand(index) { it.copy(enabled = enabled) }
    private suspend fun editBand(index: Int, change: (EditableEqBand) -> EditableEqBand) = context.eqDataStore.edit {
        EqualizerBandBank.edit(it, selectedEngine(it), index, change)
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
        fun selectedEngine(p: androidx.datastore.preferences.core.Preferences): AudioEngineType =
            AudioEngineType.fromStorageKey(p[ENGINE])?.takeIf { it.implemented }
                ?: AudioEngineType.fromLegacy(p[ANDROID_AUDIO_FX] ?: false)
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
