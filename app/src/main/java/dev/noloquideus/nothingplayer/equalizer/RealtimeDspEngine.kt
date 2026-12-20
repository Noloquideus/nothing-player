package dev.noloquideus.nothingplayer.equalizer

import dev.noloquideus.nothingplayer.equalizer.faust.FaustNative
import dev.noloquideus.nothingplayer.equalizer.ffmpeg.FfmpegNative
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class DspRuntimeState { ACTIVE, FALLBACK, UNAVAILABLE, ERROR }

data class DspRuntimeStatus(
    val state: DspRuntimeState,
    val message: String,
)

/** Runtime truth shared by playback and the EQ screen. */
object DspRuntimeStatusRegistry {
    private val _statuses = MutableStateFlow(
        AudioEngineType.entries.associateWith { engine ->
            DspRuntimeStatus(
                DspRuntimeState.UNAVAILABLE,
                "Not initialized",
            )
        },
    )
    val statuses: StateFlow<Map<AudioEngineType, DspRuntimeStatus>> = _statuses.asStateFlow()

    fun update(engine: AudioEngineType, state: DspRuntimeState, message: String) {
        _statuses.value = _statuses.value + (engine to DspRuntimeStatus(state, message))
    }
}

/**
 * Engine contract independent from Media3. Implementations consume interleaved
 * float PCM and return a block of the same shape. The Media3 adapter is only a
 * transport boundary; effect ownership lives here.
 */
interface RealtimeDspEngine : AutoCloseable {
    val name: String
    fun configure(sampleRate: Int, channels: Int)
    fun setSettings(settings: EqualizerSettings)
    fun process(input: FloatArray): FloatArray
    fun reset()
    override fun close() = reset()
}

/**
 * Adapts the complete Nothing effect chain to the standalone realtime engine
 * transport. This keeps EQ bands and all secondary effects identical for every
 * selectable native backend instead of letting each backend silently implement
 * only preamp/limiter.
 */
internal class FullEffectsRealtimeDspEngine : RealtimeDspEngine {
    override val name: String = "Shared effects chain"
    private val processor = ParametricEqAudioProcessor()
    private var format = AudioProcessor.AudioFormat.NOT_SET
    private var settings = EqualizerSettings()

    init {
        // This is an effect stage owned by another backend. Do not rewrite the
        // selected backend to Nothing DSP: that made every engine look active
        // while silently routing its effects through the old processor gate.
        processor.setStandaloneMode(true)
    }

    @Synchronized override fun configure(sampleRate: Int, channels: Int) {
        format = AudioProcessor.AudioFormat(sampleRate, channels.coerceIn(1, 2), C.ENCODING_PCM_FLOAT)
        processor.configure(format)
    }

    @Synchronized override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        processor.setSettings(settings)
    }

    @Synchronized override fun process(input: FloatArray): FloatArray {
        if (format == AudioProcessor.AudioFormat.NOT_SET || input.isEmpty()) return input.copyOf()
        val source = ByteBuffer.allocateDirect(input.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        source.asFloatBuffer().put(input)
        source.position(0)
        processor.queueInput(source)
        val output = processor.getOutput()
        val values = output.order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
        return FloatArray(values.remaining()).also { values.get(it) }
    }

    override fun reset() {
        processor.flush()
    }

    override fun close() {
        processor.reset()
        format = AudioProcessor.AudioFormat.NOT_SET
    }
}

internal class FirRealtimeDspEngine : RealtimeDspEngine {
    override val name: String = "FIR / Convolution Engine"
    private var channels = 2
    private var taps = floatArrayOf(1f)
    private var history = emptyArray<FloatArray>()
    private var historyIndex = 0
    private var settings = EqualizerSettings()
    private var sampleRate = 48_000
    private var designSignature: Int? = null
    private val sharedEffects = FullEffectsRealtimeDspEngine()

