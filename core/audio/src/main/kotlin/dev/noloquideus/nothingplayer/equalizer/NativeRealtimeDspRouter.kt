package dev.noloquideus.nothingplayer.equalizer

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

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

data class DspPathSnapshot(
    val engine: AudioEngineType,
    val enabled: Boolean,
    val preampDb: Float,
    val status: DspRuntimeStatus?,
    val transitioning: Boolean,
)

/** Gain safety must observe the actually installed DSP and both sides of an engine transition. */
data class DspGainConfiguration(
    val current: EqualizerSettings? = null,
    val previous: EqualizerSettings? = null,
    val currentFirDb: Float? = null,
    val previousFirDb: Float? = null,
    val rate: Int = 0,
    val settled: Boolean = false,
)

class NativeRealtimeDspRouter(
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
    @Volatile var settingsReadyForAudio: ((EqualizerSettings) -> Boolean)? = null
    private var lastGainConfiguration = DspGainConfiguration()
    /** Called by the pre-DSP PCM thread. No coefficient rebuild or waiting for the worker. */
    fun gainConfiguration(): DspGainConfiguration {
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
    fun signalPathSnapshot(): DspPathSnapshot? {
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


    @Synchronized fun disabledBypassSettled(): Boolean {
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
