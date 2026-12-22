package dev.noloquideus.nothingplayer.glyph

import android.media.audiofx.Visualizer
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

sealed interface AudioAnalysisStatus {
    data object Idle : AudioAnalysisStatus
    data object Active : AudioAnalysisStatus
    data object PermissionRequired : AudioAnalysisStatus
    data class Error(val message: String) : AudioAnalysisStatus
}

/** Shared real-time data for all screen and Glyph visualizations. */
data class AudioAnalysisFrame(
    val spectrum: List<Float> = emptyList(),
    val waveform: List<Float> = emptyList(),
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val rms: Float = 0f,
    val peak: Float = 0f,
    val beatDetected: Boolean = false,
    val bpm: Float? = null,
    val beatPhase: Float? = null,
    val positionMs: Long = 0L,
    val timestampNs: Long = 0L,
    val coverBands: LiveCoverBands = LiveCoverBands(),
)

class AudioReactiveEngine : AutoCloseable {
    private val _frames = MutableStateFlow(GlyphFrame.blank())
    val frames: StateFlow<GlyphFrame> = _frames.asStateFlow()
    private val _spectrum = MutableStateFlow<List<Float>>(emptyList())
    val spectrum: StateFlow<List<Float>> = _spectrum.asStateFlow()
    private val _waveform = MutableStateFlow<List<Float>>(emptyList())
    val waveform: StateFlow<List<Float>> = _waveform.asStateFlow()
    private val _analysis = MutableStateFlow(AudioAnalysisFrame())
    val analysis: StateFlow<AudioAnalysisFrame> = _analysis.asStateFlow()
    private val _status = MutableStateFlow<AudioAnalysisStatus>(AudioAnalysisStatus.Idle)
    val status: StateFlow<AudioAnalysisStatus> = _status.asStateFlow()

    @Volatile private var mode: GlyphMode = GlyphMode.BEAT
    @Volatile private var customPreset: CustomGlyphPreset? = null
    private var visualizer: Visualizer? = null
    private var activeSessionId = 0
    @Volatile private var generation = 0
    private var rawWaveform: ByteArray? = null
    private var fft: ByteArray? = null
    private var coverBands = LiveCoverBands()
    private var smoothedFrame: GlyphFrame? = null
    private var lastEmittedFrame: GlyphFrame? = null
    @Volatile private var frameIntervalMs = FRAME_INTERVAL_MS
    @Volatile private var lastFrameAtMs = 0L
    private var lastBeatAtMs = 0L
    private var previousBass = 0f
    private val beatIntervals = ArrayDeque<Long>()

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
        coverBands = LiveCoverBands()
        lastFrameAtMs = 0L
        lastBeatAtMs = 0L
        previousBass = 0f
        beatIntervals.clear()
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
                        captureFft(callbackGeneration, data, samplingRate)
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
        coverBands = LiveCoverBands()
        smoothedFrame = null
        lastEmittedFrame = null
        lastFrameAtMs = 0L
        _frames.value = GlyphFrame.blank()
        _spectrum.value = emptyList()
        _waveform.value = emptyList()
        _analysis.value = AudioAnalysisFrame()
        _status.value = AudioAnalysisStatus.Idle
    }

    @Synchronized
    private fun captureWaveform(callbackGeneration: Int, data: ByteArray?) {
        if (callbackGeneration != generation) return
        rawWaveform = copyInto(rawWaveform, data)
        _waveform.value = waveformFrom(data)
        publishAnalysis()
        emitFrame()
    }

    @Synchronized
    private fun captureFft(callbackGeneration: Int, data: ByteArray?, samplingRate: Int) {
        if (callbackGeneration != generation) return
        fft = copyInto(fft, data)
        coverBands = LiveCoverSignal.fromFft(data, samplingRate, coverBands)
        _spectrum.value = spectrumFrom(data)
        publishAnalysis()
        emitFrame()
    }

    @Synchronized
    private fun publishAnalysis() {
        val spectrum = _spectrum.value
        val waveform = _waveform.value
        if (spectrum.isEmpty() && waveform.isEmpty()) return
        fun band(from: Float, to: Float): Float {
            if (spectrum.isEmpty()) return 0f
            val start = (spectrum.size * from).toInt().coerceIn(0, spectrum.size)
            val end = (spectrum.size * to).toInt().coerceIn(start + 1, spectrum.size)
            return spectrum.subList(start, end).average().toFloat().coerceIn(0f, 1f)
        }
        val bass = band(0f, .16f)
        val mid = band(.16f, .58f)
        val treble = band(.58f, 1f)
        val rms = if (waveform.isEmpty()) 0f else sqrt(waveform.map { it * it }.average().toFloat()).coerceIn(0f, 1f)
        val peak = waveform.maxOfOrNull { abs(it) }?.coerceIn(0f, 1f) ?: 0f
        val now = SystemClock.elapsedRealtime()
        val threshold = maxOf(.18f, previousBass * 1.28f)
        val beat = bass > threshold && bass > previousBass + .035f && now - lastBeatAtMs > 180L
        if (beat) {
            if (lastBeatAtMs > 0L) {
                beatIntervals.addLast(now - lastBeatAtMs)
                while (beatIntervals.size > 8) beatIntervals.removeFirst()
            }
            lastBeatAtMs = now
        }
        previousBass = previousBass * .72f + bass * .28f
        val bpm = beatIntervals.takeIf { it.isNotEmpty() }?.average()?.let { (60_000.0 / it).toFloat().coerceIn(50f, 220f) }
        val phase = bpm?.let { ((now - lastBeatAtMs) / (60_000f / it)).coerceIn(0f, 1f) }
        _analysis.value = AudioAnalysisFrame(
            spectrum = spectrum,
            waveform = waveform,
            bass = bass,
            mid = mid,
            treble = treble,
            rms = rms,
            peak = peak,
            beatDetected = beat,
            bpm = bpm,
            beatPhase = phase,
            timestampNs = System.nanoTime(),
            coverBands = coverBands,
        )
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
        coverBands = LiveCoverBands()
        lastFrameAtMs = 0L
        smoothedFrame = null
        lastEmittedFrame = null
        _spectrum.value = emptyList()
        _waveform.value = emptyList()
        _analysis.value = AudioAnalysisFrame()
        lastBeatAtMs = 0L
        previousBass = 0f
        beatIntervals.clear()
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