    override fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels.coerceIn(1, 2)
        taps = FirDesigner.design(settings, this.sampleRate)
        history = Array(this.channels) { FloatArray(taps.size) }
        historyIndex = 0
        designSignature = settings.hashCode() * 31 + this.sampleRate
        sharedEffects.configure(this.sampleRate, this.channels)
    }

    override fun setSettings(settings: EqualizerSettings) {
        val signature = settings.hashCode() * 31 + sampleRate
        this.settings = settings
        if (signature == designSignature) return
        designSignature = signature
        taps = FirDesigner.design(settings, sampleRate)
        history = Array(channels) { FloatArray(taps.size) }
        historyIndex = 0
        sharedEffects.setSettings(settings.copy(gains = List(settings.gains.size) { 0f }, bandEnabled = List(settings.bandEnabled.size) { false }))
    }

    override fun process(input: FloatArray): FloatArray {
        // A neutral FIR still has to run the rest of the selected chain
        // (preamp, compressor, limiter, etc.).  Returning the input here
        // silently disabled every non-convolution effect whenever the FIR
        // design collapsed to an identity impulse.
        if (taps.size == 1) return sharedEffects.process(input)
        val output = FloatArray(input.size)
        val frames = input.size / channels
        for (frame in 0 until frames) {
            for (channel in 0 until channels) {
                val value = input[frame * channels + channel]
                val channelHistory = history[channel]
                channelHistory[historyIndex] = value
                var sum = 0f
                for (tap in taps.indices) {
                    sum += taps[tap] * channelHistory[(historyIndex - tap + channelHistory.size) % channelHistory.size]
                }
                output[frame * channels + channel] = sum.coerceIn(-1f, 1f)
            }
            historyIndex = (historyIndex + 1) % taps.size
        }
        return sharedEffects.process(output)
    }

    override fun reset() {
        history.forEach { it.fill(0f) }
        historyIndex = 0
        sharedEffects.reset()
    }

    override fun close() { reset(); sharedEffects.close() }
}

