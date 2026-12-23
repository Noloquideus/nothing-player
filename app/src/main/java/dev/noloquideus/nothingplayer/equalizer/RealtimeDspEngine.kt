package dev.noloquideus.nothingplayer.equalizer

import dev.noloquideus.nothingplayer.equalizer.faust.FaustNative
import dev.noloquideus.nothingplayer.equalizer.ffmpeg.FfmpegNative
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.pow

enum class DspRuntimeState { IDLE, ACTIVE, FALLBACK, UNAVAILABLE, ERROR }

data class DspRuntimeStatus(
    val state: DspRuntimeState,
    val message: String,
)

/** Runtime truth shared by playback and the EQ screen. */
object DspRuntimeStatusRegistry {
    private val _statuses = MutableStateFlow(
        AudioEngineType.entries.associateWith { engine ->
            DspRuntimeStatus(
                DspRuntimeState.IDLE,
                "Waiting for audio",
            )
        },
    )
    val statuses: StateFlow<Map<AudioEngineType, DspRuntimeStatus>> = _statuses.asStateFlow()
    // Offline comparison uses independent instances; never change playback's registry.
    private val offlineStatusListener = ThreadLocal<((DspRuntimeStatus) -> Unit)?>()

    internal fun isOfflineDiagnostic(): Boolean = offlineStatusListener.get() != null

    internal fun <T> offlineDiagnostics(listener: (DspRuntimeStatus) -> Unit, block: () -> T): T {
        val previous = offlineStatusListener.get()
        offlineStatusListener.set(listener)
        return try { block() } finally {
            if (previous == null) offlineStatusListener.remove() else offlineStatusListener.set(previous)
        }
    }

    private val owners = mutableMapOf<AudioEngineType, Any>()
    private val activeOwners = mutableMapOf<AudioEngineType, Any>()
    private val instanceStatuses = java.util.IdentityHashMap<Any, DspRuntimeStatus>()

    /** Read this instance's status rather than the most recently active global backend. */
    @Synchronized internal fun instanceStatus(owner: Any): DspRuntimeStatus? =
        instanceStatuses[(owner as? ExclusiveEngine)?.statusOwner ?: owner]

    @Synchronized fun activate(engine: AudioEngineType, owner: Any) {
        // The router wraps engines to coordinate lifetime, but the delegate
        // publishes runtime status. Use the same identity for both paths.
        val token = (owner as? ExclusiveEngine)?.statusOwner ?: owner
        activeOwners[engine] = token
        owners[engine] = token
        instanceStatuses[token]?.let { _statuses.value = _statuses.value + (engine to it) }
    }

    @Synchronized fun update(engine: AudioEngineType, state: DspRuntimeState, message: String, owner: Any? = null) {
        val status = DspRuntimeStatus(state, message)
        offlineStatusListener.get()?.let { listener -> listener(status); return }
        if (owner != null) {
            val active = activeOwners[engine]
            val current = owners[engine]
            if (state == DspRuntimeState.IDLE) {
                instanceStatuses.remove(owner)
                if (active != null && active !== owner) return
                if (active == null && current != null && current !== owner) return
                owners.remove(engine)
                if (active === owner) activeOwners.remove(engine)
                else if (_statuses.value[engine]?.state == DspRuntimeState.ERROR) return
            } else {
                // A candidate may configure before the previous instance retires.
                // Cache its status but only publish it when the router activates it.
                instanceStatuses[owner] = status
                if (active != null && active !== owner) return
                owners[engine] = owner
            }
        }
        _statuses.value = _statuses.value + (engine to status)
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
    fun configurationAccepted(): Boolean = true
    fun process(input: FloatArray): FloatArray
    fun processInto(input: FloatArray, output: FloatArray): Int {
        val processed = process(input)
        val count = minOf(processed.size, output.size)
        processed.copyInto(output, endIndex = count)
        return count
    }
    fun pendingOutputSamples(): Int = 0
    fun drainPendingInto(output: FloatArray): Int = drainPendingInto(output, output.size)
    fun drainPendingInto(output: FloatArray, maxSamples: Int): Int = 0
    /** Flushes delayed samples after the input stream has reached EOS. */
    fun drain(): FloatArray = floatArrayOf()
    fun latencySamples(): Int = 0
    /** Conservative amplitude reserve of the actual prepared FIR kernel, excluding later DSP effects. */
    fun preparedFirHeadroomDb(): Float? = null
    fun gainReductionDb(): Float = Float.NaN
    fun activeFilterCount(): Int = 0
    fun fifoOccupancy(): Int = 0
    fun reset()
    override fun close() = reset()
}

internal class FirRealtimeDspEngine : RealtimeDspEngine {
    override val name: String = "FIR / Convolution Engine"
    private var channels = 2
    private var taps = floatArrayOf(1f)
    @Volatile private var preparedFirReserveDb = 0f
    private var fftConvolver: FirFftConvolver? = null
    private var externalStage: ImportedFirStage? = null
    private var configuredImpulse: ConvolutionImpulseResponse? = null
    private var externalError: String? = null
    private var processScratch = FloatArray(0)
    private var settings = EqualizerSettings()
    private var sampleRate = 48_000
    private var designSignature: Int? = null
    private var drained = false
    private val ownedEffects = EngineOwnedEffects(applyEqBands = false)

    override fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels
        taps = FirDesigner.design(settings, this.sampleRate)
        updatePreparedHeadroom()
        fftConvolver = if (taps.size > 1) FirFftConvolver(taps, this.channels) else null
        designSignature = impulseSignature(settings, this.sampleRate)
        configureExternal()
        drained = false
        ownedEffects.configure(this.sampleRate, this.channels)
        publishStatus()
    }

    override fun setSettings(settings: EqualizerSettings) {
        val signature = impulseSignature(settings, sampleRate)
        this.settings = settings
        ownedEffects.setSettings(settings)
        val requestedImpulse = settings.externalImpulse.takeIf { settings.enabled }
        if (configuredImpulse !== requestedImpulse) configureExternal()
        publishStatus()
        if (signature == designSignature) return
        designSignature = signature
        taps = FirDesigner.design(settings, sampleRate)
        updatePreparedHeadroom()
        fftConvolver = if (taps.size > 1) FirFftConvolver(taps, channels) else null
        drained = false
    }

    @Synchronized override fun process(input: FloatArray): FloatArray {
        drained = false
        if (processScratch.size < input.size) {
            processScratch = FloatArray(input.size)
            DspPerformanceMonitor.recordAllocation()
        }
        processInto(input, processScratch)
        return processScratch.copyOf(input.size)
    }


    @Synchronized override fun processInto(input: FloatArray, output: FloatArray): Int {
        drained = false
        if (!settings.enabled) {
            input.copyInto(output)
            return input.size
        }
        require(input.size <= output.size && input.size % channels == 0)
        // Both convolution stages and their owned effects operate in-place in
        // the caller's PCM workspace. Its unused capacity is not audio.
        convolveInto(input, output)
        externalStage?.processInto(output, output, input.size)
        return ownedEffects.processInto(output, output, input.size)
    }


    @Synchronized override fun drain(): FloatArray {
        if (drained || !settings.enabled) return floatArrayOf()
        drained = true
        val tailFrames = (taps.size - 1).coerceAtLeast(0)
        val firTail = if (tailFrames == 0) floatArrayOf() else convolve(FloatArray(tailFrames * channels))
        val external = externalStage
        val convolvedTail = if (firTail.isEmpty()) firTail else external?.process(firTail) ?: firTail
        val firstTail = if (convolvedTail.isEmpty()) floatArrayOf() else ownedEffects.process(convolvedTail)
        val secondTail = if (external == null || external.tailFrames == 0) floatArrayOf()
            else ownedEffects.process(external.process(FloatArray(external.tailFrames * channels)))
        return firstTail + secondTail + ownedEffects.drain()
    }


    override fun latencySamples(): Int = if (!settings.enabled) 0 else ((taps.size - 1) / 2) + ownedEffects.latencySamples()
    override fun preparedFirHeadroomDb(): Float = preparedFirReserveDb
    override fun gainReductionDb(): Float = ownedEffects.gainReductionDb()
    override fun activeFilterCount(): Int = ownedEffects.activeFilters()


    override fun reset() {
        fftConvolver?.reset()
        externalStage?.reset()
        ownedEffects.reset()
        drained = false
    }


    private fun updatePreparedHeadroom() {
        // Bound for the installed, windowed EQ FIR. Imported taps from
        // ConvolutionWav.forPlayback are normalized after resampling to L1 <= 1,
        // so their attenuation cannot increase this worst-case amplitude gain.
        val bound = taps.sumOf { kotlin.math.abs(it.toDouble()) }
        preparedFirReserveDb = (20.0 * kotlin.math.log10(bound.coerceAtLeast(1.0))).toFloat()
    }

    private fun configureExternal() {
        configuredImpulse = settings.externalImpulse.takeIf { settings.enabled }
        externalError = null
        externalStage = configuredImpulse?.let { response ->
            runCatching { ImportedFirStage(ConvolutionWav.forPlayback(response, sampleRate, channels)) }
                .onFailure { externalError = it.message ?: "Impulse is incompatible with this output" }
                .getOrNull()
        }
        drained = false
    }

    private fun publishStatus() {
        val error = externalError
        val stage = externalStage
        val message = when {
            error != null -> "External impulse bypassed: $error"
            stage != null -> "External impulse active: ${sampleRate} Hz, ${stage.tailFrames + 1} taps"
            else -> "FIR convolution engine ready"
        }
        DspRuntimeStatusRegistry.update(
            AudioEngineType.FIR_CONVOLUTION_ENGINE,
            if (error == null) DspRuntimeState.ACTIVE else DspRuntimeState.FALLBACK, message, this,
        )
    }

    private fun convolve(input: FloatArray): FloatArray {
        if (taps.size == 1) return input
        val output = FloatArray(input.size)
        convolveInto(input, output)
        return output
    }

    private fun convolveInto(input: FloatArray, output: FloatArray) {
        val fft = fftConvolver
        if (fft == null) input.copyInto(output)
        else fft.processInto(input, output)
    }

