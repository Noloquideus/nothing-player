package dev.noloquideus.nothingplayer.equalizer

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import dev.noloquideus.nothingplayer.dna.NativeLoudnessMeter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.pow
import kotlin.random.Random

/** Private in-memory comparison of two engine instances, not the playback chain. */
internal data class BattleChoice(
    val engine: AudioEngineType,
    val preset: EqualizerPreset,
    val enabled: Boolean = true,
    val sourceLabel: String? = null,
    private val snapshot: EqualizerSettings? = null,
) {
    val isSnapshot: Boolean get() = snapshot != null

    /** The editor owns its own immutable settings, never the live playback preferences. */
    fun rawSettings(): EqualizerSettings = (snapshot ?: EqualizerSettings(
        enabled = enabled,
        preset = preset,
        gains = preset.defaultGains(),
        preampDb = -12f,
        limiterEnabled = false, // Keep legacy engine comparisons free of extra dynamics.
    )).withEngine(engine).copy(enabled = enabled)

    fun settings(sampleRate: Int): EqualizerSettings {
        val raw = rawSettings()
        require(raw.structureValidationError(engine.maxFilters) == null) {
            raw.structureValidationError(engine.maxFilters) ?: "Invalid comparison settings"
        }
        require(raw.externalImpulse == null || engine == AudioEngineType.FIR_CONVOLUTION_ENGINE) {
            "An imported impulse can only be rendered by the FIR engine"
        }
        return raw.acceptedForRuntime(sampleRate)
    }

    fun selectPreset(preset: EqualizerPreset): BattleChoice = BattleChoice(engine, preset, enabled)

    fun edit(change: (EqualizerSettings) -> EqualizerSettings): BattleChoice {
        val next = change(rawSettings())
        val label = sourceLabel?.let { if (it.endsWith(" (edited)")) it else "$it (edited)" } ?: "Custom sound"
        return capture(next, label, retainedImpulse = snapshot?.externalImpulse)
    }

    companion object {
        fun captured(settings: EqualizerSettings, label: String): BattleChoice = capture(settings, label)

        private fun capture(settings: EqualizerSettings, label: String, retainedImpulse: ConvolutionImpulseResponse? = null): BattleChoice {
            require(settings.engine in DspBattle.engines) { "System Android AudioFX cannot render offline" }
            // Capture lists independently of their caller (including mutable editor lists).
            // The IR object also owns a defensive copy of each tap channel.
            fun <T> freeze(values: List<T>): List<T> = java.util.Collections.unmodifiableList(ArrayList(values))
            val frozen = settings.copy(
                gains = freeze(settings.gains),
                frequenciesHz = freeze(settings.frequenciesHz),
                q = freeze(settings.q),
                filterTypes = freeze(settings.filterTypes),
                bandEnabled = freeze(settings.bandEnabled),
                externalImpulse = settings.externalImpulse?.let { if (it === retainedImpulse) it else ConvolutionImpulseResponse(it.sampleRate, it.channels) },
            )
            return BattleChoice(frozen.engine, frozen.preset, frozen.enabled, label, frozen)
        }

        /** Compare a stored device correction on an otherwise dry signal using this side's engine. */
        fun deviceCorrection(profile: AudioDeviceProfile, engine: AudioEngineType): BattleChoice {
            val dry = EqualizerSettings(enabled = false, limiterEnabled = false).withEngine(engine)
            return captured(profile.applyCorrectionTo(dry), profile.name)
        }
    }
}

/** Keeps the two captured configurations when the user visits Studio to change settings. */
internal class BattleWorkspace {
    var first = BattleChoice(AudioEngineType.NOTHING_DSP, EqualizerPreset.BASS)
    var second = BattleChoice(AudioEngineType.FAUST_DSP_ENGINE, EqualizerPreset.BASS)
}

