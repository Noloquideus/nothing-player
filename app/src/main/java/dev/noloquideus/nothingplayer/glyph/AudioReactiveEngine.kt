package dev.noloquideus.nothingplayer.glyph

import android.media.audiofx.Visualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AudioAnalysisStatus {
    data object Idle : AudioAnalysisStatus
    data object Active : AudioAnalysisStatus
    data object PermissionRequired : AudioAnalysisStatus
    data class Error(val message: String) : AudioAnalysisStatus
}

class AudioReactiveEngine : AutoCloseable {
    private val _frames = MutableStateFlow(GlyphFrame.blank())
    val frames: StateFlow<GlyphFrame> = _frames.asStateFlow()
    private val _status = MutableStateFlow<AudioAnalysisStatus>(AudioAnalysisStatus.Idle)
    val status: StateFlow<AudioAnalysisStatus> = _status.asStateFlow()

    @Volatile private var mode: GlyphMode = GlyphMode.BEAT
    @Volatile private var customPreset: CustomGlyphPreset? = null
    private var visualizer: Visualizer? = null
    private var activeSessionId = 0
    private var generation = 0
    private var waveform: ByteArray? = null
    private var fft: ByteArray? = null
    @Volatile private var lastFrameAtMs = 0L

    @Synchronized
    fun start(audioSessionId: Int, mode: GlyphMode, customPreset: CustomGlyphPreset? = null) {
        this.mode = mode
        this.customPreset = customPreset
        if (audioSessionId <= 0) {
            stop()
            return
        }
        if (audioSessionId == activeSessionId && visualizer != null) {
            emitFrame()
            return
        }
        releaseVisualizer()
        waveform = null
        fft = null
        lastFrameAtMs = 0L
        val callbackGeneration = generation
        try {
            val created = Visualizer(audioSessionId)
            visualizer = created
            activeSessionId = audioSessionId
            val range = Visualizer.getCaptureSizeRange()
            created.captureSize = minOf(1024, range.last()).coerceAtLeast(range.first())
            check(created.captureSize in range) { "Visualizer rejected capture size" }
            val listenerResult = created.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, data: ByteArray?, samplingRate: Int) {
                        if (callbackGeneration != generation) return
                        waveform = data?.copyOf()
                        emitFrame()
                    }

                    override fun onFftDataCapture(v: Visualizer?, data: ByteArray?, samplingRate: Int) {
                        if (callbackGeneration != generation) return
                        fft = data?.copyOf()
                        emitFrame()
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                true,
                true,
            )
            check(listenerResult == Visualizer.SUCCESS) { "Visualizer capture listener failed: $listenerResult" }
            created.enabled = true
            check(created.enabled) { "Visualizer could not be enabled" }
            _status.value = AudioAnalysisStatus.Active
        } catch (security: SecurityException) {
            releaseVisualizer()
            _status.value = AudioAnalysisStatus.PermissionRequired
        } catch (error: RuntimeException) {
            releaseVisualizer()
            _status.value = AudioAnalysisStatus.Error(error.message ?: "Audio visualizer unavailable")
        }
    }

    fun setMode(value: GlyphMode) {
        mode = value
        customPreset = null
        emitFrame()
    }

    @Synchronized
    fun stop() {
        releaseVisualizer()
        waveform = null
        fft = null
        lastFrameAtMs = 0L
        _frames.value = GlyphFrame.blank()
        _status.value = AudioAnalysisStatus.Idle
    }

    private fun emitFrame() {
        val now = System.currentTimeMillis()
        if (now - lastFrameAtMs < FRAME_INTERVAL_MS) return
        lastFrameAtMs = now
        _frames.value = customPreset?.let { GlyphFrameRenderer.custom(it, waveform, fft) }
            ?: GlyphFrameRenderer.render(mode, waveform, fft)
    }

    private fun releaseVisualizer() {
        generation++
        visualizer?.let { current ->
            runCatching { current.enabled = false }
            runCatching { current.release() }
        }
        visualizer = null
        activeSessionId = 0
        waveform = null
        fft = null
        lastFrameAtMs = 0L
    }

    override fun close() = stop()

    private companion object {
        const val FRAME_INTERVAL_MS = 33L
    }
}
