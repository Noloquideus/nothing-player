package dev.noloquideus.nothingplayer.equalizer

import dev.noloquideus.nothingplayer.equalizer.faust.FaustNative
import dev.noloquideus.nothingplayer.equalizer.ffmpeg.FfmpegNative
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.pow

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
    private val owners = mutableMapOf<AudioEngineType, Any>()
    private val activeOwners = mutableMapOf<AudioEngineType, Any>()


    @Synchronized fun activate(engine: AudioEngineType, owner: Any) {
        activeOwners[engine] = owner
        owners[engine] = owner
    }


    @Synchronized fun update(engine: AudioEngineType, state: DspRuntimeState, message: String, owner: Any? = null) {
        if (owner != null) {
            val active = activeOwners[engine]
            if (active != null && active !== owner && state != DspRuntimeState.ERROR) return
            val current = owners[engine]
            if (state == DspRuntimeState.UNAVAILABLE) {
                if (current != null && current !== owner) return
                if (active != null && active !== owner) return
                owners.remove(engine)
                if (active === owner) activeOwners.remove(engine)
            } else {
                owners[engine] = owner
            }
        }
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
    /** Flushes delayed samples after the input stream has reached EOS. */
    fun drain(): FloatArray = floatArrayOf()
    fun latencySamples(): Int = 0
    fun reset()
    override fun close() = reset()
}

internal class FirRealtimeDspEngine : RealtimeDspEngine {
    override val name: String = "FIR / Convolution Engine"
    private var channels = 2
    private var taps = floatArrayOf(1f)
    private var history = emptyArray<FloatArray>()
    private var historyIndex = 0
    private var fftConvolver: FirFftConvolver? = null
    private var settings = EqualizerSettings()
    private var sampleRate = 48_000
    private var designSignature: Int? = null
    private val ownedEffects = EngineOwnedEffects(applyEqBands = false)

