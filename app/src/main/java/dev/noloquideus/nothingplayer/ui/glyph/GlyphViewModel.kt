package dev.noloquideus.nothingplayer.ui.glyph

import dev.noloquideus.nothingplayer.glyph.GlyphCoordinator
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphSettings
import dev.noloquideus.nothingplayer.glyph.GlyphSettingsRepository
import dev.noloquideus.nothingplayer.glyph.CustomGlyphPreset
import dev.noloquideus.nothingplayer.glyph.GlyphPresetRepository
import dev.noloquideus.nothingplayer.glyph.GlyphPhoneProfile
import dev.noloquideus.nothingplayer.glyph.GlyphBuiltInPresets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GlyphViewModel(
    private val settingsRepository: GlyphSettingsRepository,
    private val presetRepository: GlyphPresetRepository,
    private val coordinator: GlyphCoordinator,
    private val scope: CoroutineScope,
) {
    val settings = settingsRepository.settings.stateIn(scope, SharingStarted.Eagerly, GlyphSettings(phoneProfile = coordinator.controller.detectedProfile ?: GlyphPhoneProfile.DEFAULT))
    val frame = coordinator.engine.frames
    val spectrum = coordinator.engine.spectrum
    val waveform = coordinator.engine.waveform
    val analysis = coordinator.engine.analysis
    val analysisStatus = coordinator.engine.status
    val glyphStatus = coordinator.controller.status
    val detectedProfile = coordinator.controller.detectedProfile
    val hardwareProfile = dev.noloquideus.nothingplayer.glyph.GlyphPhoneDetection.hardwareProfile
    val noGlyphModel = dev.noloquideus.nothingplayer.glyph.GlyphPhoneDetection.noGlyphModel
    val presets = combine(presetRepository.presets, settings) { stored, config ->
        GlyphBuiltInPresets.forProfile(config.phoneProfile) + stored.filter { it.supports(config.phoneProfile) }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun setMode(mode: GlyphMode) {
        scope.launch {
            settingsRepository.setMode(mode)
            settingsRepository.setCustomPresetId(null)
        }
    }
    fun selectCustomPreset(id: String) { scope.launch { settingsRepository.setCustomPresetId(id) } }
    fun clearCustomPresetSelection() { scope.launch { settingsRepository.setCustomPresetId(null) } }
    fun setPhoneProfile(profile: GlyphPhoneProfile?) { scope.launch { settingsRepository.setPhoneProfile(profile) } }
    fun newPreset(): CustomGlyphPreset = CustomGlyphPreset.blank(presetRepository.createId(), phoneProfile = settings.value.phoneProfile)
    fun copyPreset(preset: CustomGlyphPreset): CustomGlyphPreset = preset.copy(id = presetRepository.createId(), name = preset.name + " copy")
    fun savePreset(preset: CustomGlyphPreset) {
        scope.launch {
            presetRepository.upsert(preset)
            settingsRepository.setCustomPresetId(preset.id)
        }
    }
    fun saveCustomPreset(preset: CustomGlyphPreset) = savePreset(preset)
    fun deletePreset(id: String) {
        if (GlyphBuiltInPresets.isBuiltIn(id)) return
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
}
