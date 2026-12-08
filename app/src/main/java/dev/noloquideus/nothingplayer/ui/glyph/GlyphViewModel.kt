package dev.noloquideus.nothingplayer.ui.glyph

import dev.noloquideus.nothingplayer.glyph.GlyphCoordinator
import dev.noloquideus.nothingplayer.glyph.GlyphMode
import dev.noloquideus.nothingplayer.glyph.GlyphSettings
import dev.noloquideus.nothingplayer.glyph.GlyphSettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GlyphViewModel(
    private val settingsRepository: GlyphSettingsRepository,
    private val coordinator: GlyphCoordinator,
    private val scope: CoroutineScope,
) {
    val settings = settingsRepository.settings.stateIn(scope, SharingStarted.Eagerly, GlyphSettings())
    val frame = coordinator.engine.frames
    val analysisStatus = coordinator.engine.status
    val glyphStatus = coordinator.controller.status

    fun setMode(mode: GlyphMode) { scope.launch { settingsRepository.setMode(mode) } }
    fun setIntensity(value: Float) { scope.launch { settingsRepository.setIntensity(value) } }
    fun setEnabled(value: Boolean) { scope.launch { settingsRepository.setEnabled(value) } }
    fun setBatterySaver(value: Boolean) { scope.launch { settingsRepository.setBatterySaver(value) } }
    fun setNightMode(value: Boolean) { scope.launch { settingsRepository.setNightMode(value) } }
    fun setNightIntensity(value: Float) { scope.launch { settingsRepository.setNightIntensity(value) } }
    fun setAudioPermissionGranted(value: Boolean) { coordinator.setAudioPermissionGranted(value) }
}
