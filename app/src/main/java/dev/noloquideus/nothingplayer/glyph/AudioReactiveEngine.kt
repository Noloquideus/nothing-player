package dev.noloquideus.nothingplayer.glyph

import android.media.audiofx.Visualizer
import android.os.SystemClock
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
    private val _spectrum = MutableStateFlow<List<Float>>(emptyList())
    val spectrum: StateFlow<List<Float>> = _spectrum.asStateFlow()
    private val _waveform = MutableStateFlow<List<Float>>(emptyList())
    val waveform: StateFlow<List<Float>> = _waveform.asStateFlow()
    private val _status = MutableStateFlow<AudioAnalysisStatus>(AudioAnalysisStatus.Idle)
    val status: StateFlow<AudioAnalysisStatus> = _status.asStateFlow()

    @Volatile private var mode: GlyphMode = GlyphMode.BEAT
    @Volatile private var customPreset: CustomGlyphPreset? = null
    private var visualizer: Visualizer? = null
    private var activeSessionId = 0
    @Volatile private var generation = 0
    private var rawWaveform: ByteArray? = null
    private var fft: ByteArray? = null
    private var smoothedFrame: GlyphFrame? = null
    private var lastEmittedFrame: GlyphFrame? = null
    @Volatile private var frameIntervalMs = FRAME_INTERVAL_MS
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
        rawWaveform = null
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
                        captureWaveform(callbackGeneration, data)
                    }

                    override fun onFftDataCapture(v: Visualizer?, data: ByteArray?, samplingRate: Int) {
                        if (callbackGeneration != generation) return
                        captureFft(callbackGeneration, data)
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

    /** Reduces callback pressure while the device is in system power-save mode. */
    fun setPowerSaving(enabled: Boolean) {
        frameIntervalMs = if (enabled) POWER_SAVE_FRAME_INTERVAL_MS else FRAME_INTERVAL_MS
    }

    @Synchronized
    fun stop() {
        releaseVisualizer()
        rawWaveform = null
        fft = null
        smoothedFrame = null
        lastEmittedFrame = null
        lastFrameAtMs = 0L
        _frames.value = GlyphFrame.blank()
        _spectrum.value = emptyList()
        _waveform.value = emptyList()
        _status.value = AudioAnalysisStatus.Idle
    }

    @Synchronized
    private fun captureWaveform(callbackGeneration: Int, data: ByteArray?) {
        if (callbackGeneration != generation) return
        rawWaveform = copyInto(rawWaveform, data)
        _waveform.value = waveformFrom(data)
        emitFrame()
    }

    @Synchronized
    private fun captureFft(callbackGeneration: Int, data: ByteArray?) {
        if (callbackGeneration != generation) return
        fft = copyInto(fft, data)
        _spectrum.value = spectrumFrom(data)
        emitFrame()
    }

    private fun spectrumFrom(data: ByteArray?): List<Float> {
        if (data == null || data.size < 8) return emptyList()
        val bins = data.size / 2
        return List(48) { band ->
            val start = (1 + band * (bins - 2) / 48).coerceIn(1, bins - 1)
            val end = (1 + (band + 1) * (bins - 2) / 48).coerceAtLeast(start + 1).coerceAtMost(bins)
            var peak = 0f
            for (bin in start until end) {
                val real = data.getOrElse(bin * 2) { 0 }.toFloat()
                val imaginary = data.getOrElse(bin * 2 + 1) { 0 }.toFloat()
                peak = maxOf(peak, kotlin.math.sqrt(real * real + imaginary * imaginary) / 180f)
            }
            peak.coerceIn(0f, 1f)
        }
    }

    private fun waveformFrom(data: ByteArray?): List<Float> {
        if (data == null || data.isEmpty()) return emptyList()
        val samples = 96
        return List(samples) { index ->
            val source = ((index.toFloat() / (samples - 1).coerceAtLeast(1)) * (data.size - 1)).toInt()
            ((data[source].toInt() and 0xFF) - 128) / 128f
        }
    }

    private fun copyInto(previous: ByteArray?, data: ByteArray?): ByteArray? {
        if (data == null) return null
        val target = if (previous?.size == data.size) previous else ByteArray(data.size)
        data.copyInto(target)
        return target
    }

    @Synchronized
    private fun emitFrame() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFrameAtMs < frameIntervalMs) return
        lastFrameAtMs = now
        val rendered = customPreset?.let { GlyphFrameRenderer.custom(it, rawWaveform, fft) }
            ?: GlyphFrameRenderer.render(mode, rawWaveform, fft)
        val smoothed = smooth(rendered)
        if (smoothed == lastEmittedFrame) return
        lastEmittedFrame = smoothed
        _frames.value = smoothed
    }

    private fun smooth(frame: GlyphFrame): GlyphFrame {
        val previous = smoothedFrame
        val values = if (previous == null || previous.width != frame.width || previous.height != frame.height) {
            frame.brightness
        } else {
            frame.brightness.mapIndexed { index, value ->
                val target = if (value < NOISE_GATE) 0f else value
                val old = previous.brightness[index]
                val factor = if (target > old) ATTACK else RELEASE
                old + (target - old) * factor
            }
        }
        val result = GlyphFrame(frame.width, frame.height, values)
        smoothedFrame = result
        return result
    }

    private fun releaseVisualizer() {
        generation++
        visualizer?.let { current ->
            runCatching { current.enabled = false }
            runCatching { current.release() }
        }
        visualizer = null
        activeSessionId = 0
        rawWaveform = null
        fft = null
        lastFrameAtMs = 0L
        smoothedFrame = null
        lastEmittedFrame = null
        _spectrum.value = emptyList()
        _waveform.value = emptyList()
    }

    override fun close() = stop()

    private companion object {
        const val FRAME_INTERVAL_MS = 33L
        const val POWER_SAVE_FRAME_INTERVAL_MS = 66L
        const val NOISE_GATE = 0.025f
        const val ATTACK = 0.55f
        const val RELEASE = 0.25f
    }
}