private object FirDesigner {
    fun design(settings: EqualizerSettings, sampleRate: Int): FloatArray {
        val length = selectLength(settings)
        val bins = (length * 2).takeHighestOneBit().let { if (it < length * 2) it shl 1 else it }
        val nyquist = sampleRate.coerceAtLeast(8_000) / 2f
        val hasResponse = settings.gains.indices.any { index ->
            settings.bandEnabled.getOrElse(index) { true } && (
                kotlin.math.abs(settings.gains.getOrElse(index) { 0f }) > 0.0001f ||
                    settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL } != ParametricFilterType.BELL
                )
        }
        if (!hasResponse && kotlin.math.abs(settings.bassBoostDb) < 0.0001f && !settings.clarityEnabled) {
            // Avoid burning 257 multiplies per sample for the common flat FIR.
            return floatArrayOf(1f)
        }
        val response = FloatArray(bins / 2 + 1) { bin ->
            val hz = bin * sampleRate.toFloat() / bins
            val gainDb = settings.gains.indices.sumOf { index ->
                if (!settings.bandEnabled.getOrElse(index) { true }) return@sumOf 0.0
                val center = settings.frequenciesHz.getOrElse(index) { DEFAULT_FREQUENCIES_HZ[index] }.coerceIn(20f, nyquist)
                val q = settings.q.getOrElse(index) { 1f }.coerceIn(.1f, 10f)
                biquadMagnitudeDb(
                    settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL },
                    hz.coerceAtLeast(1f).toDouble(), center.toDouble(),
                    settings.gains[index].coerceIn(-1f, 1f).toDouble() * 12.0, q.toDouble(), sampleRate.toDouble(),
                )
            }.let { value ->
                value + if (settings.bassBoostDb > 0f) {
                    biquadMagnitudeDb(ParametricFilterType.LOW_SHELF, hz.coerceAtLeast(1f).toDouble(), 120.0, settings.bassBoostDb.toDouble(), .707, sampleRate.toDouble())
                } else 0.0
            } + if (settings.clarityEnabled) {
                biquadMagnitudeDb(ParametricFilterType.BELL, hz.coerceAtLeast(1f).toDouble(), 4_000.0, 2.5, 1.0, sampleRate.toDouble())
            } else 0.0
            Math.pow(10.0, gainDb / 20.0).toFloat()
        }
        val taps = FloatArray(length)
        val center = length / 2
        for (n in taps.indices) {
            val offset = n - center
            var value = 0.0
            for (k in 0 until response.size) {
                val angle = 2.0 * Math.PI * k * offset / bins
                val weight = if (k == 0 || k == response.lastIndex) 1.0 else 2.0
                value += weight * response[k] * kotlin.math.cos(angle)
            }
            val window = 0.5 * (1.0 - kotlin.math.cos(2.0 * Math.PI * n / (length - 1)))
            taps[n] = (value / bins * window).toFloat()
        }
        // Do not normalize by DC: that would erase intentional low/high-pass
        // attenuation and change the absolute correction level. The output
        // limiter remains responsible for protecting PCM headroom.
        return taps
    }

    private fun selectLength(settings: EqualizerSettings): Int {
        val active = settings.gains.indices.count { settings.bandEnabled.getOrElse(it) { true } }
        val hasSteepFilter = settings.filterTypes.any { it == ParametricFilterType.LOW_PASS || it == ParametricFilterType.HIGH_PASS || it == ParametricFilterType.NOTCH }
        return when {
            hasSteepFilter -> 2049
            active <= 2 -> 513
            active <= 6 -> 1025
            else -> 2049
        }
    }

    private fun biquadMagnitudeDb(
        type: ParametricFilterType,
        frequency: Double,
        center: Double,
        gainDb: Double,
        q: Double,
        sampleRate: Double,
    ): Double {
        val w = 2.0 * Math.PI * center.coerceIn(20.0, sampleRate * .49) / sampleRate
        val c = kotlin.math.cos(w)
        val s = kotlin.math.sin(w)
        val a = Math.pow(10.0, gainDb / 40.0)
        val alpha = s / (2.0 * q.coerceIn(.1, 10.0))
        val beta = 2.0 * kotlin.math.sqrt(a) * alpha
        val coefficients = when (type) {
            ParametricFilterType.BELL -> doubleArrayOf(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
            ParametricFilterType.LOW_SHELF -> doubleArrayOf(
                a * ((a + 1) - (a - 1) * c + beta),
                2 * a * ((a - 1) - (a + 1) * c),
                a * ((a + 1) - (a - 1) * c - beta),
                (a + 1) + (a - 1) * c + beta,
                -2 * ((a - 1) + (a + 1) * c),
                (a + 1) + (a - 1) * c - beta,
            )
            ParametricFilterType.HIGH_SHELF -> doubleArrayOf(
                a * ((a + 1) + (a - 1) * c + beta),
                -2 * a * ((a - 1) + (a + 1) * c),
                a * ((a + 1) + (a - 1) * c - beta),
                (a + 1) - (a - 1) * c + beta,
                2 * ((a - 1) - (a + 1) * c),
                (a + 1) - (a - 1) * c - beta,
            )
            ParametricFilterType.LOW_PASS -> doubleArrayOf((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + alpha, -2 * c, 1 - alpha)
            ParametricFilterType.HIGH_PASS -> doubleArrayOf((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + alpha, -2 * c, 1 - alpha)
            ParametricFilterType.NOTCH -> doubleArrayOf(1.0, -2 * c, 1.0, 1 + alpha, -2 * c, 1 - alpha)
        }
        val phase = 2.0 * Math.PI * frequency.coerceAtLeast(1.0) / sampleRate
        val cp = kotlin.math.cos(phase)
        val sp = kotlin.math.sin(phase)
        val c2 = 2 * cp * cp - 1
        val s2 = 2 * sp * cp
        fun magnitude(b0: Double, b1: Double, b2: Double): Double = kotlin.math.hypot(b0 + b1 * cp + b2 * c2, b1 * sp + b2 * s2)
        val numerator = magnitude(coefficients[0], coefficients[1], coefficients[2])
        val denominator = magnitude(coefficients[3], coefficients[4], coefficients[5]).coerceAtLeast(1e-12)
        return (20.0 * kotlin.math.log10((numerator / denominator).coerceAtLeast(1e-12))).coerceIn(-48.0, 48.0)
    }
}

internal class NativeRealtimeDspRouter : RealtimeDspEngine {
    override val name: String = "Native DSP router"
    private var settings = EqualizerSettings()
    private var sampleRate = 48_000
    private var channels = 2
    private val engines = mapOf(
        AudioEngineType.FFMPEG_AUDIO_ENGINE to FfmpegNativeDspEngine(),
        AudioEngineType.FIR_CONVOLUTION_ENGINE to FirRealtimeDspEngine(),
        AudioEngineType.FAUST_DSP_ENGINE to FaustNativeDspEngine(),
        AudioEngineType.SOTF_DSP_ENGINE to SotfNativeDspEngine(),
    )
    private var configuredEngine: AudioEngineType? = null
    private var formatConfigured = false

    @Synchronized override fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels
        formatConfigured = true
        configuredEngine?.let { engines[it]?.close() }
        val selected = engines[settings.engine]
        if (selected == null) {
            configuredEngine = null
            return
        }
        selected.configure(sampleRate, channels)
        selected.setSettings(settings)
        configuredEngine = settings.engine
    }

    @Synchronized override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        val next = engines[settings.engine]
        if (formatConfigured && configuredEngine != settings.engine && next != null) {
            configuredEngine?.let { engines[it]?.close() }
            next.configure(sampleRate, channels)
            configuredEngine = settings.engine
        }
        next?.setSettings(settings)
    }

    @Synchronized override fun process(input: FloatArray): FloatArray {
        if (!settings.enabled) return input.copyOf()
        return engines[settings.engine]?.takeIf { configuredEngine == settings.engine }?.process(input) ?: input.copyOf()
    }

    @Synchronized override fun reset() { configuredEngine?.let { engines[it]?.reset() } }
    @Synchronized override fun close() { configuredEngine?.let { engines[it]?.close() }; configuredEngine = null; formatConfigured = false }
}