    override fun close() {
        reset()
        DspRuntimeStatusRegistry.update(AudioEngineType.FIR_CONVOLUTION_ENGINE, DspRuntimeState.IDLE, "FIR engine released", this)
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

internal object FirDesigner {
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

internal class NothingDspEngine : RealtimeDspEngine {
    override val name: String = "Nothing DSP"
    private val ownedEffects = EngineOwnedEffects(applyEqBands = true)
    private var settings = EqualizerSettings()
    private var processScratch = FloatArray(0)


    override fun configure(sampleRate: Int, channels: Int) {
        ownedEffects.configure(sampleRate, channels)
        DspRuntimeStatusRegistry.update(AudioEngineType.NOTHING_DSP, DspRuntimeState.ACTIVE, "Nothing DSP ready", this)
    }


    override fun setSettings(settings: EqualizerSettings) {
        this.settings = settings
        ownedEffects.setSettings(settings)
        DspRuntimeStatusRegistry.update(AudioEngineType.NOTHING_DSP, DspRuntimeState.ACTIVE, "Nothing DSP ready", this)
    }


    override fun process(input: FloatArray): FloatArray {
        if (processScratch.size < input.size) {
            processScratch = FloatArray(input.size)
            DspPerformanceMonitor.recordAllocation()
        }
        processInto(input, processScratch)
        return processScratch.copyOf(input.size)
    }


    override fun processInto(input: FloatArray, output: FloatArray): Int {
        if (!settings.enabled) {
            input.copyInto(output)
            return input.size
        }
        return ownedEffects.processInto(input, output)
    }


    override fun drain(): FloatArray = if (!settings.enabled) floatArrayOf() else ownedEffects.drain()


    override fun latencySamples(): Int = if (!settings.enabled) 0 else ownedEffects.latencySamples()


    override fun gainReductionDb(): Float = if (!settings.enabled) Float.NaN else ownedEffects.gainReductionDb()
    override fun activeFilterCount(): Int = if (!settings.enabled) 0 else ownedEffects.activeFilters()


    override fun reset() {
        ownedEffects.reset()
    }


    override fun close() {
        reset()
        DspRuntimeStatusRegistry.update(AudioEngineType.NOTHING_DSP, DspRuntimeState.IDLE, "Nothing DSP released", this)
    }
}


private class SampleRing(capacity: Int) {
    private val data = FloatArray(capacity.coerceAtLeast(1))
    private var start = 0
    private var size = 0


    fun clear() {
        start = 0
        size = 0
    }


    fun append(samples: FloatArray) {
        for (sample in samples) {
            if (size < data.size) {
                data[(start + size) % data.size] = sample
                size++
            } else {
                data[start] = sample
                start = (start + 1) % data.size
            }
        }
    }


    fun snapshot(): FloatArray {
        val out = FloatArray(size)
        snapshotInto(out)
        return out
    }


    fun snapshotInto(dest: FloatArray): Int {
        val count = size.coerceAtMost(dest.size)
        for (index in 0 until count) dest[index] = data[(start + index) % data.size]
        return count
    }


    fun length(): Int = size


    fun tail(count: Int): FloatArray {
        val take = count.coerceAtMost(size).coerceAtLeast(0)
        val out = FloatArray(take)
        val offset = size - take
        for (index in 0 until take) out[index] = data[(start + offset + index) % data.size]
        return out
    }
}


internal class PcmFifo(capacity: Int = 8_192, private val maxSamples: Int = 384_000) {
    private var data = FloatArray(capacity.coerceAtLeast(1).coerceAtMost(maxSamples.coerceAtLeast(1)))
    private var start = 0
    private var size = 0


    fun available(): Int = size


    var producedFrames: Long = 0
        private set


    fun startFrame(channels: Int): Long = producedFrames - available() / channels.coerceAtLeast(1)


    fun write(samples: FloatArray, channels: Int = 2, count: Int = samples.size): Boolean {
        if (count <= 0) return true
        if (size + count > maxSamples) return false
        return writeFrom(samples, count, channels) == count
    }


    fun writeFrom(samples: FloatArray, count: Int = samples.size, channels: Int = 2): Int {
        if (count <= 0) return 0
        val width = channels.coerceAtLeast(1)
        val room = (maxSamples - size).coerceAtLeast(0)
        val raw = minOf(count, samples.size, room)
        val accepted = if (count % width == 0) raw - (raw % width) else raw
        if (accepted <= 0) return 0
        ensure(size + accepted)
        for (index in 0 until accepted) {
            data[(start + size) % data.size] = samples[index]
            size++
        }
        producedFrames += accepted / width
        return accepted
    }


    fun read(count: Int): FloatArray {
        val take = count.coerceAtMost(size).coerceAtLeast(0)
        val out = FloatArray(take)
        readInto(out, take)
        return out
    }


    fun readInto(dest: FloatArray, count: Int): Int = readInto(dest, 0, count)


    fun readInto(dest: FloatArray, offset: Int, count: Int): Int {
        val take = count.coerceAtMost(size).coerceAtMost((dest.size - offset).coerceAtLeast(0)).coerceAtLeast(0)
        for (index in 0 until take) dest[offset + index] = data[(start + index) % data.size]
        start = if (data.isEmpty()) 0 else (start + take) % data.size
        size -= take
        return take
    }


    fun drain(): FloatArray = read(size)


    fun clear() {
        start = 0
        size = 0
        producedFrames = 0
    }


    private fun ensure(needed: Int) {
        if (needed <= data.size) return
        var nextSize = data.size.coerceAtLeast(1)
        while (nextSize < needed) nextSize = (nextSize * 2).coerceAtMost(maxSamples)
        val next = FloatArray(nextSize)
        for (index in 0 until size) next[index] = data[(start + index) % data.size]
        data = next
        start = 0
    }
}


internal class ExclusiveEngine(private val delegate: RealtimeDspEngine) : RealtimeDspEngine {
    private val closed = AtomicBoolean(false)
    internal val statusOwner: Any get() = delegate
    override val name: String get() = delegate.name


    override fun configure(sampleRate: Int, channels: Int) = delegate.configure(sampleRate, channels)


    override fun setSettings(settings: EqualizerSettings) = delegate.setSettings(settings)


    override fun configurationAccepted(): Boolean = delegate.configurationAccepted()


    override fun process(input: FloatArray): FloatArray = delegate.process(input)


    override fun processInto(input: FloatArray, output: FloatArray): Int = delegate.processInto(input, output)


    override fun pendingOutputSamples(): Int = delegate.pendingOutputSamples()


    override fun drainPendingInto(output: FloatArray): Int = delegate.drainPendingInto(output)
    override fun drainPendingInto(output: FloatArray, maxSamples: Int): Int = delegate.drainPendingInto(output, maxSamples)


    override fun drain(): FloatArray = delegate.drain()


    override fun latencySamples(): Int = delegate.latencySamples()

    override fun preparedFirHeadroomDb(): Float? = delegate.preparedFirHeadroomDb()


    override fun gainReductionDb(): Float = delegate.gainReductionDb()


    override fun activeFilterCount(): Int = delegate.activeFilterCount()


    override fun fifoOccupancy(): Int = delegate.fifoOccupancy()


    override fun reset() = delegate.reset()


    override fun close() {
        if (closed.compareAndSet(false, true)) delegate.close()
    }
}


internal data class DspPathSnapshot(
    val engine: AudioEngineType,
    val enabled: Boolean,
    val preampDb: Float,
    val status: DspRuntimeStatus?,
    val transitioning: Boolean,
)

/** Gain safety must observe the actually installed DSP and both sides of an engine transition. */
internal data class DspGainConfiguration(
    val current: EqualizerSettings? = null,
    val previous: EqualizerSettings? = null,
    val currentFirDb: Float? = null,
    val previousFirDb: Float? = null,
    val rate: Int = 0,
    val settled: Boolean = false,
)

internal class NativeRealtimeDspRouter(
    private val ownership: PcmOwnership = PcmOwnerCoordinator,
    private val publishGlobalStatus: Boolean = true,
) : RealtimeDspEngine {
    private fun activateStatus(engine: AudioEngineType, owner: Any) {
        if (publishGlobalStatus) DspRuntimeStatusRegistry.activate(engine, owner)
    }
    private fun publishStatus(engine: AudioEngineType, state: DspRuntimeState, message: String) {
        if (publishGlobalStatus) DspRuntimeStatusRegistry.update(engine, state, message)
    }

    /** Optional playback gate; offline renderers leave it unset. A queued DSP setting is not
     * consumed until the upstream gain processor has accepted the corresponding safety cap. */
    @Volatile internal var settingsReadyForAudio: ((EqualizerSettings) -> Boolean)? = null
    private var lastGainConfiguration = DspGainConfiguration()
    /** Called by the pre-DSP PCM thread. No coefficient rebuild or waiting for the worker. */
    internal fun gainConfiguration(): DspGainConfiguration {
        val current = active
        val fading = transition?.previous
        val currentSettings = current?.request?.settings
        val previousSettings = fading?.request?.settings
        val currentFir = current?.engine?.preparedFirHeadroomDb()
        val previousFir = fading?.engine?.preparedFirHeadroomDb()
        val rate = current?.request?.sampleRate ?: 0
        val settled = formatConfigured && !closed && currentSettings != null && fading == null &&
            settingsRef.get() == null && currentSettings == settings
        val cached = lastGainConfiguration
        if (cached.current === currentSettings && cached.previous === previousSettings && cached.currentFirDb == currentFir &&
            cached.previousFirDb == previousFir && cached.rate == rate && cached.settled == settled) return cached
        return DspGainConfiguration(currentSettings, previousSettings, currentFir, previousFir, rate, settled)
            .also { lastGainConfiguration = it }
    }

    /** Primary player telemetry. Does not report a separately configured overlap router as this engine. */
    internal fun signalPathSnapshot(): DspPathSnapshot? {
        val installed = active ?: return null
        if (!formatConfigured || closed) return null
        val engine = installed.request.engine
        val status = when {
            installed.engine != null -> DspRuntimeStatusRegistry.instanceStatus(installed.engine)
            engine == AudioEngineType.ANDROID_AUDIO_FX && ownership.ownsAudioFx() && ownership.audioFxReady ->
                DspRuntimeStatusRegistry.statuses.value[engine]
            else -> null
        }
        // A null software engine represents an unavailable/bypassed configuration,
        // never a successfully running DSP.
        if (installed.engine == null && status == null) return null
        return DspPathSnapshot(engine, installed.request.settings.enabled, installed.request.settings.preampDb,
            status, transition != null)
    }
    override val name: String = "Native DSP router"
    @Volatile private var rawSettings = EqualizerSettings()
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
    private data class Prepared(
        val engine: RealtimeDspEngine?,
        val request: DspRequest,
        val warmed: FloatArray = floatArrayOf(),
        val historySerial: Long = 0L,
        val processedEnabled: Boolean = false,
        val warmedSamples: Long = 0L,
        val catchUpAttempts: Int = 0,
        val catchUpRounds: Int = 0,
        val warmedOnce: Boolean = false,
    )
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
    private var pcmHistory = SampleRing(4_096 * 2)
    private var outputHistory = SampleRing(4_096 * 2)
    @Volatile private var transition: Transition? = null
    private var outputAlign: FrameDelay? = null
    private var outputAlignFrames = 0
    private var drained = false
    private var historySerial = 0L
    private var pendingOutput = FloatArray(0)
    private var catchUpRevision = 0L
    private var disabledHoldFrames = 0
    private var historySamples = 0L
    private var latencyBudgetFrames = 0
    private var recovery: Prepared? = null
    private var catchUpStartedNs = 0L
    private var pendingLiveApply = false
    private var skipActiveFrames = 0
    @Volatile private var publishedLatencySamples = 0
    @Volatile private var publishedFilterCount = 0
    @Volatile private var publishedGainReductionDb = Float.NaN
    @Volatile internal var lostOutputSamples = 0
    internal var transitionFifoMaxSamples = 384_000
    internal var maxCatchUpRounds = 64
    internal var catchUpDeadlineMs = 1_500L
    internal var catchUpNowNs: () -> Long = { System.nanoTime() }
    internal var engineFactory: ((AudioEngineType) -> RealtimeDspEngine?)? = null
    private val settingsRef = java.util.concurrent.atomic.AtomicReference<EqualizerSettings?>(null)
    private val historyLock = Any()
    private var historyCopy = FloatArray(0)
    @Volatile private var resetPending = false
    private var oldScratch = FloatArray(0)
    private var newScratch = FloatArray(0)
    private var mixScratch = FloatArray(0)
    private var concatScratch = FloatArray(0)
    private var oldConcatScratch = FloatArray(0)
    private var newConcatScratch = FloatArray(0)
    private var processScratch = FloatArray(0)
    private var oldCountedScratch = FloatArray(0)
    private var newCountedScratch = FloatArray(0)
    private var delayCountedScratch = FloatArray(0)
    private var fifoChunkScratch = FloatArray(0)
    private var pendingScratch = FloatArray(0)


    private data class Transition(
        val previous: Prepared,
        val oldDelay: FrameDelay,
        val newDelay: FrameDelay,
        val totalFrames: Int,
        var elapsedFrames: Int = 0,
        var warmupFrames: Int = 0,
        var holdDelayFrames: Int = 0,
        var nextFrame: Long = 0L,
        val oldFifo: PcmFifo = PcmFifo(),
        val newFifo: PcmFifo = PcmFifo(),
        val warmupHold: PcmFifo = PcmFifo(),
        val oldAlign: FrameDelay? = null,
        var pendingOld: FloatArray = floatArrayOf(),
        var pendingNew: FloatArray = floatArrayOf(),
    )


    private class FrameDelay(private val channels: Int, delayFrames: Int) {
        val delayFrames = delayFrames.coerceAtLeast(0)
        private val delay = delayFrames
        private val buffer = FloatArray(delay * channels)
        private var outputScratch = FloatArray(0)
        private var index = 0


        var lastCount = 0
            private set


        fun process(input: FloatArray, count: Int = input.size): FloatArray {
            lastCount = count
            if (delay == 0) {
                if (count == input.size) return input
                if (outputScratch.size < count) outputScratch = FloatArray(count)
                input.copyInto(outputScratch, endIndex = count)
                return outputScratch
            }
            if (outputScratch.size < count) outputScratch = FloatArray(count)
            val output = outputScratch
            val frames = count / channels
            for (frame in 0 until frames) {
                for (channel in 0 until channels) {
                    val sampleIndex = frame * channels + channel
                    val bufferIndex = index * channels + channel
                    output[sampleIndex] = buffer[bufferIndex]
                    buffer[bufferIndex] = input[sampleIndex]
                }
                index = (index + 1) % delay
            }
            return output
        }


        fun unplayed(): FloatArray {
            if (delay == 0) return floatArrayOf()
            val out = FloatArray(delay * channels)
            for (frame in 0 until delay) {
                val source = (index + frame) % delay
                for (channel in 0 until channels) {
                    out[frame * channels + channel] = buffer[source * channels + channel]
                }
            }
            return out
        }


        fun preload(samples: FloatArray) {
            if (delay == 0 || samples.isEmpty()) return
            val needed = delay * channels
            val source = if (samples.size >= needed) samples.copyOfRange(samples.size - needed, samples.size) else FloatArray(needed - samples.size) + samples
            source.copyInto(buffer)
            index = 0
        }


        fun drain(): FloatArray {
            if (delay == 0) return floatArrayOf()
            return process(FloatArray(delay * channels))
        }
    }


    private fun invalidatePreparation() {
        generation++
        catchUpRevision = 0L
        catchUpStartedNs = 0L
        pendingLiveApply = false
        preparation?.cancel(false)
        preparation = null
        prepared?.let { stale -> retire(stale.engine) }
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
        if (previous.enabled != next.enabled || previous.limiterEnabled != next.limiterEnabled) return true
        if (next.engine == AudioEngineType.FIR_CONVOLUTION_ENGINE) {
            return previous.externalImpulse !== next.externalImpulse ||
                previous.gains != next.gains ||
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
        pendingLiveApply = true
        val candidate = prepared
        if (candidate != null && candidate.request.engine == next.engine && candidate.engine != null) {
            if (catchUpRevision != 0L) return
            val revision = candidate.request.revision
            val engine = candidate.engine
            catchUpRevision = revision
            retireSubmit {
                val accepted = synchronized(engine) {
                    engine.setSettings(next)
                    engine.configurationAccepted()
                }
                synchronized(this) {
                    if (catchUpRevision == revision) catchUpRevision = 0L
                    val current = prepared
                    if (accepted && current != null && current.request.revision == revision && this.settings == next) {
                        prepared = current.copy(request = current.request.copy(settings = next))
                    } else if (!accepted) {
                        scheduleHeavyPreparation()
                    }
                }
            }
        }
    }


    private fun applyPendingLiveSettings() {
        if (!pendingLiveApply) return
        pendingLiveApply = false
        val next = settings
        if (needsHeavyPreparation(appliedSettings(), next)) {
            scheduleHeavyPreparation()
            return
        }
        active?.engine?.setSettings(next)
        if (active?.engine?.configurationAccepted() == false) {
            scheduleHeavyPreparation()
            return
        }
        active = active?.let { current -> current.copy(request = current.request.copy(settings = next)) }
        publishTelemetry()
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

    private fun newEngine(type: AudioEngineType): RealtimeDspEngine? {
        val created = engineFactory?.invoke(type) ?: when (type) {
            AudioEngineType.NOTHING_DSP -> NothingDspEngine()
            AudioEngineType.FFMPEG_AUDIO_ENGINE -> FfmpegNativeDspEngine()
            AudioEngineType.FIR_CONVOLUTION_ENGINE -> FirRealtimeDspEngine()
            AudioEngineType.FAUST_DSP_ENGINE -> FaustNativeDspEngine()
            AudioEngineType.SOTF_DSP_ENGINE -> SotfNativeDspEngine()
            else -> null
        }
        return created?.let { ExclusiveEngine(it) }
    }


    private fun publishTelemetry() {
        publishedLatencySamples = (active?.let { appliedLatency(it) } ?: 0) + outputAlignFrames
        publishedFilterCount = active?.engine?.activeFilterCount() ?: 0
        val current = active
        publishedGainReductionDb = if (current == null || !current.request.settings.enabled) Float.NaN else current.engine?.gainReductionDb() ?: Float.NaN
    }


    private fun retire(engine: RealtimeDspEngine?) {
        engine ?: return
        retireSubmit { runCatching { engine.close() } }
    }


    private fun retireSubmit(task: () -> Unit) {
        try {
            prepareExecutor.execute(task)
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            task()
        }
    }


    private fun effectiveSettings(): EqualizerSettings = rawSettings.acceptedForRuntime(sampleRate)


    private fun clearHistories() {
        pcmHistory.clear()
        outputHistory.clear()
        outputAlign = null
        outputAlignFrames = 0
        pendingOutput = FloatArray(0)
        drained = false
        historySerial = 0L
        historySamples = 0L
        disabledHoldFrames = 0
        latencyBudgetFrames = 0
        skipActiveFrames = 0
        pendingLiveApply = false
        catchUpStartedNs = 0L
        lostOutputSamples = 0
    }


    private fun acceptPrepared(candidate: Prepared): Boolean {
        if (candidate.engine?.configurationAccepted() == false) {
            retire(candidate.engine)
            ownership.markFailed()
            publishStatus(candidate.request.engine, DspRuntimeState.ERROR, "Engine rejected the requested configuration")
            return false
        }
        return true
    }

    private fun installEngineBeforeAudio() {
        val desired: EqualizerSettings
        val rate: Int
        val count: Int
        val previous: Prepared?
        val startedGeneration: Long
        synchronized(this) {
            applyQueuedSettings()
            if (closed || hasProcessedAudio || !formatConfigured) return
            if (active?.request?.engine == settings.engine && active?.request?.sampleRate == sampleRate && active?.request?.channels == channels && active?.request?.settings == settings) return
            desired = settings
            rate = sampleRate
            count = channels
            previous = active
            startedGeneration = generation
            active = null
        }
        val replacement = newEngine(desired.engine)
        val installed = runCatching {
            replacement?.configure(rate, count)
            replacement?.setSettings(desired)
            Prepared(replacement, DspRequest(0L, desired.engine, rate, count, desired))
        }.getOrElse {
            retire(replacement)
            publishStatus(desired.engine, DspRuntimeState.ERROR, it.message ?: "Engine initialization failed")
            null
        }
        synchronized(this) {
            if (installed == null || closed || hasProcessedAudio || settings != desired || sampleRate != rate || channels != count) {
                if (replacement !== previous?.engine) retire(replacement)
                restorePreviousBeforeAudio(previous, startedGeneration)
                return
            }
            val next = installed.copy(request = installed.request.copy(revision = ++generation))
            if (!acceptPrepared(next)) {
                active = Prepared(null, next.request)
                retire(previous?.engine)
                publishTelemetry()
                return
            }
            replacement?.let { activateStatus(desired.engine, it) }
            active = next
            markOwner(desired.engine)
            publishTelemetry()
        }
        if (previous?.engine !== replacement) retire(previous?.engine)
    }


    private fun restorePreviousBeforeAudio(previous: Prepared?, startedGeneration: Long) {
        if (previous == null) return
        if (closed) {
            retire(previous.engine)
            publishTelemetry()
            return
        }
        if (active != null) {
            if (active?.engine !== previous.engine) retire(previous.engine)
            return
        }
        val compatible = previous.request.sampleRate == sampleRate && previous.request.channels == channels
        val current = generation == startedGeneration && previous.request.revision == generation
        if (!compatible || !current) {
            retire(previous.engine)
            publishTelemetry()
            return
        }
        active = previous
        previous.engine?.let { activateStatus(previous.request.engine, it) }
        markOwner(previous.request.engine)
        publishTelemetry()
    }


    override fun configure(sampleRate: Int, channels: Int) {
        val retiring = ArrayList<RealtimeDspEngine>(3)
        var createInitial = false
        var rate = sampleRate
        var count = channels
        var desired = settings
        var startedGeneration = 0L
        synchronized(this) {
            applyQueuedSettings()
            if (prepareExecutor.isShutdown) prepareExecutor = newExecutor()
            if (debounceExecutor.isShutdown) debounceExecutor = newDebouncer()
            closed = false
            val formatChanged = formatConfigured && (this.sampleRate != sampleRate || this.channels != channels)
            if (formatChanged) {
                cancelHeavySchedule()
                invalidatePreparation()
                transition?.previous?.engine?.let { retiring += it }
                transition = null
                recovery?.engine?.let { retiring += it }
                recovery = null
                active?.engine?.let { retiring += it }
                active = null
                clearHistories()
            }
            this.sampleRate = sampleRate
            this.channels = channels
            if (formatChanged || !formatConfigured) {
                pcmHistory = SampleRing(4_096 * channels.coerceAtLeast(1))
                outputHistory = SampleRing(4_096 * channels.coerceAtLeast(1))
            }
            formatConfigured = true
            hasProcessedAudio = false
            this.settings = effectiveSettings()
            rate = this.sampleRate
            count = this.channels
            desired = this.settings
            createInitial = active == null
            startedGeneration = generation
            if (!createInitial && !matchesDesired(active)) scheduleHeavyPreparation()
            publishTelemetry()
        }
        retiring.forEach { retire(it) }
        if (!createInitial) return
        val initial = newEngine(desired.engine)
        runCatching {
            initial?.configure(rate, count)
            initial?.setSettings(desired)
            val candidate = Prepared(initial, DspRequest(0L, desired.engine, rate, count, desired))
            synchronized(this) {
                if (closed || active != null || generation != startedGeneration || this.sampleRate != rate || this.channels != count || settings != desired) {
                    retire(initial)
                    if (!closed && active == null) scheduleHeavyPreparation()
                    return@synchronized
                }
                val prepared = candidate.copy(request = candidate.request.copy(revision = ++generation))
                if (!acceptPrepared(prepared)) {
                    active = Prepared(null, prepared.request)
                    publishTelemetry()
                    return@synchronized
                }
                initial?.let { activateStatus(desired.engine, it) }
                active = prepared
                markOwner(desired.engine)
                publishTelemetry()
            }
        }.onFailure {
            retire(initial)
            publishStatus(desired.engine, DspRuntimeState.ERROR, it.message ?: "Engine initialization failed")
        }
    }

    override fun setSettings(settings: EqualizerSettings) {
        settingsRef.set(settings)
    }


    override fun latencySamples(): Int = publishedLatencySamples


    private fun applyQueuedSettings() {
        val next = settingsRef.get() ?: return
        if (settingsReadyForAudio?.invoke(next) == false) return
        if (settingsRef.compareAndSet(next, null)) applySettingsNow(next)
    }


    private fun applySettingsNow(settings: EqualizerSettings) {
        rawSettings = settings
        ownership.request(settings.engine)
        val validationError = settings.structureValidationError(settings.engine.maxFilters)
        if (validationError != null) {
            cancelHeavySchedule()
            invalidatePreparation()
            publishStatus(settings.engine, DspRuntimeState.ERROR, validationError)
            this.settings = effectiveSettings()
            applyLiveSettings(this.settings)
            return
        }
        val previous = appliedSettings()
        this.settings = effectiveSettings()
        if (!formatConfigured || closed) return
        if (!hasProcessedAudio) return
        if (previous == this.settings && matchesDesired(active)) {
            cancelHeavySchedule()
            invalidatePreparation()
            return
        }
        if (previous == this.settings && (matchesDesired(prepared) || preparation?.isDone == false || heavyFuture?.isDone == false)) return
        if (!this.settings.enabled && active?.request?.engine == this.settings.engine) {
            cancelHeavySchedule()
            invalidatePreparation()
            val fading = transition
            if (fading != null) {
                pendingOutput += collectTransitionOutput(fading)
                outputAlign = fading.newDelay
                outputAlignFrames = fading.newDelay.delayFrames
                retire(fading.previous.engine)
                transition = null
            }
            val current = active
            if (current != null) {
                active = current.copy(request = current.request.copy(settings = this.settings), processedEnabled = false)
            }
            return
        }
        if (needsHeavyPreparation(previous, this.settings) || active?.request?.engine != this.settings.engine) {
            scheduleHeavyPreparation()
            return
        }
        applyLiveSettings(this.settings)
    }

    @Synchronized private fun schedulePreparation(settings: EqualizerSettings) {
        if (closed) return
        val revision = generation + 1
        generation = revision
        catchUpStartedNs = catchUpNowNs()
        val rate = sampleRate
        val count = channels
        preparation = prepareExecutor.submit {
            if (closed || revision != generation) return@submit
            val latest = synchronized(this) { this.settings }
            val snapshot = captureHistorySnapshot()
            val engine = newEngine(latest.engine)
            val prepareStarted = System.nanoTime()
            val result = runCatching {
                engine?.configure(rate, count)
                engine?.setSettings(latest)
                if (engine?.configurationAccepted() == false) {
                    engine.close()
                    ownership.markFailed()
                    publishStatus(latest.engine, DspRuntimeState.ERROR, "Engine rejected the requested configuration")
                    return@submit
                }
                val history = snapshot.first
                val skipWarmup = engine == null || !latest.enabled
                val warmed = if (skipWarmup || history.isEmpty()) floatArrayOf() else synchronized(engine!!) { engine.process(history) }
                Prepared(
                    engine,
                    DspRequest(revision, latest.engine, rate, count, latest),
                    warmed,
                    snapshot.second,
                    warmedSamples = snapshot.third,
                    warmedOnce = !skipWarmup,
                )
            }.onSuccess {
                DspPerformanceMonitor.recordPrepare(System.nanoTime() - prepareStarted)
            }.getOrElse {
                engine?.close()
                ownership.markFailed()
                publishStatus(latest.engine, DspRuntimeState.ERROR, it.message ?: "Engine preparation failed")
                return@submit
            }
            val desired = synchronized(this) { this.settings }
            val preparingEngine = result.engine
            if (result.request.settings != desired) {
                if (needsHeavyPreparation(result.request.settings, desired) || preparingEngine == null) {
                    preparingEngine?.close()
                    synchronized(this) { scheduleHeavyPreparation() }
                    return@submit
                }
                synchronized(preparingEngine) { preparingEngine.setSettings(desired) }
            }
            var published: Prepared? = null
            var discarded: RealtimeDspEngine? = null
            var replaced: RealtimeDspEngine? = null
            synchronized(this) {
                if (closed || revision != generation || result.request.sampleRate != sampleRate || result.request.channels != channels || result.request.engine != this.settings.engine) discarded = result.engine
                else if (desired != this.settings || needsHeavyPreparation(desired, this.settings)) {
                    discarded = result.engine
                    scheduleHeavyPreparation()
                } else if (result.engine?.configurationAccepted() == false) {
                    discarded = result.engine
                    ownership.markFailed()
                    publishStatus(this.settings.engine, DspRuntimeState.ERROR, "Engine rejected the requested configuration")
                } else {
                    replaced = prepared?.engine
                    val next = result.copy(request = result.request.copy(settings = desired))
                    published = if (skipsHistoryWarmup(next)) next.copy(warmed = floatArrayOf(), historySerial = historySerial) else next
                    prepared = published
                }
            }
            if (discarded !== replaced) retire(discarded)
            if (replaced !== published?.engine) retire(replaced)
            val candidate = published ?: return@submit
            if (candidate.historySerial != synchronized(this) { historySerial }) scheduleCatchUp(candidate)
        }
    }


    private fun skipsHistoryWarmup(candidate: Prepared): Boolean = candidate.engine == null || !candidate.request.settings.enabled


    private data class CatchWork(
        val candidate: Prepared,
        val history: FloatArray,
        val serial: Long,
        val samples: Long,
    )


    private fun warmPrepared(work: CatchWork): Prepared {
        val candidate = work.candidate
        if (skipsHistoryWarmup(candidate)) {
            return candidate.copy(warmed = floatArrayOf(), historySerial = work.serial, warmedSamples = work.samples, warmedOnce = candidate.warmedOnce)
        }
        val engine = candidate.engine ?: return candidate.copy(warmed = floatArrayOf(), historySerial = work.serial, warmedSamples = work.samples, warmedOnce = true)
        val added = work.samples - candidate.warmedSamples
        val deltaFits = candidate.warmedOnce && added >= 0L && added <= work.history.size
        return synchronized(engine) {
            if (deltaFits) {
                engine.setSettings(candidate.request.settings)
                val delta = if (added == 0L) floatArrayOf() else work.history.copyOfRange(work.history.size - added.toInt(), work.history.size)
                val warmed = if (delta.isEmpty()) candidate.warmed else engine.process(delta)
                candidate.copy(warmed = warmed, historySerial = work.serial, warmedSamples = work.samples, warmedOnce = true, catchUpRounds = candidate.catchUpRounds + 1)
            } else {
                engine.reset()
                engine.setSettings(candidate.request.settings)
                val warmed = if (work.history.isNotEmpty()) engine.process(work.history) else floatArrayOf()
                candidate.copy(
                    warmed = warmed,
                    historySerial = work.serial,
                    warmedSamples = work.samples,
                    catchUpAttempts = candidate.catchUpAttempts + 1,
                    catchUpRounds = candidate.catchUpRounds + 1,
                    warmedOnce = true,
                )
            }
        }
    }

    override fun process(input: FloatArray): FloatArray {
        installEngineBeforeAudio()
        return processLocked(input)
    }


    @Synchronized private fun processLocked(input: FloatArray): FloatArray {
        if (closed) return input.copyOf()
        applyQueuedSettings()
        applyPendingLiveSettings()
        val produced = produceLocked(input)
        publishTelemetry()
        if (pendingOutput.isEmpty()) return produced.copyOf()
        val combined = FloatArray(produced.size + pendingOutput.size)
        produced.copyInto(combined)
        pendingOutput.copyInto(combined, produced.size)
        pendingOutput = FloatArray(0)
        return combined
    }


    override fun processInto(input: FloatArray, output: FloatArray): Int {
        installEngineBeforeAudio()
        return processIntoLocked(input, output)
    }


    @Synchronized private fun processIntoLocked(input: FloatArray, output: FloatArray): Int {
        if (closed) {
            val count = minOf(input.size, output.size)
            input.copyInto(output, endIndex = count)
            return count
        }
        applyQueuedSettings()
        applyPendingLiveSettings()
        val written = copyOut(produceLocked(input), output)
        publishTelemetry()
        return written
    }


    @Synchronized override fun pendingOutputSamples(): Int = pendingOutput.size


    @Synchronized override fun drainPendingInto(output: FloatArray): Int = drainPendingInto(output, output.size)


    @Synchronized override fun drainPendingInto(output: FloatArray, maxSamples: Int): Int {
        if (pendingOutput.isEmpty() || output.isEmpty() || maxSamples <= 0) return 0
        val width = channels.coerceAtLeast(1)
        val count = minOf(pendingOutput.size, output.size, maxSamples).let { it - (it % width) }
        if (count <= 0) return 0
        pendingOutput.copyInto(output, endIndex = count)
        if (count == pendingOutput.size) {
            pendingOutput = FloatArray(0)
        } else {
            val remain = pendingOutput.size - count
            pendingScratch = ensureScratch(pendingScratch, remain)
            pendingOutput.copyInto(pendingScratch, startIndex = count, endIndex = pendingOutput.size)
            pendingOutput = pendingScratch.copyOf(remain)
        }
        return count
    }


    internal fun transitionPendingSamples(): Int = (transition?.pendingOld?.size ?: 0) + (transition?.pendingNew?.size ?: 0)


    private fun produceLocked(input: FloatArray): FloatArray {
        if (resetPending) {
            resetPending = false
            active?.engine?.reset()
        }
        hasProcessedAudio = true
        drained = false
        if (ownership.audioFxActivationFailed && settings.engine == AudioEngineType.ANDROID_AUDIO_FX) {
            rawSettings = rawSettings.withEngine(ownership.softwareOwner)
            settings = effectiveSettings()
            ownership.clearAudioFxActivationFailure()
            restoreSoftwareAfterAudioFxFailure()
        }
        if (prepared == null && transition == null && active?.engine == null) {
            val aligned = countedDelay(outputAlign, input, input.size, delayCountedScratch) { delayCountedScratch = it } ?: input
            rememberHistory(input)
            rememberOutput(aligned)
            return emitPending(concat(aligned, flushDisabledHold(input)))
        }
        var candidate = prepared?.takeIf {
            it.request.revision == generation &&
                it.request.sampleRate == sampleRate &&
                it.request.channels == channels &&
                it.request.engine == settings.engine &&
                it.request.settings == settings
        }
        if (candidate != null && skipsHistoryWarmup(candidate) && candidate.historySerial != historySerial) {
            candidate = candidate.copy(warmed = floatArrayOf(), historySerial = historySerial)
            prepared = candidate
        }
        if (candidate != null && candidate.historySerial != historySerial) scheduleCatchUp(candidate)
        if (candidate != null &&
            candidate.historySerial == historySerial &&
            candidate.request.settings == settings &&
            active?.request?.engine == AudioEngineType.ANDROID_AUDIO_FX &&
            candidate.request.engine != AudioEngineType.ANDROID_AUDIO_FX
        ) {
            ownership.markSoftwareCandidateReady(candidate.request.revision)
        }
        val waitingForAudioFx = candidate?.request?.engine == AudioEngineType.ANDROID_AUDIO_FX &&
            candidate.request.settings.enabled &&
            ownership.expectsAudioFxConfirmation() &&
            !ownership.audioFxReady &&
            !ownership.audioFxPrepared
        val waitingToLeaveAudioFx = candidate != null &&
            active?.request?.engine == AudioEngineType.ANDROID_AUDIO_FX &&
            candidate.request.engine != AudioEngineType.ANDROID_AUDIO_FX &&
            ownership.leavingAudioFxNeedsRelease()
        val next = candidate?.takeIf {
            transition == null &&
                it.historySerial == historySerial &&
                !waitingForAudioFx &&
                !waitingToLeaveAudioFx
        }?.also { prepared = null }
        if (next != null) {
            if (!acceptPrepared(next)) {
                rememberHistory(input)
                val held = processActive(input)
                rememberOutput(held)
                return emitPending(held)
            }
            val previous = active
            active = next
            catchUpStartedNs = 0L
            next.engine?.let { activateStatus(next.request.engine, it) }
            if (next.request.engine != AudioEngineType.ANDROID_AUDIO_FX) ownership.markActive(next.request.engine)
            if (next.request.engine == AudioEngineType.ANDROID_AUDIO_FX && previous?.engine != null) {
                recovery = previous
            }
            if (previous != null && previous.request.engine != AudioEngineType.ANDROID_AUDIO_FX) {
                val heldAlign = outputAlign
                val oldLatency = appliedLatency(previous) + outputAlignFrames
                val newLatency = appliedLatency(next)
                latencyBudgetFrames = maxOf(latencyBudgetFrames, oldLatency, newLatency)
                val target = latencyBudgetFrames
                retire(transition?.previous?.engine)
                val fadeFrames = (sampleRate * 0.04f).toInt().coerceAtLeast(1)
                val oldExtra = (target - oldLatency).coerceAtLeast(0)
                val newExtra = (target - newLatency).coerceAtLeast(0)
                val warmupTarget = maxOf(oldExtra, newExtra)
                val oldDelay = FrameDelay(channels, oldExtra)
                val newDelay = FrameDelay(channels, newExtra)
                outputAlign = null
                outputAlignFrames = 0
                transition = Transition(
                    previous,
                    oldDelay,
                    newDelay,
                    fadeFrames,
                    oldFifo = PcmFifo(maxSamples = transitionFifoMaxSamples),
                    newFifo = PcmFifo(maxSamples = transitionFifoMaxSamples),
                    warmupHold = PcmFifo(maxSamples = transitionFifoMaxSamples),
                    oldAlign = heldAlign,
                )
            } else if (next.request.engine == AudioEngineType.ANDROID_AUDIO_FX) {
                markOwner(next.request.engine)
            } else if (recovery != null && recovery !== next) {
                retire(recovery?.engine)
                recovery = null
            }
        }
        if (transition == null) catchUpPreparedLive(input)
        val fading = transition
        val produced = when {
            fading != null -> mixTransition(fading, input)
            else -> processActive(input)
        }
        markProcessed(input)
        rememberHistory(input)
        rememberOutput(produced)
        return emitPending(concat(produced, flushDisabledHold(input)))
    }


    private fun copyOut(source: FloatArray, output: FloatArray): Int {
        val width = channels.coerceAtLeast(1)
        val count = minOf(source.size, output.size).let { it - (it % width) }
        source.copyInto(output, endIndex = count)
        if (count < source.size) stashPending(source, count, source.size)
        return count
    }


    private fun stashPending(source: FloatArray, from: Int, to: Int) {
        val extra = to - from
        if (extra <= 0) return
        val width = channels.coerceAtLeast(1)
        val limit = 384_000 * width
        val kept = pendingOutput
        val room = (limit - kept.size).coerceAtLeast(0)
        val take = extra.coerceAtMost(room).let { it - (it % width) }
        if (take < extra) lostOutputSamples += extra - take
        if (take <= 0) return
        pendingScratch = ensureScratch(pendingScratch, kept.size + take)
        kept.copyInto(pendingScratch)
        source.copyInto(pendingScratch, kept.size, from, from + take)
        pendingOutput = pendingScratch.copyOf(kept.size + take)
    }


    private fun ensureScratch(current: FloatArray, size: Int): FloatArray {
        if (current.size >= size) return current
        DspPerformanceMonitor.recordAllocation()
        return FloatArray(size)
    }


    private fun concat(first: FloatArray, second: FloatArray): FloatArray {
        if (first.isEmpty()) return second
        if (second.isEmpty()) return first
        if (concatScratch.size != first.size + second.size) {
            concatScratch = FloatArray(first.size + second.size)
            DspPerformanceMonitor.recordAllocation()
        }
        first.copyInto(concatScratch)
        second.copyInto(concatScratch, first.size)
        return concatScratch
    }


    private fun concatInto(first: FloatArray, second: FloatArray, oldSide: Boolean): FloatArray {
        if (first.isEmpty()) return second
        if (second.isEmpty()) return first
        val size = first.size + second.size
        if (oldSide) {
            if (oldConcatScratch.size != size) {
                oldConcatScratch = FloatArray(size)
                DspPerformanceMonitor.recordAllocation()
            }
            first.copyInto(oldConcatScratch)
            second.copyInto(oldConcatScratch, first.size)
            return oldConcatScratch
        }
        if (newConcatScratch.size != size) {
            newConcatScratch = FloatArray(size)
            DspPerformanceMonitor.recordAllocation()
        }
        first.copyInto(newConcatScratch)
        second.copyInto(newConcatScratch, first.size)
        return newConcatScratch
    }


    private fun catchUpPreparedLive(input: FloatArray) {
        val candidate = prepared ?: return
        if (skipsHistoryWarmup(candidate)) {
            prepared = candidate.copy(warmed = floatArrayOf(), historySerial = historySerial + 1, warmedSamples = historySamples + input.size.toLong())
            return
        }
        if (candidate.historySerial != historySerial) scheduleCatchUp(candidate)
    }


    @Synchronized private fun scheduleCatchUp(candidate: Prepared) {
        val revision = candidate.request.revision
        if (catchUpRevision == revision) return
        if (catchUpStartedNs == 0L || prepared?.request?.revision != revision) catchUpStartedNs = catchUpNowNs()
        if (catchUpExpired(candidate)) {
            abandonPrepared(candidate, "Engine catch-up exceeded the preparation budget")
            return
        }
        catchUpRevision = revision
        retireSubmit {
            var followUp: Prepared? = null
            try {
                val stale = synchronized(this) { closed || revision != generation || prepared?.request?.revision != revision }
                if (stale) return@retireSubmit
                if (synchronized(this) { catchUpExpired(prepared ?: candidate) }) {
                    synchronized(this) { abandonPrepared(prepared ?: candidate, "Engine catch-up exceeded the preparation budget") }
                    return@retireSubmit
                }
                val snapshot = captureHistorySnapshot()
                val work = CatchWork(candidate, snapshot.first, snapshot.second, snapshot.third)
                val warmed = warmPrepared(work)
                var discarded: RealtimeDspEngine? = null
                var replaced: RealtimeDspEngine? = null
                synchronized(this) {
                    val current = prepared
                    if (closed || current == null || current.request.revision != revision || current.request.settings != settings) {
                        if (warmed.engine !== current?.engine) discarded = warmed.engine
                        if (current != null && current.request.revision == revision && current.request.settings != settings) {
                            replaced = current.engine
                            prepared = null
                            scheduleHeavyPreparation()
                        }
                    } else if (catchUpExpired(warmed) && warmed.historySerial != historySerial) {
                        abandonPrepared(warmed, "Engine catch-up exceeded the preparation budget")
                    } else {
                        prepared = warmed
                        if (warmed.historySerial != historySerial) followUp = warmed
                    }
                }
                retire(discarded)
                if (replaced !== discarded) retire(replaced)
            } catch (failed: Throwable) {
                var discarded: RealtimeDspEngine? = null
                synchronized(this) {
                    if (prepared?.request?.revision == revision) {
                        discarded = prepared?.engine
                        prepared = null
                    }
                    ownership.markFailed()
                    publishStatus(candidate.request.engine, DspRuntimeState.ERROR, failed.message ?: "Engine preparation failed")
                }
                retire(discarded)
            } finally {
                synchronized(this) {
                    if (catchUpRevision == revision) catchUpRevision = 0L
                }
            }
            followUp?.let { scheduleCatchUp(it) }
        }
    }


    private fun catchUpExpired(candidate: Prepared): Boolean {
        if (candidate.catchUpRounds >= maxCatchUpRounds) return true
        if (catchUpStartedNs == 0L) return false
        val elapsed = (catchUpNowNs() - catchUpStartedNs) / 1_000_000L
        return elapsed >= catchUpDeadlineMs
    }


    private fun captureHistorySnapshot(): Triple<FloatArray, Long, Long> = synchronized(historyLock) {
        val needed = pcmHistory.length()
        if (historyCopy.size < needed) historyCopy = FloatArray(needed.coerceAtLeast(1))
        val copied = pcmHistory.snapshotInto(historyCopy)
        Triple(historyCopy.copyOf(copied), historySerial, historySamples)
    }


    private fun abandonPrepared(candidate: Prepared, message: String) {
        if (prepared?.request?.revision == candidate.request.revision) prepared = null
        catchUpRevision = 0L
        catchUpStartedNs = 0L
        pendingLiveApply = false
        retire(candidate.engine)
        ownership.markFailed()
        val running = active?.request?.engine ?: settings.engine
        publishStatus(candidate.request.engine, DspRuntimeState.FALLBACK, "Still running ${running.name}; $message")
    }


    private fun restoreSoftwareAfterAudioFxFailure() {
        val saved = recovery
        val owner = ownership.softwareOwner
        recovery = null
        publishStatus(AudioEngineType.ANDROID_AUDIO_FX, DspRuntimeState.FALLBACK, "AudioFX failed; temporary bypass until software DSP is ready")
        if (saved?.engine == null || saved.request.engine != owner) {
            saved?.engine?.let { engine ->
                if (transition?.previous !== saved) retire(engine)
            }
            scheduleHeavyPreparation()
            return
        }
        val engine = saved.engine
        val revision = ++generation
        catchUpRevision = 0L
        catchUpStartedNs = catchUpNowNs()
        val rate = sampleRate
        val count = channels
        val latest = settings
        retireSubmit {
            val accepted = runCatching {
                synchronized(engine) {
                    engine.reset()
                    engine.setSettings(latest)
                    engine.configurationAccepted()
                }
            }.getOrDefault(false)
            if (!accepted) {
                engine.close()
                synchronized(this) { if (!closed) scheduleHeavyPreparation() }
                return@retireSubmit
            }
            val snapshot = captureHistorySnapshot()
            val warmed = if (snapshot.first.isEmpty()) floatArrayOf() else synchronized(engine) { engine.process(snapshot.first) }
            var discarded: RealtimeDspEngine? = null
            var staleEngine: RealtimeDspEngine? = null
            synchronized(this) {
                if (closed || revision != generation) {
                    if (transition?.previous?.engine !== engine) discarded = engine
                    return@synchronized
                }
                prepared?.let { stale -> if (stale.engine !== engine) staleEngine = stale.engine }
                prepared = saved.copy(
                    request = saved.request.copy(revision = revision, settings = latest, engine = owner, sampleRate = rate, channels = count),
                    warmed = warmed,
                    historySerial = snapshot.second,
                    warmedOnce = true,
                    warmedSamples = snapshot.third,
                )
            }
            retire(discarded)
            if (staleEngine !== discarded) retire(staleEngine)
        }
    }


    private fun flushDisabledHold(input: FloatArray): FloatArray {
        val current = active
        if (current == null || current.request.settings.enabled || outputAlign == null || transition != null) {
            disabledHoldFrames = 0
            return floatArrayOf()
        }
        disabledHoldFrames += input.size / channels.coerceAtLeast(1)
        if (disabledHoldFrames < outputAlignFrames) return floatArrayOf()
        val held = outputAlign?.drain() ?: floatArrayOf()
        outputAlign = null
        outputAlignFrames = 0
        disabledHoldFrames = 0
        return held
    }


    private fun appliedLatency(prepared: Prepared): Int {
        if (!prepared.request.settings.enabled) return 0
        return prepared.engine?.latencySamples() ?: 0
    }


    private fun markOwner(engine: AudioEngineType) {
        if (engine == AudioEngineType.ANDROID_AUDIO_FX) ownership.markAudioFxActive()
        else ownership.markActive(engine)
    }


    private fun markProcessed(input: FloatArray) {
        val current = active ?: return
        if (current.request.settings.enabled && input.isNotEmpty()) {
            active = current.copy(processedEnabled = true)
        }
    }


    private fun emitPending(output: FloatArray): FloatArray {
        if (pendingOutput.isEmpty()) return output
        val combined = concat(pendingOutput, output)
        pendingOutput = FloatArray(0)
        return combined
    }


    private fun processActive(input: FloatArray): FloatArray {
        val current = active ?: return input
        oldScratch = ensureScratch(oldScratch, input.size + 8_192)
        val processedCount = if (!current.request.settings.enabled) {
            input.copyInto(oldScratch)
            input.size
        } else current.engine?.processInto(input, oldScratch) ?: run {
            input.copyInto(oldScratch)
            input.size
        }
        val aligned = countedDelay(outputAlign, oldScratch, processedCount, delayCountedScratch) { delayCountedScratch = it }
            ?: countedInto(oldScratch, processedCount, oldCountedScratch) { oldCountedScratch = it }
        if (skipActiveFrames <= 0) return aligned
        val width = channels.coerceAtLeast(1)
        val frames = aligned.size / width
        val skip = minOf(skipActiveFrames, frames)
        skipActiveFrames -= skip
        if (skip >= frames) return floatArrayOf()
        val kept = aligned.size - skip * width
        mixScratch = ensureScratch(mixScratch, kept)
        aligned.copyInto(mixScratch, startIndex = skip * width, endIndex = aligned.size)
        return countedInto(mixScratch, kept, oldCountedScratch) { oldCountedScratch = it }
    }


    private fun countedInto(source: FloatArray, count: Int, scratch: FloatArray, store: (FloatArray) -> Unit): FloatArray {
        if (source.size == count) return source
        var dest = scratch
        if (dest.size < count) {
            dest = FloatArray(count)
            store(dest)
            DspPerformanceMonitor.recordAllocation()
        }
        source.copyInto(dest, endIndex = count)
        return if (dest.size == count) dest else dest.copyOf(count)
    }


    private fun countedDelay(delay: FrameDelay?, input: FloatArray, count: Int, scratch: FloatArray, store: (FloatArray) -> Unit): FloatArray? {
        if (delay == null) return null
        val output = delay.process(input, count)
        return countedInto(output, delay.lastCount, scratch, store)
    }


    private fun mixTransition(fading: Transition, input: FloatArray): FloatArray {
        val previous = fading.previous
        val current = active
        oldScratch = ensureScratch(oldScratch, input.size + 8_192)
        newScratch = ensureScratch(newScratch, input.size + 8_192)
        val oldCount = if (previous.request.settings.enabled) previous.engine?.processInto(input, oldScratch) ?: run {
            input.copyInto(oldScratch)
            input.size
        } else {
            input.copyInto(oldScratch)
            input.size
        }
        val oldAligned = countedDelay(fading.oldAlign, oldScratch, oldCount, delayCountedScratch) { delayCountedScratch = it }
            ?: countedInto(oldScratch, oldCount, oldCountedScratch) { oldCountedScratch = it }
        val oldAlignedCount = oldAligned.size
        val newCount = if (current?.request?.settings?.enabled == true) current.engine?.processInto(input, newScratch) ?: run {
            input.copyInto(newScratch)
            input.size
        } else {
            input.copyInto(newScratch)
            input.size
        }
        val oldDelayed = countedDelay(fading.oldDelay, oldAligned, oldAlignedCount, oldCountedScratch) { oldCountedScratch = it } ?: oldAligned
        val newDelayed = countedDelay(fading.newDelay, newScratch, newCount, newCountedScratch) { newCountedScratch = it }
            ?: countedInto(newScratch, newCount, newCountedScratch) { newCountedScratch = it }
        val warmupTarget = maxOf(fading.oldDelay.delayFrames, fading.newDelay.delayFrames)
        val width = channels.coerceAtLeast(1)
        val heldOld = if (warmupTarget > 0) emitWarmupHold(fading, oldAligned, warmupTarget, width) else oldDelayed
        if (warmupTarget > 0 && fading.holdDelayFrames < warmupTarget) return heldOld
        val oldBlock = concatInto(fading.pendingOld, heldOld, true)
        val newBlock = concatInto(fading.pendingNew, newDelayed, false)
        writePending(fading, oldBlock, newBlock)
        val pendingLimit = transitionFifoMaxSamples
        if (fading.pendingOld.size > pendingLimit || fading.pendingNew.size > pendingLimit || fading.pendingOld.size + fading.pendingNew.size > pendingLimit) {
            val mixed = mixAvailable(fading)
            val continuation = concat(fading.pendingNew, takeNewContinuation(fading))
            fading.pendingOld = floatArrayOf()
            fading.pendingNew = floatArrayOf()
            return concat(mixed, finishTransition(fading, continuation))
        }
        val mixed = mixAvailable(fading)
        if (fading.elapsedFrames >= fading.totalFrames) return concat(mixed, finishTransition(fading, takeNewContinuation(fading)))
        return mixed
    }


    private fun emitWarmupHold(fading: Transition, oldAligned: FloatArray, warmupTarget: Int, width: Int): FloatArray {
        val frames = oldAligned.size / width
        if (frames <= 0) return floatArrayOf()
        fading.warmupHold.writeFrom(oldAligned, frames * width, width)
        val grow = minOf(warmupTarget - fading.holdDelayFrames, (frames - 1).coerceAtLeast(0))
        fading.holdDelayFrames += grow
        fading.warmupFrames += frames
        val emitFrames = (fading.warmupHold.available() / width - fading.holdDelayFrames).coerceAtLeast(0)
        return readWarmupHold(fading, emitFrames, width)
    }


    private fun readWarmupHold(fading: Transition, frames: Int, width: Int): FloatArray {
        val count = frames.coerceAtLeast(0) * width
        if (count <= 0) return floatArrayOf()
        val output = FloatArray(count)
        val read = fading.warmupHold.readInto(output, count)
        return if (read == count) output else output.copyOf(read)
    }


    private fun writePending(fading: Transition, oldBlock: FloatArray, newBlock: FloatArray) {
        val oldWritten = writeFifoChunks(fading.oldFifo, oldBlock)
        val newWritten = writeFifoChunks(fading.newFifo, newBlock)
        fading.pendingOld = leftoverAfter(oldBlock, oldWritten)
        fading.pendingNew = leftoverAfter(newBlock, newWritten)
    }


    private fun leftoverAfter(samples: FloatArray, written: Int): FloatArray {
        if (written >= samples.size) return floatArrayOf()
        return samples.copyOfRange(written, samples.size)
    }


    private fun writeFifoChunks(fifo: PcmFifo, samples: FloatArray): Int {
        if (samples.isEmpty()) return 0
        var offset = 0
        val chunk = 2_048 * channels.coerceAtLeast(1)
        fifoChunkScratch = ensureScratch(fifoChunkScratch, chunk)
        while (offset < samples.size) {
            val end = minOf(samples.size, offset + chunk)
            val count = end - offset
            samples.copyInto(fifoChunkScratch, 0, offset, end)
            if (!fifo.write(fifoChunkScratch, channels, count)) return offset
            offset = end
        }
        return samples.size
    }


    private fun mixAvailable(fading: Transition): FloatArray {
        val width = channels.coerceAtLeast(1)
        discardBefore(fading.oldFifo, fading.nextFrame, width)
        discardBefore(fading.newFifo, fading.nextFrame, width)
        val oldStart = fading.oldFifo.startFrame(width)
        val newStart = fading.newFifo.startFrame(width)
        if (oldStart != fading.nextFrame || newStart != fading.nextFrame) return floatArrayOf()
        val count = minOf(fading.oldFifo.available(), fading.newFifo.available())
        val aligned = count - (count % width)
        if (aligned < width) return floatArrayOf()
        oldScratch = ensureScratch(oldScratch, aligned)
        newScratch = ensureScratch(newScratch, aligned)
        fading.oldFifo.readInto(oldScratch, aligned)
        fading.newFifo.readInto(newScratch, aligned)
        val mixed = mixFrames(fading, oldScratch, newScratch, aligned)
        fading.nextFrame += aligned / width
        return mixed
    }


    private fun takeNewContinuation(fading: Transition): FloatArray {
        val width = channels.coerceAtLeast(1)
        discardBefore(fading.newFifo, fading.nextFrame, width)
        val leftover = fading.newFifo.drain()
        fading.nextFrame += leftover.size / width
        val heldOld = fading.warmupHold.drain()
        val oldLeft = fading.oldFifo.available() / width + heldOld.size / width
        if (leftover.isEmpty() && oldLeft > 0) {
            val fifoTail = if (fading.oldFifo.available() > 0) {
                discardBefore(fading.oldFifo, fading.nextFrame, width)
                fading.oldFifo.drain()
            } else floatArrayOf()
            val oldTail = concat(fifoTail, heldOld)
            skipActiveFrames += oldTail.size / width
            fading.nextFrame += oldTail.size / width
            return oldTail
        }
        fading.oldFifo.clear()
        fading.warmupHold.clear()
        return leftover
    }


    private fun discardBefore(fifo: PcmFifo, nextFrame: Long, width: Int) {
        val start = fifo.startFrame(width)
        if (start >= nextFrame) return
        val drop = ((nextFrame - start) * width).toInt().coerceAtMost(fifo.available())
        if (drop > 0) fifo.read(drop)
    }


    private fun collectTransitionOutput(fading: Transition): FloatArray {
        val mixed = mixAvailable(fading)
        return mixed + takeNewContinuation(fading)
    }


    private fun mixFrames(fading: Transition, alignedOld: FloatArray, alignedNew: FloatArray, count: Int = alignedOld.size): FloatArray {
        if (mixScratch.size != count) {
            mixScratch = FloatArray(count)
            DspPerformanceMonitor.recordAllocation()
        }
        for (index in 0 until count) {
            val frame = index / channels
            val progress = ((fading.elapsedFrames + frame).toFloat() / fading.totalFrames).coerceIn(0f, 1f)
            mixScratch[index] = alignedOld[index] * (1f - progress) + alignedNew[index] * progress
        }
        fading.elapsedFrames += count / channels.coerceAtLeast(1)
        return mixScratch
    }


    private fun finishTransition(fading: Transition, leftover: FloatArray): FloatArray {
        outputAlign = fading.newDelay
        outputAlignFrames = fading.newDelay.delayFrames
        if (fading.previous !== recovery) retire(fading.previous.engine)
        transition = null
        if (active?.request?.engine == AudioEngineType.ANDROID_AUDIO_FX) markOwner(AudioEngineType.ANDROID_AUDIO_FX)
        return leftover
    }


    private fun rememberHistory(input: FloatArray) {
        synchronized(historyLock) {
            pcmHistory.append(input)
            historySamples += input.size.toLong()
            historySerial++
        }
    }


    private fun rememberOutput(output: FloatArray) {
        outputHistory.append(output)
    }


    @Synchronized internal fun disabledBypassSettled(): Boolean {
        applyQueuedSettings()
        return !settings.enabled && transition == null && active?.request?.settings?.enabled == false
    }


    override fun drain(): FloatArray {
        installEngineBeforeAudio()
        return drainLocked()
    }


    @Synchronized private fun drainLocked(): FloatArray {
        if (closed) return floatArrayOf()
        applyQueuedSettings()
        applyPendingLiveSettings()
        if (resetPending) {
            resetPending = false
            active?.engine?.reset()
        }
        if (drained) return floatArrayOf()
        drained = true
        if (!settings.enabled) {
            val fading = transition
            if (fading != null) {
                pendingOutput += collectTransitionOutput(fading)
                outputAlign = fading.newDelay
                outputAlignFrames = fading.newDelay.delayFrames
                retire(fading.previous.engine)
                transition = null
            }
            val queued = pendingOutput
            pendingOutput = FloatArray(0)
            val held = outputAlign?.drain() ?: floatArrayOf()
            outputAlign = null
            outputAlignFrames = 0
            disabledHoldFrames = 0
            return queued + held
        }
        val fading = transition
        if (fading != null) {
            fading.elapsedFrames = fading.totalFrames
            pendingOutput += collectTransitionOutput(fading)
            finishTransition(fading, floatArrayOf())
        }
        val current = active ?: return emitPending(floatArrayOf())
        val tail = if (current.request.settings.enabled && current.processedEnabled) current.engine?.drain() ?: floatArrayOf() else floatArrayOf()
        val aligned = countedDelay(outputAlign, tail, tail.size, delayCountedScratch) { delayCountedScratch = it } ?: tail
        val held = outputAlign?.drain() ?: floatArrayOf()
        outputAlign = null
        outputAlignFrames = 0
        disabledHoldFrames = 0
        return emitPending(aligned + held)
    }


    override fun activeFilterCount(): Int = publishedFilterCount
    @Synchronized override fun fifoOccupancy(): Int = (transition?.oldFifo?.available() ?: 0) + (transition?.newFifo?.available() ?: 0) + (transition?.warmupHold?.available() ?: 0) + pendingOutput.size


    override fun gainReductionDb(): Float = publishedGainReductionDb


    @Synchronized override fun reset() {
        applyQueuedSettings()
        applyPendingLiveSettings()
        cancelHeavySchedule()
        invalidatePreparation()
        transition?.previous?.engine?.let { retire(it) }
        transition = null
        recovery?.engine?.let { retire(it) }
        recovery = null
        clearHistories()
        resetPending = true
        active = active?.copy(processedEnabled = false, warmed = floatArrayOf(), historySerial = 0L)
        val owner = active?.request?.engine
        if (owner != null) markOwner(owner)
        restoreDesiredEngine()
        publishTelemetry()
    }


    override fun close() {
        val worker: java.util.concurrent.ExecutorService
        synchronized(this) {
            closed = true
            cancelHeavySchedule()
            generation++
            catchUpRevision = 0L
            preparation?.cancel(false)
            preparation = null
            debounceExecutor.shutdownNow()
            worker = prepareExecutor
            worker.shutdown()
        }
        runCatching { worker.awaitTermination(500, TimeUnit.MILLISECONDS) }
        if (!worker.isTerminated) worker.shutdownNow()
        val retiring = ArrayList<RealtimeDspEngine>(4)
        synchronized(this) {
            prepared?.engine?.let { retiring += it }
            prepared = null
            transition?.previous?.engine?.let { retiring += it }
            transition = null
            recovery?.engine?.let { retiring += it }
            recovery = null
            active?.engine?.let { retiring += it }
            active = null
            clearHistories()
            formatConfigured = false
            publishedLatencySamples = 0
            publishedFilterCount = 0
            publishedGainReductionDb = Float.NaN
        }
        retiring.forEach { engine -> runCatching { engine.close() } }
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
    private var delayScratch = FloatArray(0)
    private var latencyFilled = 0
    private var appliedSettings = EqualizerSettings()
    private var configurationError = false
    private var rebuildRequired = false
    override fun configurationAccepted(): Boolean = !configurationError && !rebuildRequired
    override fun configure(sampleRate: Int, channels: Int) {
        FfmpegNative.releaseFilterGraph(graph)
        graph = 0L
        this.sampleRate = sampleRate
        this.channels = channels
        reportedNative = null
        rebuildRequired = false
        configurationError = false
        DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.IDLE, "Native PCM processing has not started", this)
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
            appliedSettings = settings
            configurationError = false
            rebuildRequired = false
            return
        }
        if (graph != 0L && spec == graphSpec && !rebuildRequired) {
            reportedNative = null
            configurationError = false
            appliedSettings = settings
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "Independent libavfilter EQ and effects graph ready", this)
            return
        }
        if (graph != 0L && sameFfmpegTopology(graphSpec, spec)) {
            when (FfmpegNative.updateFilterGraphStatus(graph, settings, channels)) {
                FfmpegNative.UPDATE_APPLIED -> {
                    graphSpec = spec
                    reportedNative = null
                    configurationError = false
                    rebuildRequired = false
                    appliedSettings = settings
                    DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "Independent libavfilter EQ and effects graph ready", this)
                    return
                }
                FfmpegNative.UPDATE_ROLLBACK_OK -> {
                    rebuildRequired = true
                    DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "FFmpeg graph rebuild scheduled", this)
                    return
                }
            }
        }
        if (graph != 0L) {
            FfmpegNative.releaseFilterGraph(graph)
            graph = 0L
            graphSpec = ""
            pendingOutput = FloatArray(0)
            latencyFilled = 0
            rebuildRequired = true
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "FFmpeg graph rebuild scheduled", this)
            return
        }
        if (rebuildRequired) {
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "FFmpeg graph rebuild scheduled", this)
            return
        }
        val rebuilt = runCatching {
            FfmpegNative.createFilterGraph(sampleRate, channels, spec)
        }.getOrDefault(0L)
        if (rebuilt != 0L) {
            graph = rebuilt
            graphSpec = spec
            pendingOutput = FloatArray(0)
            latencyFilled = 0
            reportedNative = null
            configurationError = false
            rebuildRequired = false
            appliedSettings = settings
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ACTIVE, "Independent libavfilter EQ and effects graph ready", this)
            return
        }
        graph = 0L
        graphSpec = ""
        this.settings = appliedSettings
        configurationError = true
        rebuildRequired = true
        DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ERROR, "FFmpeg rejected a live parameter update", this)
    }
    override fun process(input: FloatArray): FloatArray {
        val jniStarted = System.nanoTime()
        val result = FfmpegNative.processFilterGraph(graph, input)
        DspPerformanceMonitor.recordJni(System.nanoTime() - jniStarted)
        val native = result != null
        if (!configurationError && reportedNative != native) {
            reportedNative = native
            DspRuntimeStatusRegistry.update(
                AudioEngineType.FFMPEG_AUDIO_ENGINE,
                if (native) DspRuntimeState.ACTIVE else DspRuntimeState.FALLBACK,
                if (native) "Independent libavfilter EQ and effects graph active" else "libavfilter unavailable; C++ gain compatibility mode",
                this,
            )
        }
        val processed = when {
            result != null -> result
            graph != 0L -> FloatArray(0)
            else -> FfmpegNative.process(input, channels, if (appliedSettings.enabled) appliedSettings.preampDb else 0f, appliedSettings.limiterEnabled) ?: input
        }
        if (configurationError) {
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ERROR, "FFmpeg rejected a live parameter update", this)
        }
        return compensateDelay(processed)
    }


    override fun pendingOutputSamples(): Int = pendingOutput.size


    override fun drainPendingInto(output: FloatArray): Int = drainPendingInto(output, output.size)


    override fun drainPendingInto(output: FloatArray, maxSamples: Int): Int {
        if (pendingOutput.isEmpty() && graph != 0L) {
            val room = minOf(output.size, maxSamples).let { it - (it % channels.coerceAtLeast(1)) }
            if (room > 0) {
                val pulled = FloatArray(room)
                val written = FfmpegNative.drainFilterGraphInto(graph, pulled)
                if (written > 0) pendingOutput = pulled.copyOf(written)
            }
        }
        if (pendingOutput.isEmpty() || output.isEmpty() || maxSamples <= 0) return 0
        val width = channels.coerceAtLeast(1)
        val count = minOf(pendingOutput.size, output.size, maxSamples).let { it - (it % width) }
        if (count <= 0) return 0
        pendingOutput.copyInto(output, endIndex = count)
        pendingOutput = if (count == pendingOutput.size) FloatArray(0) else pendingOutput.copyOfRange(count, pendingOutput.size)
        return count
    }


    override fun processInto(input: FloatArray, output: FloatArray): Int {
        val jniStarted = System.nanoTime()
        if (graph == 0L) {
            DspPerformanceMonitor.recordJni(System.nanoTime() - jniStarted)
            return if (FfmpegNative.mayReprocess(FfmpegNative.STATUS_ERROR_BEFORE_CONSUME, 0, false)) super.processInto(input, output) else 0
        }
        val result = FfmpegNative.processFilterGraphStatus(graph, input, output)
        DspPerformanceMonitor.recordJni(System.nanoTime() - jniStarted)
        val written = result.getOrElse(0) { 0 }
        val consumed = result.getOrElse(1) { 0 }
        val status = result.getOrElse(2) { FfmpegNative.STATUS_ERROR_BEFORE_CONSUME }
        if (status == FfmpegNative.STATUS_ERROR_AFTER_CONSUME || (status == FfmpegNative.STATUS_ERROR_BEFORE_CONSUME && consumed > 0)) {
            configurationError = true
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ERROR, "FFmpeg graph failed after accepting PCM", this)
            return compensateDelayInto(output, written, output)
        }
        if (status == FfmpegNative.STATUS_ERROR_BEFORE_CONSUME) {
            configurationError = true
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ERROR, "FFmpeg graph failed before accepting PCM", this)
            return 0
        }
        return compensateDelayInto(output, written, output)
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
    override fun latencySamples(): Int = if (!appliedSettings.enabled) 0 else if (appliedSettings.limiterEnabled) (sampleRate * .005f).toInt().coerceAtLeast(1) else 0
    override fun gainReductionDb(): Float = Float.NaN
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
        DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.IDLE, "FFmpeg engine released", this)
    }


    internal fun appliedSettingsSnapshot(): EqualizerSettings = appliedSettings


    internal fun requestedSettingsSnapshot(): EqualizerSettings = settings


    private fun compensateDelay(processed: FloatArray): FloatArray {
        val total = pendingOutput.size + processed.size
        if (delayScratch.size < total) {
            delayScratch = FloatArray(total)
            DspPerformanceMonitor.recordAllocation()
        }
        val count = compensateDelayInto(processed, processed.size, delayScratch)
        return if (count == delayScratch.size) delayScratch else delayScratch.copyOf(count)
    }


    private fun compensateDelayInto(source: FloatArray, sourceCount: Int, output: FloatArray): Int {
        val pendingCount = pendingOutput.size
        val total = pendingCount + sourceCount
        if (total > 384_000 * channels) {
            pendingOutput = FloatArray(0)
            configurationError = true
            DspRuntimeStatusRegistry.update(AudioEngineType.FFMPEG_AUDIO_ENGINE, DspRuntimeState.ERROR, "FFmpeg output FIFO overflow", this)
            return 0
        }
        if (pendingCount == 0) {
            val written = minOf(sourceCount, output.size)
            if (source !== output) source.copyInto(output, endIndex = written)
            if (written < sourceCount) pendingOutput = source.copyOfRange(written, sourceCount)
            return written
        }
        val written = minOf(total, output.size)
        val combined = if (delayScratch.size < total) FloatArray(total).also { delayScratch = it } else delayScratch
        pendingOutput.copyInto(combined, endIndex = pendingCount)
        source.copyInto(combined, pendingCount, 0, sourceCount)
        combined.copyInto(output, endIndex = written)
        pendingOutput = if (written < total) combined.copyOfRange(written, total) else FloatArray(0)
        return written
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
    private var configurationError = false
    private var processScratch = FloatArray(0)
    private val ownedEffects = EngineOwnedEffects(applyEqBands = true)
    override fun configurationAccepted(): Boolean = !configurationError
    override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels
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
        configurationError = handle != 0L && !FaustNative.setChain(handle, settings)
        if (configurationError) {
            DspRuntimeStatusRegistry.update(AudioEngineType.FAUST_DSP_ENGINE, DspRuntimeState.ERROR, "Faust rejected a chain longer than 32 bands", this)
        }
    }
    override fun process(input: FloatArray): FloatArray {
        if (processScratch.size < input.size) {
            processScratch = FloatArray(input.size)
            DspPerformanceMonitor.recordAllocation()
        }
        processInto(input, processScratch)
        return processScratch.copyOf(input.size)
    }


    override fun processInto(input: FloatArray, output: FloatArray): Int {
        val jniStarted = System.nanoTime()
        val written = FaustNative.processInto(handle, input, output, channels)
        DspPerformanceMonitor.recordJni(System.nanoTime() - jniStarted)
        if (written >= 0) return written
        if (handle != 0L) {
            DspRuntimeStatusRegistry.update(AudioEngineType.FAUST_DSP_ENGINE, DspRuntimeState.FALLBACK, "Faust processing failed; Faust-owned compatibility chain active", this)
        }
        return ownedEffects.processInto(input, output)
    }
    override fun drain(): FloatArray = FaustNative.drain(handle, channels) ?: ownedEffects.drain()
    override fun latencySamples(): Int = if (handle != 0L) FaustNative.latencySamples(handle) else ownedEffects.latencySamples()
    override fun gainReductionDb(): Float = if (handle != 0L) Float.NaN else ownedEffects.gainReductionDb()
    override fun reset() { ownedEffects.reset(); FaustNative.reset(handle) }
    override fun close() {
        reset()
        FaustNative.release(handle)
        handle = 0L
        DspRuntimeStatusRegistry.update(AudioEngineType.FAUST_DSP_ENGINE, DspRuntimeState.IDLE, "Native instance released", this)
    }
}

