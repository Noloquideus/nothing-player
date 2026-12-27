package dev.noloquideus.nothingplayer.glyph

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class GlyphCoordinator(
    context: Context,
    private val scope: CoroutineScope,
    audioSessionId: StateFlow<Int>,
    isPlaying: StateFlow<Boolean>,
    private val settingsRepository: GlyphSettingsRepository,
    private val customPresets: Flow<List<CustomGlyphPreset>>,
    val engine: AudioReactiveEngine,
    val controller: GlyphDevice,
) : AutoCloseable {
    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(PowerManager::class.java)
    private val glyphSettingObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            controller.setSystemEnabled(systemGlyphEnabled())
        }
    }
    private val visible = MutableStateFlow(false)
    private val audioPermissionGranted = MutableStateFlow(false)
    private val trackOverride = MutableStateFlow<TrackGlyphOverride?>(null)
    private val recognition = MutableStateFlow<RecognitionGlyphState?>(null)
    private val recognitionTick = MutableStateFlow(0L)
    private var recognitionStageAt = 0L
    private var lastRecognitionFrame: Pair<GlyphFrame, Float>? = null
    private var settings = GlyphSettings()
    // Audio analysis is useful for the screen visualizer even when the phone
    // has no usable Glyph Matrix. Keep it separate from hardware rendering.
    private var analysisActive = false
    private var glyphActive = false
    private var appliedVisibility: Boolean? = null
    private var appliedProfile: GlyphPhoneProfile? = null
    private val jobs = mutableListOf<Job>()

    init {
        jobs += scope.launch {
            recognition.map { it != null }.distinctUntilChanged().collectLatest { recognizing ->
                while (recognizing) {
                    recognitionTick.value = SystemClock.elapsedRealtime()
                    delay(if (powerManager.isPowerSaveMode || isPowerSavingOrThermal()) 110L else 65L)
                }
            }
        }
        appContext.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(SYSTEM_GLYPH_SETTING), false, glyphSettingObserver,
        )
        controller.setSystemEnabled(systemGlyphEnabled())
        val baseRuntime = combine(audioSessionId, isPlaying, settingsRepository.settings, visible, audioPermissionGranted) { session, playing, config, appVisible, permission ->
            RuntimeState(session, playing, config, appVisible, permission, GlyphStatus.Disabled)
        }.combine(controller.status) { runtime, glyphStatus -> runtime.copy(glyphStatus = glyphStatus) }
        jobs += combine(baseRuntime, trackOverride, customPresets, recognition) { state, override, presets, recognitionState ->
            val resolved = resolve(state.settings, override)
            state.copy(
                settings = resolved,
                customPreset = (GlyphBuiltInPresets.forProfile(resolved.phoneProfile) + presets)
                    .firstOrNull { it.id == resolved.customPresetId && it.supports(resolved.phoneProfile) },
                recognition = recognitionState,
            )
        }.combine(recognitionTick) { state, tick -> state to tick }.onEach { (state, tick) ->
            settings = state.settings
            if (appliedProfile != state.settings.phoneProfile) {
                appliedProfile = state.settings.phoneProfile
                lastRecognitionFrame = null
                controller.setProfile(state.settings.phoneProfile)
            }
            if (trackOverride.value == null && state.settings.customPresetId != null && state.customPreset == null) {
                scope.launch { settingsRepository.setCustomPresetId(null) }
            }
            analysisActive = state.recognition == null && state.playing && state.sessionId > 0 && state.permissionGranted
            glyphActive = analysisActive && state.visible && state.glyphStatus.canRenderFrames()
            engine.setPowerSaving(state.settings.batterySaver && isPowerSavingOrThermal())
            if (appliedVisibility != state.visible) {
                appliedVisibility = state.visible
                controller.setVisible(state.visible)
            }
            // Do not bind the system Glyph service during a cold Library launch.
            // It is only needed once playback actually starts.
            if (state.visible && (state.playing || state.recognition != null) && state.glyphStatus.canInitialize()) {
                controller.initializeIfSupported()
            }
            when {
                analysisActive -> engine.start(state.sessionId, state.settings.mode, state.customPreset)
                state.recognition != null -> {
                    if (engine.status.value != AudioAnalysisStatus.Idle) engine.stop()
                    if (state.visible && state.glyphStatus.canRenderFrames()) {
                        val intensity = (state.settings.intensity * policyMultiplier(state.settings))
                            .takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
                        val frame = RecognitionGlyphRenderer.render(state.recognition, tick - recognitionStageAt)
                        val candidate = frame to intensity
                        if (intensity > 0f && candidate != lastRecognitionFrame) {
                            lastRecognitionFrame = candidate
                            controller.send(frame, intensity)
                        }
                    } else lastRecognitionFrame = null
                }
                else -> {
                    lastRecognitionFrame = null
                    if (engine.status.value != AudioAnalysisStatus.Idle) engine.stop()
                    // Keep the registered Glyph session alive while playback is paused.
                    // Closing it here leaves the SDK in READY with no writable app matrix
                    // when the next track starts.
                    controller.clear(closeSession = false)
                }
            }
        }.launchIn(scope)

        jobs += combine(engine.frames, settingsRepository.settings, trackOverride) { frame, config, override -> frame to resolve(config, override) }.onEach { (frame, config) ->
            if (glyphActive) controller.send(frame, config.intensity * policyMultiplier(config))
        }.launchIn(scope)
    }

    fun setAppVisible(value: Boolean) {
        visible.value = value
    }

    fun setRecognitionState(value: RecognitionGlyphState?) {
        if (value != null && recognition.value?.javaClass != value.javaClass) recognitionStageAt = SystemClock.elapsedRealtime()
        if (value == null) lastRecognitionFrame = null
        recognition.value = value
    }

    fun cancelRecognition() {
        setRecognitionState(RecognitionGlyphState.Cancelled)
        scope.launch {
            delay(150L)
            if (recognition.value == RecognitionGlyphState.Cancelled) setRecognitionState(null)
        }
    }

    fun setAudioPermissionGranted(value: Boolean) {
        audioPermissionGranted.value = value
    }

    fun setTrackOverride(mode: String?, intensity: Float?, customPresetId: String? = null) {
        trackOverride.value = if (mode == null && intensity == null && customPresetId == null) null
            else TrackGlyphOverride(mode, intensity, customPresetId)
    }

    fun triggerTrackEvent() {
        if (!glyphActive || recognition.value != null || !visible.value || !controller.status.value.canRenderFrames()) return
        val config = resolve(settings, trackOverride.value)
        controller.send(GlyphFrame.eventPulse(), config.intensity * policyMultiplier(config))
    }

    private fun resolve(global: GlyphSettings, override: TrackGlyphOverride?): GlyphSettings = override?.let {
        global.copy(
            mode = it.mode?.let { value -> runCatching { GlyphMode.valueOf(value) }.getOrNull() } ?: global.mode,
            intensity = it.intensity ?: global.intensity,
            customPresetId = it.customPresetId ?: if (it.mode != null) null else global.customPresetId,
        )
    } ?: global

    private fun policyMultiplier(config: GlyphSettings): Float {
        val powerMultiplier = if (config.batterySaver && powerManager.isPowerSaveMode) 0.45f else 1f
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val night = config.nightMode && (hour >= 23 || hour < 7)
        return powerMultiplier * if (night) config.nightIntensity else 1f
    }

    private fun isPowerSavingOrThermal(): Boolean =
        powerManager.isPowerSaveMode || powerManager.currentThermalStatus >= PowerManager.THERMAL_STATUS_SEVERE

    private fun systemGlyphEnabled(): Boolean = runCatching {
        Settings.Global.getInt(appContext.contentResolver, SYSTEM_GLYPH_SETTING, 1) != 0
    }.getOrDefault(true)

    override fun close() {
        appContext.contentResolver.unregisterContentObserver(glyphSettingObserver)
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
        val glyphStatus: GlyphStatus,
        val customPreset: CustomGlyphPreset? = null,
        val recognition: RecognitionGlyphState? = null,
    )

    private fun GlyphStatus.canRenderFrames(): Boolean = this is GlyphStatus.Ready || this is GlyphStatus.Active
    private fun GlyphStatus.canInitialize(): Boolean = this is GlyphStatus.Disabled || this is GlyphStatus.Background

    private data class TrackGlyphOverride(val mode: String?, val intensity: Float?, val customPresetId: String?)

    private companion object {
        const val SYSTEM_GLYPH_SETTING = "led_effect_enable"
    }
}