private class FfmpegNativeDspEngine : RealtimeDspEngine {
    override val name = "FFmpeg Audio Engine"
    private var settings = EqualizerSettings()
    private var channels = 2
    private val sharedEffects = FullEffectsRealtimeDspEngine()
    override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels.coerceIn(1, 2)
        sharedEffects.configure(sampleRate, this.channels)
        DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "Native FFmpeg PCM bridge")
    }
    override fun setSettings(settings: EqualizerSettings) { this.settings = settings; sharedEffects.setSettings(settings.copy(preampDb = 0f, limiterEnabled = false)) }
    override fun process(input: FloatArray): FloatArray {
        val effected = sharedEffects.process(input)
        return FfmpegNative.process(effected, channels, settings.preampDb, settings.limiterEnabled) ?: effected
    }
    override fun reset() { sharedEffects.reset() }
    override fun close() { sharedEffects.close() }
}

private class FaustNativeDspEngine : RealtimeDspEngine {
    override val name = "FAUST DSP Engine"
    private var settings = EqualizerSettings()
    private var handle = 0L
    private var channels = 2
    private val sharedEffects = FullEffectsRealtimeDspEngine()
    override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels.coerceIn(1, 2)
        FaustNative.release(handle)
        handle = FaustNative.create(sampleRate)
        sharedEffects.configure(sampleRate, this.channels)
        DspRuntimeStatusRegistry.update(
            AudioEngineType.FAUST_DSP_ENGINE,
            if (handle != 0L) DspRuntimeState.ACTIVE else DspRuntimeState.ERROR,
            if (handle != 0L) "Generated Faust DSP" else "Faust native library unavailable",
        )
    }
    override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        sharedEffects.setSettings(settings.copy(preampDb = 0f, limiterEnabled = false))
        FaustNative.setParameters(handle, settings.preampDb, settings.limiterEnabled)
    }
    override fun process(input: FloatArray): FloatArray {
        val effected = sharedEffects.process(input)
        return FaustNative.process(handle, effected, channels) ?: effected
    }
    override fun reset() { sharedEffects.reset(); FaustNative.reset(handle) }
    override fun close() { reset(); sharedEffects.close() }
}

