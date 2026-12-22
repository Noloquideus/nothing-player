package dev.noloquideus.nothingplayer.equalizer

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.math.pow

/** FAUST and SotF have their own editable bands; legacy engines keep their existing bank. */
internal data class EditableEqBand(
    val gain: Float,
    val frequency: Float,
    val q: Float = 1f,
    val type: ParametricFilterType = ParametricFilterType.BELL,
    val enabled: Boolean = true,
)

val AudioEngineType.editableBandLimit: Int
    get() = when (this) {
        AudioEngineType.FAUST_DSP_ENGINE, AudioEngineType.SOTF_DSP_ENGINE -> maxFilters
        else -> 16
    }

internal fun defaultBandFrequency(index: Int): Float =
    DEFAULT_FREQUENCIES_HZ.getOrNull(index) ?: (20f * 1000f.pow((index - 10 + .5f) / 54f)).coerceIn(20f, 20_000f)

internal object EqualizerBandBank {
    private class Keys(prefix: String) {
        val initialized = booleanPreferencesKey(prefix + "initialized")
        val count = intPreferencesKey(prefix + "band_count")
        val preset = stringPreferencesKey(prefix + "preset")
        val gain = List(64) { floatPreferencesKey(prefix + "gain_" + it) }
        val frequency = List(64) { floatPreferencesKey(prefix + "frequency_" + it) }
        val q = List(64) { floatPreferencesKey(prefix + "q_" + it) }
        val type = List(64) { stringPreferencesKey(prefix + "filter_type_" + it) }
        val enabled = List(64) { booleanPreferencesKey(prefix + "band_enabled_" + it) }
    }
    private val legacy = Keys("")
    private val advanced = listOf(AudioEngineType.FAUST_DSP_ENGINE, AudioEngineType.SOTF_DSP_ENGINE)
        .associateWith { Keys(it.storageKey + "_") }
    private fun keys(engine: AudioEngineType): Keys = advanced[engine] ?: legacy

    fun count(p: Preferences, engine: AudioEngineType): Int {
        val defaults = if (engine in advanced) engine.editableBandLimit else 10
        return (p[keys(engine).count] ?: defaults).coerceIn(1, engine.editableBandLimit)
    }

    fun preset(p: Preferences, engine: AudioEngineType): EqualizerPreset {
        val raw = p[keys(engine).preset] ?: p[legacy.preset]
        return raw?.let { runCatching { EqualizerPreset.valueOf(it) }.getOrNull() } ?: EqualizerPreset.FLAT
    }

    private fun <T> read(p: Preferences, key: Preferences.Key<T>, oldKey: Preferences.Key<T>, index: Int, default: T): T =
        p[key] ?: (if (index < (p[legacy.count] ?: 10).coerceIn(1, 16)) p[oldKey] else null) ?: default

    fun band(p: Preferences, engine: AudioEngineType, index: Int): EditableEqBand {
        val k = keys(engine)
        return EditableEqBand(
            gain = read(p, k.gain[index], legacy.gain[index], index, 0f).coerceIn(-1f, 1f),
            frequency = read(p, k.frequency[index], legacy.frequency[index], index,
                if (index in 10..15 && index < (p[legacy.count] ?: 10) && p[legacy.gain[index]] != null) DEFAULT_FREQUENCIES_HZ.last() else defaultBandFrequency(index)).coerceIn(20f, 20_000f),
            q = read(p, k.q[index], legacy.q[index], index, 1f).coerceIn(.1f, 10f),
            type = runCatching { ParametricFilterType.valueOf(read(p, k.type[index], legacy.type[index], index, ParametricFilterType.BELL.name)) }.getOrDefault(ParametricFilterType.BELL),
            enabled = read(p, k.enabled[index], legacy.enabled[index], index, true),
        )
    }

    /** Freeze migrated legacy values before switching or editing an advanced bank. */
    fun initialize(p: MutablePreferences, engine: AudioEngineType) {
        val k = advanced[engine] ?: return
        if (p[k.initialized] == true) return
        val oldPreset = preset(p, engine)
        val oldBands = List(engine.editableBandLimit) { band(p, engine, it) }
        oldBands.forEachIndexed { index, value -> write(p, engine, index, value) }
        p[k.preset] = oldPreset.name
        p[k.initialized] = true
    }

    fun resize(p: MutablePreferences, engine: AudioEngineType, count: Int) {
        initialize(p, engine)
        p[keys(engine).count] = count.coerceIn(1, engine.editableBandLimit)
    }

    fun edit(p: MutablePreferences, engine: AudioEngineType, index: Int, change: (EditableEqBand) -> EditableEqBand) {
        if (index !in 0 until count(p, engine)) return
        initialize(p, engine)
        write(p, engine, index, change(band(p, engine, index)))
        p[keys(engine).preset] = EqualizerPreset.CUSTOM.name
    }

    private fun write(p: MutablePreferences, engine: AudioEngineType, index: Int, band: EditableEqBand) {
        val k = keys(engine)
        p[k.gain[index]] = band.gain.coerceIn(-1f, 1f)
        p[k.frequency[index]] = band.frequency.coerceIn(20f, 20_000f)
        p[k.q[index]] = band.q.coerceIn(.1f, 10f)
        p[k.type[index]] = band.type.name
        p[k.enabled[index]] = band.enabled
    }

    /** Presets remain 10-band curves with neutral extra filters; never shrink the editor. */
    fun applyPreset(p: MutablePreferences, engine: AudioEngineType, preset: EqualizerPreset, gains: List<Float>) {
        initialize(p, engine)
        p[keys(engine).preset] = preset.name
        if (preset == EqualizerPreset.CUSTOM) return
        for (index in 0 until engine.editableBandLimit) {
            write(p, engine, index, EditableEqBand(gains.getOrElse(index) { 0f }, defaultBandFrequency(index)))
        }
    }
}

/** A per-track/playlist preset must retain the existing chain size and parallel arrays. */
fun EqualizerSettings.withPreset(preset: EqualizerPreset): EqualizerSettings {
    if (preset == EqualizerPreset.CUSTOM) return copy(preset = preset)
    val defaults = preset.defaultGains()
    val size = gains.size.coerceIn(1, engine.maxFilters)
    return copy(preset = preset, gains = List(size) { defaults.getOrElse(it) { 0f } },
        frequenciesHz = List(size, ::defaultBandFrequency), q = List(size) { 1f },
        filterTypes = List(size) { ParametricFilterType.BELL }, bandEnabled = List(size) { true })
}