    override fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels.coerceIn(1, 2)
        taps = FirDesigner.design(settings, this.sampleRate)
        history = Array(this.channels) { FloatArray(taps.size) }
        historyIndex = 0
        fftConvolver = if (taps.size > 1) FirFftConvolver(taps, this.channels) else null
        designSignature = impulseSignature(settings, this.sampleRate)
        ownedEffects.configure(this.sampleRate, this.channels)
        DspRuntimeStatusRegistry.update(AudioEngineType.FIR_CONVOLUTION_ENGINE, DspRuntimeState.ACTIVE, "FIR convolution engine ready", this)
    }

    override fun setSettings(settings: EqualizerSettings) {
        val signature = impulseSignature(settings, sampleRate)
        this.settings = settings
        ownedEffects.setSettings(settings)
        DspRuntimeStatusRegistry.update(AudioEngineType.FIR_CONVOLUTION_ENGINE, DspRuntimeState.ACTIVE, "FIR convolution engine ready", this)
        if (signature == designSignature) return
        designSignature = signature
        taps = FirDesigner.design(settings, sampleRate)
        history = Array(channels) { FloatArray(taps.size) }
        historyIndex = 0
        fftConvolver = if (taps.size > 1) FirFftConvolver(taps, channels) else null
    }

    @Synchronized override fun process(input: FloatArray): FloatArray {
        // A neutral FIR still has to run the rest of the selected chain
        // (preamp, compressor, limiter, etc.).  Returning the input here
        // silently disabled every non-convolution effect whenever the FIR
        // design collapsed to an identity impulse.
        if (taps.size == 1) return ownedEffects.process(input)
        if (taps.size > 257) return ownedEffects.process(fftConvolver?.process(input) ?: input.copyOf())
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
                // Preserve FIR overshoots for the downstream limiter. Clamping
                // here would turn a transient into irreversible hard clipping.
                output[frame * channels + channel] = sum
            }
            historyIndex = (historyIndex + 1) % taps.size
        }
        return ownedEffects.process(output)
    }

    override fun drain(): FloatArray = ownedEffects.drain()


    override fun latencySamples(): Int = ownedEffects.latencySamples()


    override fun reset() {
        history.forEach { it.fill(0f) }
        historyIndex = 0
        fftConvolver?.reset()
        ownedEffects.reset()
    }

    override fun close() {
        reset()
        DspRuntimeStatusRegistry.update(AudioEngineType.FIR_CONVOLUTION_ENGINE, DspRuntimeState.UNAVAILABLE, "FIR engine released", this)
    }


    private fun impulseSignature(settings: EqualizerSettings, sampleRate: Int): Int {
        var hash = sampleRate
        hash = 31 * hash + settings.gains.hashCode()
        hash = 31 * hash + settings.frequenciesHz.hashCode()
        hash = 31 * hash + settings.q.hashCode()
        hash = 31 * hash + settings.filterTypes.hashCode()
        hash = 31 * hash + settings.bandEnabled.hashCode()
        return hash
    }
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
        // Bass Boost and Clarity belong to the FIR-owned effect stage below.
        if (!hasResponse) {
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
            }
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
    @Volatile private var settings = EqualizerSettings()
    private var sampleRate = 48_000
    private var channels = 2
    private data class DspRequest(
        val revision: Long,
        val engine: AudioEngineType,
        val sampleRate: Int,
        val channels: Int,
        val settings: EqualizerSettings,
    )
    private data class Prepared(val engine: RealtimeDspEngine?, val request: DspRequest)
    private fun newExecutor() = Executors.newSingleThreadExecutor { task ->
        Thread(task, "nothing-dsp-prepare").apply { isDaemon = true }
    }
    private fun newDebouncer() = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "nothing-dsp-debounce").apply { isDaemon = true }
    }
    private var prepareExecutor = newExecutor()
    private var debounceExecutor = newDebouncer()
    @Volatile private var preparation: java.util.concurrent.Future<*>? = null
    @Volatile private var prepared: Prepared? = null
    @Volatile private var active: Prepared? = null
    @Volatile private var generation = 0L
    @Volatile private var closed = false
    @Volatile private var formatConfigured = false
    private var hasProcessedAudio = false
    private var heavyFuture: ScheduledFuture<*>? = null


    private fun invalidatePreparation() {
        generation++
        preparation?.cancel(false)
        preparation = null
        prepared?.let { stale -> prepareExecutor.execute { stale.engine?.close() } }
        prepared = null
    }


    private fun cancelHeavySchedule() {
        heavyFuture?.cancel(false)
        heavyFuture = null
    }


    private fun matchesDesired(candidate: Prepared?): Boolean {
        val request = candidate?.request ?: return false
        return request.engine == settings.engine &&
            request.sampleRate == sampleRate &&
            request.channels == channels &&
            request.settings == settings
    }


    private fun needsHeavyPreparation(previous: EqualizerSettings, next: EqualizerSettings): Boolean {
        if (previous.engine != next.engine) return true
        if (next.engine == AudioEngineType.FIR_CONVOLUTION_ENGINE) {
            return previous.gains != next.gains ||
                previous.frequenciesHz != next.frequenciesHz ||
                previous.q != next.q ||
                previous.filterTypes != next.filterTypes ||
                previous.bandEnabled != next.bandEnabled
        }
        if (next.engine == AudioEngineType.FFMPEG_AUDIO_ENGINE) {
            return previous.bandEnabled != next.bandEnabled ||
                previous.filterTypes != next.filterTypes ||
                previous.loudnessEnabled != next.loudnessEnabled ||
                previous.clarityEnabled != next.clarityEnabled ||
                previous.dynamicBassEnabled != next.dynamicBassEnabled ||
                previous.compressorEnabled != next.compressorEnabled ||
                previous.limiterEnabled != next.limiterEnabled ||
                previous.enabled != next.enabled ||
                (previous.bassBoostDb == 0f) != (next.bassBoostDb == 0f) ||
                (previous.stereoWidth == 1f) != (next.stereoWidth == 1f)
        }
        return false
    }


    private fun appliedSettings(): EqualizerSettings = active?.request?.settings ?: settings


    private fun applyLiveSettings(next: EqualizerSettings) {
        if (needsHeavyPreparation(appliedSettings(), next)) {
            scheduleHeavyPreparation()
            return
        }
        active?.engine?.setSettings(next)
        active = active?.let { current -> current.copy(request = current.request.copy(settings = next)) }
        prepared?.let { current ->
            if (current.request.engine == next.engine) {
                current.engine?.setSettings(next)
                prepared = current.copy(request = current.request.copy(settings = next))
            }
        }
    }


    private fun scheduleHeavyPreparation() {
        if (closed || !formatConfigured) return
        heavyFuture?.cancel(false)
        heavyFuture = debounceExecutor.schedule({
            synchronized(this) {
                if (closed || !formatConfigured) return@synchronized
                heavyFuture = null
                if (matchesDesired(active) && prepared == null) return@synchronized
                if (matchesDesired(prepared)) return@synchronized
                invalidatePreparation()
                schedulePreparation(settings)
            }
        }, 40L, TimeUnit.MILLISECONDS)
    }


    private fun restoreDesiredEngine() {
        if (closed || !formatConfigured) return
        if (matchesDesired(active) || matchesDesired(prepared)) return
        if (preparation?.isDone == false || heavyFuture?.isDone == false) return
        scheduleHeavyPreparation()
    }

    private fun newEngine(type: AudioEngineType): RealtimeDspEngine? = when (type) {
        AudioEngineType.FFMPEG_AUDIO_ENGINE -> FfmpegNativeDspEngine()
        AudioEngineType.FIR_CONVOLUTION_ENGINE -> FirRealtimeDspEngine()
        AudioEngineType.FAUST_DSP_ENGINE -> FaustNativeDspEngine()
        AudioEngineType.SOTF_DSP_ENGINE -> SotfNativeDspEngine()
        else -> null
    }

    @Synchronized override fun configure(sampleRate: Int, channels: Int) {
        if (prepareExecutor.isShutdown) prepareExecutor = newExecutor()
        if (debounceExecutor.isShutdown) debounceExecutor = newDebouncer()
        closed = false
        val formatChanged = formatConfigured && (this.sampleRate != sampleRate || this.channels != channels)
        if (formatChanged) {
            cancelHeavySchedule()
            invalidatePreparation()
            active?.engine?.close()
            active = null
        }
        this.sampleRate = sampleRate
        this.channels = channels
        formatConfigured = true
        hasProcessedAudio = false
        // Media3 calls configure before it starts delivering PCM. Build the
        // first instance here so the first audio block is never unprocessed;
        // only subsequent engine switches are staged asynchronously.
        if (active == null) {
            val initial = newEngine(settings.engine)
            runCatching {
                initial?.configure(sampleRate, channels)
                initial?.setSettings(settings)
                initial?.let { DspRuntimeStatusRegistry.activate(settings.engine, it) }
                active = Prepared(initial, DspRequest(++generation, settings.engine, sampleRate, channels, settings))
            }.onFailure {
                initial?.close()
                DspRuntimeStatusRegistry.update(settings.engine, DspRuntimeState.ERROR, it.message ?: "Engine initialization failed")
            }
        } else if (!matchesDesired(active)) {
            scheduleHeavyPreparation()
        }
    }

    @Synchronized override fun setSettings(settings: EqualizerSettings) {
        val validationError = settings.runtimeValidationError(sampleRate)
        if (validationError != null) {
            cancelHeavySchedule()
            invalidatePreparation()
            DspRuntimeStatusRegistry.update(settings.engine, DspRuntimeState.ERROR, validationError)
            this.settings = settings.acceptedForRuntime(sampleRate)
            applyLiveSettings(this.settings)
            return
        }
        val previous = appliedSettings()
        this.settings = settings
        if (!formatConfigured || closed) return
        if (previous == settings && matchesDesired(active)) {
            cancelHeavySchedule()
            invalidatePreparation()
            return
        }
        if (previous == settings && (matchesDesired(prepared) || preparation?.isDone == false || heavyFuture?.isDone == false)) return
        if (!hasProcessedAudio && active?.request?.engine != settings.engine) {
            // The selected engine is normally changed before playback starts.
            // Finish that initial hand-off synchronously, before any PCM can
            // enter the old default engine; runtime switches remain staged.
            cancelHeavySchedule()
            invalidatePreparation()
            val replacement = newEngine(settings.engine)
            runCatching {
                replacement?.configure(sampleRate, channels)
                replacement?.setSettings(settings)
                replacement?.let { DspRuntimeStatusRegistry.activate(settings.engine, it) }
                val old = active
                active = Prepared(replacement, DspRequest(++generation, settings.engine, sampleRate, channels, settings))
                old?.engine?.close()
            }.onFailure {
                replacement?.close()
                DspRuntimeStatusRegistry.update(settings.engine, DspRuntimeState.ERROR, it.message ?: "Engine initialization failed")
            }
            return
        }
        if (needsHeavyPreparation(previous, settings) || active?.request?.engine != settings.engine) {
            scheduleHeavyPreparation()
            return
        }
        applyLiveSettings(settings)
    }

    @Synchronized private fun schedulePreparation(settings: EqualizerSettings) {
        if (closed) return
        val revision = generation + 1
        generation = revision
        val rate = sampleRate
        val count = channels
        preparation = prepareExecutor.submit {
            if (closed || revision != generation) return@submit
            val latest = synchronized(this) { this.settings }
            val engine = newEngine(latest.engine)
            val result = runCatching {
                engine?.configure(rate, count)
                engine?.setSettings(latest)
                Prepared(engine, DspRequest(revision, latest.engine, rate, count, latest))
            }.getOrElse {
                engine?.close()
                DspRuntimeStatusRegistry.update(latest.engine, DspRuntimeState.ERROR, it.message ?: "Engine preparation failed")
                return@submit
            }
            synchronized(this) {
                if (closed || revision != generation || result.request.sampleRate != sampleRate || result.request.channels != channels || result.request.engine != this.settings.engine) result.engine?.close()
                else if (needsHeavyPreparation(result.request.settings, this.settings)) {
                    result.engine?.close()
                    scheduleHeavyPreparation()
                } else {
                    if (result.request.settings != this.settings) result.engine?.setSettings(this.settings)
                    prepared?.engine?.close()
                    prepared = result.copy(request = result.request.copy(settings = this.settings))
                }
            }
        }
    }

    @Synchronized override fun process(input: FloatArray): FloatArray {
        // Only a reference swap happens at the PCM boundary. Engine creation,
        // FIR design and native configuration run on the preparation thread.
        // Never wait for the preparation worker from the PCM callback. The
        // initial instance is created during configure/setSettings before
        // playback starts; later changes keep the current instance until an
        // immutable prepared snapshot is ready at a block boundary.
        hasProcessedAudio = true
        val next = synchronized(this) {
            prepared?.takeIf {
                it.request.revision == generation &&
                    it.request.sampleRate == sampleRate &&
                    it.request.channels == channels &&
                    it.request.engine == settings.engine &&
                    it.request.settings == settings
            }?.also { prepared = null }
        }
        if (next != null) {
            val previous = active
            active = next
            next.engine?.let { DspRuntimeStatusRegistry.activate(next.request.engine, it) }
            if (previous != null) {
                val oldOutput = if (previous.request.settings.enabled) previous.engine?.process(input) ?: input.copyOf() else input.copyOf()
                val newOutput = if (next.request.settings.enabled) next.engine?.process(input) ?: input.copyOf() else input.copyOf()
                prepareExecutor.execute { previous.engine?.close() }
                if (oldOutput.size == input.size && newOutput.size == input.size) {
                    val alignedOld = alignLatency(oldOutput, previous.engine?.latencySamples() ?: 0, next.engine?.latencySamples() ?: 0)
                    return FloatArray(input.size) { index ->
                        val progress = (index / channels).toFloat() / (input.size / channels).coerceAtLeast(1)
                        alignedOld[index] * (1f - progress) + newOutput[index] * progress
                    }
                }
                return newOutput
            }
        }
        val current = active ?: return input.copyOf()
        if (!current.request.settings.enabled) return input.copyOf()
        return current.engine?.process(input) ?: input.copyOf()
    }

    @Synchronized override fun drain(): FloatArray = active?.engine?.drain() ?: floatArrayOf()


    @Synchronized override fun latencySamples(): Int = active?.engine?.latencySamples() ?: 0


    @Synchronized override fun reset() {
        active?.engine?.reset()
        restoreDesiredEngine()
    }


    override fun close() {
        val worker: java.util.concurrent.ExecutorService
        synchronized(this) {
            closed = true
            cancelHeavySchedule()
            invalidatePreparation()
            active?.engine?.close()
            active = null
            formatConfigured = false
            debounceExecutor.shutdownNow()
            worker = prepareExecutor
            worker.shutdown()
        }
        runCatching { worker.awaitTermination(500, TimeUnit.MILLISECONDS) }
        if (!worker.isTerminated) worker.shutdownNow()
    }


    private fun alignLatency(samples: FloatArray, fromLatency: Int, toLatency: Int): FloatArray {
        val delta = (toLatency - fromLatency).coerceAtLeast(0)
        if (delta == 0) return samples
        val shift = delta * channels
        if (shift >= samples.size) return FloatArray(samples.size)
        return FloatArray(samples.size) { index -> if (index < shift) 0f else samples[index - shift] }
    }
}

