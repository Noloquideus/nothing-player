package dev.noloquideus.nothingplayer.ui.glyph

import dev.noloquideus.nothingplayer.glyph.GlyphCoordinator
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphSettings
import dev.noloquideus.nothingplayer.glyph.GlyphSettingsRepository
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.glyph.GlyphPresetRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GlyphViewModel(
    private val settingsRepository: GlyphSettingsRepository,
    private val presetRepository: GlyphPresetRepository,
    private val coordinator: GlyphCoordinator,
    private val scope: CoroutineScope,
) {
    val settings = settingsRepository.settings.stateIn(scope, SharingStarted.Eagerly, GlyphSettings())
    val frame = coordinator.engine.frames
    val spectrum = coordinator.engine.spectrum
    val waveform = coordinator.engine.waveform
    val analysis = coordinator.engine.analysis
    val selectedVisualizer = settings.map { it.visualizerStyle }.stateIn(scope, SharingStarted.Eagerly, "SPECTRUM")
    val analysisStatus = coordinator.engine.status
    val glyphStatus = coordinator.controller.status
    val presets = presetRepository.presets.stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun setMode(mode: GlyphMode) {
        scope.launch {
            settingsRepository.setMode(mode)
            settingsRepository.setCustomPresetId(null)
        }
    }
    fun selectCustomPreset(id: String) { scope.launch { settingsRepository.setCustomPresetId(id) } }
    fun clearCustomPresetSelection() { scope.launch { settingsRepository.setCustomPresetId(null) } }
    fun newPreset(): CustomGlyphPreset = CustomGlyphPreset.blank(presetRepository.createId())
    fun savePreset(preset: CustomGlyphPreset) {
        scope.launch {
            presetRepository.upsert(preset)
            settingsRepository.setCustomPresetId(preset.id)
        }
    }
    fun saveCustomPreset(preset: CustomGlyphPreset) = savePreset(preset)
    fun deletePreset(id: String) {
        scope.launch {
            presetRepository.delete(id)
            if (settings.value.customPresetId == id) settingsRepository.setCustomPresetId(null)
        }
    }
    fun deleteCustomPreset(id: String) = deletePreset(id)
    fun setIntensity(value: Float) { scope.launch { settingsRepository.setIntensity(value) } }
    fun setBatterySaver(value: Boolean) { scope.launch { settingsRepository.setBatterySaver(value) } }
    fun setNightMode(value: Boolean) { scope.launch { settingsRepository.setNightMode(value) } }
    fun setNightIntensity(value: Float) { scope.launch { settingsRepository.setNightIntensity(value) } }
    fun setAudioPermissionGranted(value: Boolean) { coordinator.setAudioPermissionGranted(value) }
    fun selectVisualizer(style: String) { scope.launch { settingsRepository.setVisualizerStyle(style) } }
}
