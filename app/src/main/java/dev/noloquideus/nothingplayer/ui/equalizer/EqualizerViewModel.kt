package dev.noloquideus.nothingplayer.ui.equalizer

import dev.noloquideus.nothingplayer.equalizer.EqualizerPreset
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettingsRepository
import dev.noloquideus.nothingplayer.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EqualizerViewModel(
    private val repository: EqualizerSettingsRepository,
    private val scope: CoroutineScope,
) {
    val settings: StateFlow<EqualizerSettings> = repository.settings.stateIn(scope, SharingStarted.Eagerly, EqualizerSettings())
    private val presets = mapOf(
        EqualizerPreset.FLAT to List(10) { 0f },
        EqualizerPreset.BASS to listOf(0.9f, 0.8f, 0.7f, 0.5f, 0.3f, 0.1f, -0.1f, -0.2f, -0.2f, -0.2f),
        EqualizerPreset.VOCAL to listOf(-0.2f, -0.1f, 0.1f, 0.4f, 0.7f, 0.8f, 0.7f, 0.5f, 0.2f, 0.1f),
        EqualizerPreset.ROCK to listOf(0.6f, 0.5f, 0.3f, 0.1f, -0.1f, 0.2f, 0.4f, 0.6f, 0.7f, 0.7f),
        EqualizerPreset.ELECTRONIC to listOf(0.7f, 0.6f, 0.4f, 0.1f, -0.2f, 0.2f, 0.4f, 0.6f, 0.8f, 0.8f),
        EqualizerPreset.NOTHING_EARBUDS to listOf(0.3f, 0.2f, 0.1f, 0f, -0.1f, 0.1f, 0.2f, 0.2f, 0.1f, 0f),
        EqualizerPreset.SPEAKER to listOf(0.5f, 0.4f, 0.2f, 0f, -0.1f, 0.3f, 0.4f, 0.2f, 0f, -0.1f),
    )
    fun setEnabled(value: Boolean) = scope.launch { repository.setEnabled(value); PlaybackService.applyEqualizer(settings.value.copy(enabled = value)) }
    fun setParametric(value: Boolean) = scope.launch { repository.setParametric(value); PlaybackService.applyEqualizer(settings.value.copy(parametric = value)) }
    fun setPreset(preset: EqualizerPreset) = scope.launch {
        val gains = presets[preset] ?: settings.value.gains
        repository.setPreset(preset, gains)
        PlaybackService.applyEqualizer(settings.value.copy(enabled = settings.value.enabled, parametric = settings.value.parametric, preset = preset, gains = gains))
    }
    fun setGain(index: Int, gain: Float) = scope.launch {
        repository.setGain(index, gain)
        val gains = settings.value.gains.toMutableList().also { it[index] = gain }
        PlaybackService.applyEqualizer(settings.value.copy(parametric = settings.value.parametric, preset = EqualizerPreset.CUSTOM, gains = gains))
    }
}
