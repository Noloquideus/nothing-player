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
    private var visualizer: Visualizer? = null
    private var activeSessionId = 0
    private var waveform: ByteArray? = null
    private var fft: ByteArray? = null

    @Synchronized
    fun start(audioSessionId: Int, mode: GlyphMode) {
        this.mode = mode
        if (audioSessionId <= 0) {
            stop()
            return
        }
        if (audioSessionId == activeSessionId && visualizer != null) return
        releaseVisualizer()
        try {
            val created = Visualizer(audioSessionId)
            val range = Visualizer.getCaptureSizeRange()
            created.captureSize = minOf(1024, range.last()).coerceAtLeast(range.first())
            created.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, data: ByteArray?, samplingRate: Int) {
                        waveform = data?.copyOf()
                        emitFrame()
                    }

                    override fun onFftDataCapture(v: Visualizer?, data: ByteArray?, samplingRate: Int) {
                        fft = data?.copyOf()
                        emitFrame()
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                true,
                true,
            )
            created.enabled = true
            visualizer = created
            activeSessionId = audioSessionId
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
        emitFrame()
    }

    @Synchronized
    fun stop() {
        releaseVisualizer()
        waveform = null
        fft = null
        _frames.value = GlyphFrame.blank()
        _status.value = AudioAnalysisStatus.Idle
    }

    private fun emitFrame() {
        _frames.value = GlyphFrameRenderer.render(mode, waveform, fft)
    }

    private fun releaseVisualizer() {
        visualizer?.let { current ->
            runCatching { current.enabled = false }
            runCatching { current.release() }
        }
        visualizer = null
        activeSessionId = 0
    }

    override fun close() = stop()
}