internal class SotfNativeDspEngine : RealtimeDspEngine {
    override val name = "SotF DSP Engine"
    private var settings = EqualizerSettings()
    private var channels = 2
    private var rustHandle = 0L
    private var reportedFallback = false
    private var configurationError = false
    private var appliedSettings = EqualizerSettings()
    private val ownedEffects = EngineOwnedEffects(applyEqBands = true)
    override fun configurationAccepted(): Boolean = !configurationError
    @Synchronized override fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels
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
        applySotfSettings(settings)
    }
    @Synchronized override fun setSettings(settings: EqualizerSettings) {
        applySotfSettings(settings)
        ownedEffects.setSettings(if (configurationError) appliedSettings else settings)
    }


    private fun applySotfSettings(next: EqualizerSettings) {
        this.settings = next
        if (rustHandle == 0L) return
        val gainOk = SotfRustNative.setGain(rustHandle, next.preampDb)
        val optionsOk = SotfRustNative.setOptions(rustHandle, next.limiterEnabled, next.stereoWidth, next.loudnessEnabled, next.compressorEnabled, next.compressorThresholdDb, next.compressorRatio, next.dynamicBassEnabled)
        val eqOk = configureRustEq(next)
        if (gainOk && optionsOk && eqOk) {
            appliedSettings = next
            configurationError = false
            reportedFallback = false
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ACTIVE, "Original SotF Rust plugins", this)
            return
        }
        configurationError = true
        reportedFallback = true
        this.settings = appliedSettings
        val gainRestored = SotfRustNative.setGain(rustHandle, appliedSettings.preampDb)
        val optionsRestored = SotfRustNative.setOptions(rustHandle, appliedSettings.limiterEnabled, appliedSettings.stereoWidth, appliedSettings.loudnessEnabled, appliedSettings.compressorEnabled, appliedSettings.compressorThresholdDb, appliedSettings.compressorRatio, appliedSettings.dynamicBassEnabled)
        val eqRestored = configureRustEq(appliedSettings)
        if (!gainRestored || !optionsRestored || !eqRestored) {
            SotfRustNative.release(rustHandle)
            rustHandle = 0L
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rollback failed; compatibility chain active", this)
            return
        }
        DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rejected the requested configuration", this)
    }


    private fun configureRustEq(source: EqualizerSettings): Boolean {
        if (rustHandle == 0L) return false
        val bands = FloatArray(source.gains.size * 5)
        for (index in source.gains.indices) {
            val base = index * 5
            bands[base] = source.frequenciesHz.getOrElse(index) { DEFAULT_FREQUENCIES_HZ.getOrElse(index) { 1_000f } }.coerceIn(20f, 20_000f)
            bands[base + 1] = source.gains[index] * 12f
            bands[base + 2] = source.q.getOrElse(index) { 1f }
            bands[base + 3] = source.filterTypes.getOrElse(index) { ParametricFilterType.BELL }.ordinal.toFloat()
            bands[base + 4] = if (source.bandEnabled.getOrElse(index) { true } && (source.gains[index] != 0f || source.filterTypes.getOrElse(index) { ParametricFilterType.BELL } != ParametricFilterType.BELL)) 1f else 0f
        }
        return SotfRustNative.setEq(rustHandle, bands, source.bassBoostDb, source.clarityEnabled)
    }
    @Synchronized override fun processInto(input: FloatArray, output: FloatArray): Int {
        if (rustHandle != 0L) {
            val written = SotfRustNative.processInto(rustHandle, input, output)
            if (written >= 0) {
                if (configurationError) {
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rejected the requested configuration", this)
                } else if (reportedFallback) {
                    reportedFallback = false
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ACTIVE, "Original SotF Rust plugins", this)
                }
                return written
            }
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.FALLBACK, "SotF-owned compatibility chain after Rust processing error", this)
        }
        if (rustHandle == 0L && !reportedFallback) {
            reportedFallback = true
            DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.FALLBACK, "SotF-owned compatibility chain; SotF Rust unavailable", this)
        }
        return ownedEffects.processInto(input, output)
    }


    @Synchronized override fun process(input: FloatArray): FloatArray {
        if (rustHandle != 0L) {
            SotfRustNative.process(rustHandle, input)?.let {
                if (configurationError) {
                    DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.ERROR, "SotF rejected the requested configuration", this)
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
    @Synchronized override fun gainReductionDb(): Float = if (rustHandle != 0L) Float.NaN else ownedEffects.gainReductionDb()
    @Synchronized override fun reset() { SotfRustNative.reset(rustHandle); ownedEffects.reset() }
    @Synchronized override fun close() {
        SotfRustNative.release(rustHandle)
        rustHandle = 0L
        reportedFallback = false
        configurationError = false
        DspRuntimeStatusRegistry.update(AudioEngineType.SOTF_DSP_ENGINE, DspRuntimeState.IDLE, "SotF engine released", this)
    }
}