internal data class BattlePcm(val samples: FloatArray, val sampleRate: Int, val channels: Int)
internal data class BattleMeasurement(val lufs: Float, val truePeak: Float)
internal data class BattleGains(val aDb: Float, val bDb: Float)
internal data class BattleVersion(val pcm: BattlePcm, val original: BattleMeasurement, val gainDb: Float, val matched: BattleMeasurement)
internal data class BattleResult(val a: BattleVersion, val b: BattleVersion)

internal fun matchBattleLevels(a: BattleMeasurement, b: BattleMeasurement): BattleGains {
    require(listOf(a.lufs, b.lufs, a.truePeak, b.truePeak).all(Float::isFinite))
    // Never boost either side. Match at a conservative level, with -3 dBTP preview ceiling.
    val target = minOf(-23f, a.lufs, b.lufs, a.lufs - a.truePeak - 3f, b.lufs - b.truePeak - 3f)
    return BattleGains((target - a.lufs).coerceAtMost(0f), (target - b.lufs).coerceAtMost(0f))
}

internal enum class BattleSide { A, B }

internal class BattleAbx(private val random: Random = Random.Default) {
    private var answer = nextSide()
    var total = 0
        private set
    var correct = 0
        private set
    fun unknown(): BattleSide = answer
    fun guess(side: BattleSide): Boolean {
        val hit = side == answer
        total++
        if (hit) correct++
        answer = nextSide()
        return hit
    }
    private fun nextSide() = if (random.nextBoolean()) BattleSide.A else BattleSide.B
}

internal object DspBattle {
    val engines = AudioEngineType.entries.filter { it != AudioEngineType.ANDROID_AUDIO_FX && it.implemented }

    suspend fun prepare(context: Context, uri: Uri, startSeconds: Int, first: BattleChoice, second: BattleChoice): BattleResult =
        withContext(Dispatchers.IO) {
            require(first.engine in engines && second.engine in engines)
            val pcm = decode(context, uri, startSeconds.coerceIn(0, 3600))
            val job = currentCoroutineContext()
            val a = render(pcm, first) { job.ensureActive() }
            val b = render(pcm, second) { job.ensureActive() }
            val am = measure(a) { job.ensureActive() }
            val bm = measure(b) { job.ensureActive() }
            val gains = matchBattleLevels(am, bm)
            fun match(audio: BattlePcm, gain: Float, original: BattleMeasurement): BattleVersion {
                val scale = 10.0.pow(gain / 20.0).toFloat()
                val output = BattlePcm(FloatArray(audio.samples.size) { audio.samples[it] * scale }, audio.sampleRate, audio.channels)
                return BattleVersion(output, original, gain, measure(output) { job.ensureActive() })
            }
            val av = match(a, gains.aDb, am)
            val bv = match(b, gains.bDb, bm)
            // Gated loudness can differ after scaling near silence. Don't claim a fair match if it failed.
            check(kotlin.math.abs(av.matched.lufs - bv.matched.lufs) <= 0.5f) {
                "Could not match this excerpt within 0.5 LU. Choose a louder excerpt."
            }
            check(av.matched.truePeak <= -2.9f && bv.matched.truePeak <= -2.9f) {
                "Preview exceeds its safe peak ceiling"
            }
            BattleResult(av, bv)
        }

