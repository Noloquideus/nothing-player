package dev.noloquideus.nothingplayer.glyph

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

class GlyphCoordinator(
    private val scope: CoroutineScope,
    audioSessionId: StateFlow<Int>,
    isPlaying: StateFlow<Boolean>,
    private val settingsRepository: GlyphSettingsRepository,
    val engine: AudioReactiveEngine,
    val controller: GlyphController,
) : AutoCloseable {
    private val visible = MutableStateFlow(false)
    private val audioPermissionGranted = MutableStateFlow(false)
    private var settings = GlyphSettings()
    private var active = false
    private val jobs = mutableListOf<Job>()

    init {
        jobs += combine(audioSessionId, isPlaying, settingsRepository.settings, visible, audioPermissionGranted) { session, playing, config, appVisible, permission ->
            RuntimeState(session, playing, config, appVisible, permission)
        }.onEach { state ->
            settings = state.settings
            active = state.playing && state.sessionId > 0 && state.settings.enabled && state.visible && state.permissionGranted
            controller.setVisible(state.visible)
            if (state.visible && state.settings.enabled) controller.initializeIfSupported()
            when {
                !state.settings.enabled -> {
                    engine.stop()
                    controller.clear(closeSession = true)
                }
                active -> engine.start(state.sessionId, state.settings.mode)
                else -> {
                    engine.stop()
                    controller.clear(closeSession = true)
                }
            }
        }.launchIn(scope)

        jobs += combine(engine.frames, settingsRepository.settings) { frame, config -> frame to config }.onEach { (frame, config) ->
            if (active) controller.send(frame, config.intensity)
        }.launchIn(scope)
    }

    fun setAppVisible(value: Boolean) {
        visible.value = value
    }

    fun setAudioPermissionGranted(value: Boolean) {
        audioPermissionGranted.value = value
    }

    override fun close() {
        jobs.forEach(Job::cancel)
        engine.close()
        controller.close()
    }

    private data class RuntimeState(
        val sessionId: Int,
        val playing: Boolean,
        val settings: GlyphSettings,
        val visible: Boolean,
        val permissionGranted: Boolean,
    )
}