internal class FfmpegNativeDspEngine : RealtimeDspEngine {
    override val name = "FFmpeg Audio Engine"
    private var settings = EqualizerSettings()
    private var channels = 2
    private var sampleRate = 48_000
    private var graph = 0L
    private var graphSpec = ""
    private var reportedNative: Boolean? = null
    private var pendingOutput = FloatArray(0)
    private var latencyFilled = 0
    override fun configure(sampleRate: Int, channels: Int) {
        FfmpegNative.releaseFilterGraph(graph)
        graph = 0L
        this.sampleRate = sampleRate
        this.channels = channels.coerceIn(1, 2)
        reportedNative = null
        DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.UNAVAILABLE, "Native PCM processing has not started", this)
    }
    override fun setSettings(settings: EqualizerSettings) {
        val spec = if (settings.enabled) settings.toFfmpegFilterSpec(channels) else ""
        this.settings = settings
        if (!settings.enabled) {
            FfmpegNative.releaseFilterGraph(graph)
            graph = 0L
            graphSpec = ""
            pendingOutput = FloatArray(0)
            latencyFilled = 0
            return
        }
        if (graph != 0L && spec == graphSpec) {
            reportedNative = null
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "Independent libavfilter EQ and effects graph ready", this)
            return
        }
        if (graph != 0L && sameFfmpegTopology(graphSpec, spec) && FfmpegNative.updateFilterGraph(graph, settings, channels)) {
            graphSpec = spec
            reportedNative = null
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "Independent libavfilter EQ and effects graph ready", this)
            return
        }
        if (graph != 0L && sameFfmpegTopology(graphSpec, spec)) {
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ERROR, "FFmpeg rejected a live parameter update", this)
            return
        }
        FfmpegNative.releaseFilterGraph(graph)
        graph = runCatching {
            FfmpegNative.createFilterGraph(sampleRate, channels, spec)
        }.getOrElse {
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ERROR, it.message ?: "Unsupported FFmpeg filter", this)
            0L
        }
        graphSpec = if (graph != 0L) spec else ""
        pendingOutput = FloatArray(0)
        latencyFilled = 0
        reportedNative = null
        if (graph != 0L) {
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "Independent libavfilter EQ and effects graph ready", this)
        }
    }
    override fun process(input: FloatArray): FloatArray {
        val result = FfmpegNative.processFilterGraph(graph, input)
        val native = result != null
        if (reportedNative != native) {
            reportedNative = native
            DspRuntimeStatusRegistry.update(
                AudioEngineType.FFMPEG_AUDIO_ENGINE,
                if (native) DspRuntimeState.ACTIVE else DspRuntimeState.FALLBACK,
                if (native) "Independent libavfilter EQ and effects graph active" else "libavfilter unavailable; C++ gain compatibility mode",
                this,
            )
        }
        val processed = result ?: FfmpegNative.process(input, channels, if (settings.enabled) settings.preampDb else 0f, settings.limiterEnabled) ?: input
        return compensateDelay(processed, input.size)
    }


    private fun sameFfmpegTopology(previous: String, next: String): Boolean {
        if (previous.isBlank() || next.isBlank()) return false
        fun names(spec: String) = spec.split(';').map { it.substringBefore('(') }
        return names(previous) == names(next)
    }
    override fun drain(): FloatArray {
        val tail = FfmpegNative.drainFilterGraph(graph) ?: floatArrayOf()
        val combined = pendingOutput + tail
        pendingOutput = FloatArray(0)
        return combined
    }
    override fun latencySamples(): Int = if (settings.limiterEnabled) (sampleRate * .005f).toInt().coerceAtLeast(1) else 0
    override fun reset() {
        FfmpegNative.resetFilterGraph(graph)
        pendingOutput = FloatArray(0)
        latencyFilled = 0
    }
    override fun close() {
        FfmpegNative.releaseFilterGraph(graph)
        graph = 0L
        graphSpec = ""
        pendingOutput = FloatArray(0)
        DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.UNAVAILABLE, "FFmpeg engine released", this)
    }


    private fun compensateDelay(processed: FloatArray, expected: Int): FloatArray {
        pendingOutput += processed
        if (pendingOutput.size < expected) return FloatArray(expected)
        val output = pendingOutput.copyOf(expected)
        pendingOutput = pendingOutput.copyOfRange(expected, pendingOutput.size)
        return output
    }
}

