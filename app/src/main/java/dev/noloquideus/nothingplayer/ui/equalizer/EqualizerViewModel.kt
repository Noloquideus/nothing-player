package dev.noloquideus.nothingplayer.ui.equalizer

import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsRepository
import dev.noloquideus.nothingplayer.equalizer.ParametricFilterType
import dev.noloquideus.nothingplayer.equalizer.defaultGains
import dev.noloquideus.nothingplayer.playback.AudioSignalMetrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EqualizerViewModel(
    private val repository: EqualizerSettingsRepository,
    val signalMetrics: StateFlow<AudioSignalMetrics>,
    private val scope: CoroutineScope,
) {
    val settings: StateFlow<EqualizerSettings> = repository.settings.stateIn(scope, SharingStarted.Eagerly, EqualizerSettings())
    fun setEnabled(value: Boolean) = scope.launch { repository.setEnabled(value) }
    fun setAndroidAudioFx(value: Boolean) = scope.launch { repository.setAndroidAudioFx(value) }
    fun setEngine(androidAudioFx: Boolean) = scope.launch {
        repository.setAndroidAudioFx(androidAudioFx)
        // The custom engine owns the complete in-process chain; Android FX
        // must leave it in the basic/bypassed mode to avoid double processing.
        repository.setParametric(!androidAudioFx)
    }
    fun setParametric(value: Boolean) = scope.launch { repository.setParametric(value) }
    fun setPreset(preset: EqualizerPreset) = scope.launch {
        val gains = if (preset == EqualizerPreset.CUSTOM) settings.value.gains else preset.defaultGains()
        repository.setPreset(preset, gains)
    }
    fun setGain(index: Int, gain: Float) = scope.launch {
        repository.setGain(index, gain)
    }
    fun setQ(index: Int, q: Float) = scope.launch { repository.setQ(index, q) }
    fun setFrequency(index: Int, frequency: Float) = scope.launch { repository.setFrequency(index, frequency) }
    fun setFilterType(index: Int, type: ParametricFilterType) = scope.launch { repository.setFilterType(index, type) }
    fun setBandEnabled(index: Int, enabled: Boolean) = scope.launch { repository.setBandEnabled(index, enabled) }
    fun setPreamp(value: Float) = scope.launch { repository.setPreamp(value) }
    fun setBassBoost(value: Float) = scope.launch { repository.setBassBoost(value) }
    fun setLoudnessEnabled(value: Boolean) = scope.launch { repository.setLoudnessEnabled(value) }
    fun setDynamicBassEnabled(value: Boolean) = scope.launch { repository.setDynamicBassEnabled(value) }
    fun setClarityEnabled(value: Boolean) = scope.launch { repository.setClarityEnabled(value) }
    fun setCompressorEnabled(value: Boolean) = scope.launch { repository.setCompressorEnabled(value) }
    fun setCompressorThreshold(value: Float) = scope.launch { repository.setCompressorThreshold(value) }
    fun setCompressorRatio(value: Float) = scope.launch { repository.setCompressorRatio(value) }
    fun setStereoWidth(value: Float) = scope.launch { repository.setStereoWidth(value) }
    fun setLimiterEnabled(value: Boolean) = scope.launch { repository.setLimiterEnabled(value) }
}