    private fun render(pcm: BattlePcm, choice: BattleChoice, checkCancelled: () -> Unit): BattlePcm {
        if (!choice.enabled) return pcm.copy(samples = fade(pcm.samples.copyOf(), pcm.sampleRate, pcm.channels))
        var failure: String? = null
        return DspRuntimeStatusRegistry.offlineDiagnostics({ status ->
            if (status.state == DspRuntimeState.FALLBACK || status.state == DspRuntimeState.ERROR || status.state == DspRuntimeState.UNAVAILABLE) {
                failure = failure ?: status.message
            }
        }) {
            val engine: RealtimeDspEngine = when (choice.engine) {
                AudioEngineType.NOTHING_DSP -> NothingDspEngine()
                AudioEngineType.FFMPEG_AUDIO_ENGINE -> FfmpegNativeDspEngine()
                AudioEngineType.FIR_CONVOLUTION_ENGINE -> FirRealtimeDspEngine()
                AudioEngineType.FAUST_DSP_ENGINE -> FaustNativeDspEngine()
                AudioEngineType.SOTF_DSP_ENGINE -> SotfNativeDspEngine()
                else -> error("System AudioFX can't render an offline excerpt")
            }
            engine.use {
                engine.configure(pcm.sampleRate, pcm.channels)
                engine.setSettings(choice.settings(pcm.sampleRate))
                check(engine.configurationAccepted() && failure == null) { failure ?: "Engine rejected the sound settings" }
                val channels = pcm.channels
                val latency = engine.latencySamples() * channels
                require(latency in 0..(pcm.sampleRate * channels / 2)) { "Engine delay is too large for comparison" }
                val rendered = FloatArray(pcm.samples.size + latency)
                var outputCount = 0
                fun append(src: FloatArray) {
                    check(src.size % channels == 0) { "Invalid DSP output" }
                    val count = minOf(src.size, rendered.size - outputCount)
                    if (count > 0) src.copyInto(rendered, outputCount, 0, count)
                    outputCount += count
                }
                val blockSize = 1024 * channels
                var offset = 0
                while (offset < pcm.samples.size) {
                    checkCancelled()
                    val end = minOf(offset + blockSize, pcm.samples.size)
                    append(engine.process(pcm.samples.copyOfRange(offset, end)))
                    check(engine.configurationAccepted() && failure == null) { failure ?: "Engine failed during render" }
                    offset = end
                }
                append(engine.drain())
                check(failure == null) { failure ?: "Engine failed while draining" }
                // A missing/tail frame is a render failure, not a silently substituted signal.
                check(outputCount >= rendered.size) { "Engine did not return a complete aligned excerpt" }
                val aligned = rendered.copyOfRange(latency, rendered.size)
                check(aligned.all(Float::isFinite)) { "Engine produced invalid samples" }
                BattlePcm(fade(aligned, pcm.sampleRate, channels), pcm.sampleRate, channels)
            }
        }
    }

    private fun fade(samples: FloatArray, sampleRate: Int, channels: Int): FloatArray {
        val frames = samples.size / channels
        val fadeFrames = minOf(sampleRate / 50, frames / 2).coerceAtLeast(1)
        for (frame in 0 until fadeFrames) {
            val factor = frame.toFloat() / fadeFrames
            for (ch in 0 until channels) {
                samples[frame * channels + ch] *= factor
                samples[(frames - 1 - frame) * channels + ch] *= factor
            }
        }
        return samples
    }

    private fun measure(pcm: BattlePcm, checkCancelled: () -> Unit): BattleMeasurement {
        NativeLoudnessMeter(pcm.sampleRate, pcm.channels).use { meter ->
            val frame = FloatArray(pcm.channels)
            for (offset in pcm.samples.indices step pcm.channels) {
                if (offset % (4096 * pcm.channels) == 0) checkCancelled()
                pcm.samples.copyInto(frame, 0, offset, offset + pcm.channels)
                meter.accept(frame)
            }
            val measured = meter.finish()
            return BattleMeasurement(
                measured.integratedLufs ?: error("No measurable loudness. Choose a non-silent excerpt."),
                measured.truePeakDbtp ?: error("True-peak measurement unavailable"),
            )
        }
    }