internal fun EqualizerSettings.toFfmpegFilterSpec(channels: Int): String = buildList {
    fun stage(name: String, arguments: String) = add("$name($arguments)")
    stage("volume", "volume=${preampDb.coerceIn(-12f, 6f)}dB:precision=float")
    if (bassBoostDb != 0f) stage("bass", "g=${bassBoostDb.coerceIn(-12f, 12f)}:f=120:p=1")
    gains.indices.forEach { index ->
        if (!bandEnabled.getOrElse(index) { true }) return@forEach
        val frequency = frequenciesHz.getOrElse(index) { DEFAULT_FREQUENCIES_HZ[index] }.coerceIn(20f, 20_000f)
        val gain = (gains[index] * 12f).coerceIn(-12f, 12f)
        val qFactor = q.getOrElse(index) { 1f }.coerceIn(.1f, 10f)
        when (filterTypes.getOrElse(index) { ParametricFilterType.BELL }) {
            ParametricFilterType.LOW_SHELF -> stage("bass", "g=$gain:f=$frequency:width_type=q:w=$qFactor")
            ParametricFilterType.HIGH_SHELF -> stage("treble", "g=$gain:f=$frequency:width_type=q:w=$qFactor")
            ParametricFilterType.LOW_PASS -> stage("lowpass", "f=$frequency:width_type=q:width=$qFactor")
            ParametricFilterType.HIGH_PASS -> stage("highpass", "f=$frequency:width_type=q:width=$qFactor")
            ParametricFilterType.NOTCH -> stage("bandreject", "f=$frequency:width_type=q:w=$qFactor")
            else -> stage("equalizer", "f=$frequency:width_type=q:width=$qFactor:g=$gain")
        }
    }
    if (dynamicBassEnabled) stage("adynamicequalizer", "threshold=0.1:dfrequency=120:dqfactor=1:tfrequency=120:tqfactor=1:attack=20:release=200:ratio=1.5:range=6:mode=boostbelow:tftype=lowshelf")
    if (loudnessEnabled) {
        stage("bass", "g=3:f=100:p=1")
        stage("treble", "g=2:f=6000:p=1")
    }
    if (clarityEnabled) stage("treble", "g=2.5:f=4000:p=1")
    if (compressorEnabled) stage("acompressor", "threshold=${10.0.pow(compressorThresholdDb.toDouble() / 20.0)}:ratio=${compressorRatio.coerceIn(1f, 20f)}:attack=5:release=80:makeup=1")
    if (channels == 2 && stereoWidth != 1f) stage("extrastereo", "m=${stereoWidth.coerceIn(0f, 2f)}:c=1")
    if (limiterEnabled) stage("alimiter", "limit=0.891:attack=5:release=50:latency=0")
    stage("aformat", "sample_fmts=flt")
}.joinToString(";")