private class SotfNativeDspEngine : RealtimeDspEngine {
    override val name = "SotF DSP Engine"
    private var settings = EqualizerSettings()
    private var channels = 2
    private var rustHandle = 0L
    private var reportedFallback = false
    private val sharedEq = FullEffectsRealtimeDspEngine()
    @Synchronized override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels.coerceIn(1, 2)
        SotfRustNative.release(rustHandle)
        rustHandle = SotfRustNative.create(sampleRate, this.channels)
        reportedFallback = false
        SotfNative.configure(sampleRate, this.channels)
        sharedEq.configure(sampleRate, this.channels)
        DspRuntimeStatusRegistry.update(
            AudioEngineType.SOTF_DSP_ENGINE,
            if (rustHandle != 0L) DspRuntimeState.ACTIVE else if (SotfRustNative.isLoaded()) DspRuntimeState.ERROR else DspRuntimeState.UNAVAILABLE,
            if (rustHandle != 0L) "Original SotF Rust plugins" else if (SotfRustNative.isLoaded()) "Rust engine initialization failed" else "Rust native library unavailable",
        )
        if (rustHandle != 0L) SotfRustNative.setGain(rustHandle, settings.preampDb)
        if (rustHandle != 0L) SotfRustNative.setOptions(rustHandle, settings.limiterEnabled, settings.stereoWidth, settings.loudnessEnabled, settings.compressorEnabled, settings.compressorThresholdDb, settings.compressorRatio, settings.dynamicBassEnabled)
        configureRustEq()
    }
    @Synchronized override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        if (rustHandle != 0L) SotfRustNative.setGain(rustHandle, settings.preampDb)
        if (rustHandle != 0L) SotfRustNative.setOptions(rustHandle, settings.limiterEnabled, settings.stereoWidth, settings.loudnessEnabled, settings.compressorEnabled, settings.compressorThresholdDb, settings.compressorRatio, settings.dynamicBassEnabled)
        configureRustEq()
        sharedEq.setSettings(settings.copy(preampDb = 0f, bassBoostDb = 0f, loudnessEnabled = false, dynamicBassEnabled = false, clarityEnabled = false, compressorEnabled = false, stereoWidth = 1f, limiterEnabled = false))
    }
    private fun configureRustEq() {
        if (rustHandle == 0L) return
        val bands = FloatArray(settings.gains.size * 5)
        for (index in settings.gains.indices) {
            val base = index * 5
            bands[base] = settings.frequenciesHz.getOrElse(index) { DEFAULT_FREQUENCIES_HZ[index] }
            bands[base + 1] = settings.gains[index] * 12f
            bands[base + 2] = settings.q.getOrElse(index) { 1f }
            bands[base + 3] = settings.filterTypes.getOrElse(index) { ParametricFilterType.BELL }.ordinal.toFloat()
            bands[base + 4] = if (settings.bandEnabled.getOrElse(index) { true }) 1f else 0f
        }
        SotfRustNative.setEq(rustHandle, bands, settings.bassBoostDb, settings.clarityEnabled)
    }
    @Synchronized override fun process(input: FloatArray): FloatArray {
        if (rustHandle != 0L) {
            SotfRustNative.process(rustHandle, input)?.let {
                if (reportedFallback) {
                    reportedFallback = false
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ACTIVE, "Original SotF Rust plugins")
                }
                return it
            }
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.FALLBACK, "Compatibility DSP after Rust processing error")
        }
        val fallback = SotfNative.process(input, channels, settings.preampDb, settings.limiterEnabled, settings.stereoWidth, settings.bassBoostDb, settings.loudnessEnabled, settings.dynamicBassEnabled, settings.clarityEnabled, settings.compressorEnabled, settings.compressorThresholdDb, settings.compressorRatio) ?: input.copyOf()
        return sharedEq.process(fallback)
    }
    @Synchronized override fun reset() { SotfRustNative.reset(rustHandle); SotfNative.reset(); sharedEq.reset() }
    @Synchronized override fun close() { SotfRustNative.release(rustHandle); rustHandle = 0L; reportedFallback = false; SotfNative.reset(); sharedEq.close() }
}
