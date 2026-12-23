package dev.noloquideus.nothingplayer.equalizer

import dev.noloquideus.nothingplayer.equalizer.ffmpeg.FfmpegNative
import kotlin.math.pow

class FfmpegNativeDspEngine : RealtimeDspEngine {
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

fun EqualizerSettings.toFfmpegFilterSpec(channels: Int): String = buildList {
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