internal class FaustNativeDspEngine : RealtimeDspEngine {
    override val name = "FAUST DSP Engine"
    private var settings = EqualizerSettings()
    private var handle = 0L
    private var channels = 2
    private val ownedEffects = EngineOwnedEffects(applyEqBands = true)
    override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels.coerceIn(1, 2)
        FaustNative.release(handle)
        handle = FaustNative.create(sampleRate)
        ownedEffects.configure(sampleRate, this.channels)
        DspRuntimeStatusRegistry.update(
            AudioEngineType.FAUST_DSP_ENGINE,
            if (handle != 0L) DspRuntimeState.ACTIVE else DspRuntimeState.FALLBACK,
            if (handle != 0L) "Faust DSP owns EQ, effects, preamp and limiter" else "Faust native library unavailable; Faust-owned compatibility chain active",
            this,
        )
    }
    override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        ownedEffects.setSettings(settings)
        FaustNative.setParameters(handle, settings.preampDb, settings.limiterEnabled)
        FaustNative.setChain(handle, settings)
    }
    override fun process(input: FloatArray): FloatArray {
        FaustNative.process(handle, input, channels)?.let { return it }
        if (handle != 0L) {
            DspRuntimeStatusRegistry.update(AudioEngineType.FAUST_DSP_ENGINE, DspRuntimeState.FALLBACK, "Faust processing failed; Faust-owned compatibility chain active", this)
        }
        return ownedEffects.process(input)
    }
    override fun drain(): FloatArray = FaustNative.drain(handle, channels) ?: ownedEffects.drain()
    override fun latencySamples(): Int = if (handle != 0L) FaustNative.latencySamples(handle) else ownedEffects.latencySamples()
    override fun reset() { ownedEffects.reset(); FaustNative.reset(handle) }
    override fun close() {
        reset()
        FaustNative.release(handle)
        handle = 0L
        DspRuntimeStatusRegistry.update(AudioEngineType.FAUST_DSP_ENGINE, DspRuntimeState.UNAVAILABLE, "Native instance released", this)
    }
}