    private suspend fun decode(context: Context, uri: Uri, startSeconds: Int): BattlePcm {
        require(uri.scheme == "content" || uri.scheme == "file") { "Select a local audio file" }
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            val index = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("Audio stream not found")
            extractor.selectTrack(index)
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: error("Unknown format")
            val startUs = startSeconds * 1_000_000L
            if (startSeconds > 0) extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val codec = MediaCodec.createDecoderByType(mime)
            decoder = codec
            codec.configure(format, null, null, 0)
            codec.start()
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            fun supported() = rate in 8_000..192_000 && channels in 1..2
            require(supported()) { "Comparison requires mono or stereo, 8–192 kHz" }
            var samples = FloatArray(rate * channels * 8)
            var used = 0
            var inputEnded = false
            var outputEnded = false
            val info = MediaCodec.BufferInfo()
            val deadline = SystemClock.elapsedRealtime() + 30_000L
            while (!outputEnded && used < samples.size) {
                currentCoroutineContext().ensureActive()
                check(SystemClock.elapsedRealtime() < deadline) { "Audio decoding timed out" }
                if (!inputEnded) {
                    val slot = codec.dequeueInputBuffer(10_000)
                    if (slot >= 0) {
                        val input = codec.getInputBuffer(slot) ?: error("Decoder input unavailable")
                        input.clear()
                        val size = extractor.readSampleData(input, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(slot, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEnded = true
                        } else {
                            codec.queueInputBuffer(slot, 0, size, extractor.sampleTime.coerceAtLeast(0L), 0)
                            extractor.advance()
                        }
                    }
                }
                when (val slot = codec.dequeueOutputBuffer(info, 10_000)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = codec.outputFormat
                        val newRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        val newChannels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        check(used == 0 || (newRate == rate && newChannels == channels)) { "Audio format changed during excerpt" }
                        rate = newRate
                        channels = newChannels
                        require(supported()) { "Unsupported decoded PCM format" }
                        if (used == 0) samples = FloatArray(rate * channels * 8)
                        encoding = if (f.containsKey(MediaFormat.KEY_PCM_ENCODING)) f.getInteger(MediaFormat.KEY_PCM_ENCODING)
                        else AudioFormat.ENCODING_PCM_16BIT
                    }
                    else -> if (slot >= 0) {
                        try {
                            val output = codec.getOutputBuffer(slot)
                            if (output != null && info.size > 0) {
                                output.order(ByteOrder.LITTLE_ENDIAN)
                                output.position(info.offset)
                                output.limit(info.offset + info.size)
                                val width = when (encoding) {
                                    AudioFormat.ENCODING_PCM_FLOAT, AudioFormat.ENCODING_PCM_32BIT -> 4
                                    AudioFormat.ENCODING_PCM_24BIT_PACKED -> 3
                                    AudioFormat.ENCODING_PCM_16BIT -> 2
                                    AudioFormat.ENCODING_PCM_8BIT -> 1
                                    else -> error("Unsupported PCM encoding")
                                }
                                var frameIndex = 0L
                                while (output.remaining() >= channels * width && used + channels <= samples.size) {
                                    val timestamp = info.presentationTimeUs + frameIndex++ * 1_000_000L / rate
                                    if (timestamp < startUs) {
                                        output.position(output.position() + channels * width)
                                        continue
                                    }
                                    repeat(channels) {
                                        val value = when (encoding) {
                                            AudioFormat.ENCODING_PCM_FLOAT -> output.float
                                            AudioFormat.ENCODING_PCM_32BIT -> output.int / 2_147_483_648f
                                            AudioFormat.ENCODING_PCM_16BIT -> output.short / 32768f
                                            AudioFormat.ENCODING_PCM_8BIT -> ((output.get().toInt() and 255) - 128) / 128f
                                            else -> {
                                                val raw = (output.get().toInt() and 255) or
                                                    ((output.get().toInt() and 255) shl 8) or ((output.get().toInt() and 255) shl 16)
                                                ((raw shl 8) shr 8) / 8_388_608f
                                            }
                                        }
                                        check(value.isFinite()) { "Invalid decoded sample" }
                                        samples[used++] = value
                                    }
                                }
                            }
                            outputEnded = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        } finally { codec.releaseOutputBuffer(slot, false) }
                    }
                }
            }
            require(used >= rate * channels * 2) { "Choose an excerpt with at least two seconds of audio" }
            return BattlePcm(samples.copyOf(used), rate, channels)
        } finally {
            runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            extractor.release()
        }
    }
}