private class SotfNativeDspEngine : RealtimeDspEngine {
    override val name = "SotF DSP Engine"
    private var settings = EqualizerSettings()
    private var channels = 2
    private var rustHandle = 0L
    private var reportedFallback = false
    private var configurationError = false
    private val ownedEffects = EngineOwnedEffects(applyEqBands = true)
    @Synchronized override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels.coerceIn(1, 2)
        SotfRustNative.release(rustHandle)
        rustHandle = SotfRustNative.create(sampleRate, this.channels)
        reportedFallback = false
        ownedEffects.configure(sampleRate, this.channels)
        DspRuntimeStatusRegistry.update(
            AudioEngineType.SOTF_DSP_ENGINE,
            if (rustHandle != 0L) DspRuntimeState.ACTIVE else if (SotfRustNative.isLoaded()) DspRuntimeState.ERROR else DspRuntimeState.UNAVAILABLE,
            if (rustHandle != 0L) "Original SotF Rust plugins" else if (SotfRustNative.isLoaded()) "Rust engine initialization failed" else "Rust native library unavailable",
            this,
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
        ownedEffects.setSettings(settings)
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
        if (!SotfRustNative.setEq(rustHandle, bands, settings.bassBoostDb, settings.clarityEnabled)) {
            configurationError = true
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rejected the EQ filter chain", this)
        } else {
            configurationError = false
        }
    }
    @Synchronized override fun process(input: FloatArray): FloatArray {
        if (rustHandle != 0L) {
            SotfRustNative.process(rustHandle, input)?.let {
                if (configurationError) {
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rejected the EQ filter chain", this)
                    return it
                }
                if (reportedFallback) {
                    reportedFallback = false
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ACTIVE, "Original SotF Rust plugins", this)
                }
                return it
            }
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.FALLBACK, "SotF-owned compatibility chain after Rust processing error", this)
        }
        if (rustHandle == 0L && !reportedFallback) {
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.FALLBACK, "SotF-owned compatibility chain; SotF Rust unavailable", this)
        }
        return ownedEffects.process(input)
    }
    @Synchronized override fun drain(): FloatArray = if (rustHandle != 0L) floatArrayOf() else ownedEffects.drain()
    @Synchronized override fun latencySamples(): Int = if (rustHandle != 0L) 0 else ownedEffects.latencySamples()
    @Synchronized override fun reset() { SotfRustNative.reset(rustHandle); ownedEffects.reset() }
    @Synchronized override fun close() {
        SotfRustNative.release(rustHandle)
        rustHandle = 0L
        reportedFallback = false
        configurationError = false
        DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.UNAVAILABLE, "SotF engine released", this)
    }
}
