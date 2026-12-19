package dev.noloquideus.nothingplayer.equalizer.ffmpeg

/**
 * Bounded native FFmpeg audio backend.
 *
 * The first integration point is intentionally narrow: resampling interleaved
 * Float32 PCM through FFmpeg's native libswresample. It does not invoke a shell,
 * a command line, yt-dlp, or an external process. A future Media3 adapter can
 * feed decoded PCM blocks into [resample].
 */
class FfmpegAudioEngine constructor(
    private val backend: Backend,
) {
    interface Backend {
        val isAvailable: Boolean

        /** Returns interleaved Float32 PCM or null when the native operation fails. */
        fun resample(
            pcm: FloatArray,
            inputSampleRate: Int,
            outputSampleRate: Int,
            channels: Int,
            outputFramesCapacity: Int,
        ): FloatArray?
    }

    data class PcmFormat(val sampleRate: Int, val channels: Int)

    sealed interface Result {
        data class Success(val pcm: FloatArray, val format: PcmFormat) : Result
        data class Unavailable(val reason: String) : Result
        data class Rejected(val reason: String) : Result
        data class Failed(val reason: String) : Result
    }

    val isAvailable: Boolean get() = backend.isAvailable

    /**
     * Resamples one bounded PCM block. The input must be interleaved Float32.
     * No partial output is returned: malformed or failed operations are safe
     * failures, which lets the caller bypass this optional engine.
     */
    fun resample(pcm: FloatArray, input: PcmFormat, output: PcmFormat): Result {
        val validation = validate(pcm, input, output)
        if (validation != null) return Result.Rejected(validation)
        if (!backend.isAvailable) {
            return Result.Unavailable("Native FFmpeg libswresample is unavailable")
        }

        val inputFrames = pcm.size / input.channels
        val outputFrames = ((inputFrames.toLong() * output.sampleRate + input.sampleRate - 1L) / input.sampleRate)
            .coerceAtLeast(1L)
            .plus(RESAMPLER_DELAY_FRAMES)
        if (outputFrames > MAX_OUTPUT_FRAMES) {
            return Result.Rejected("PCM block would exceed the output frame limit")
        }

        val result = runCatching {
            backend.resample(pcm, input.sampleRate, output.sampleRate, input.channels, outputFrames.toInt())
        }.getOrNull() ?: return Result.Failed("Native FFmpeg resampling failed")
        if (result.isEmpty() || result.size % output.channels != 0) {
            return Result.Failed("Native FFmpeg returned an invalid PCM block")
        }
        return Result.Success(result, output)
    }

    private fun validate(pcm: FloatArray, input: PcmFormat, output: PcmFormat): String? {
        if (input.sampleRate !in MIN_SAMPLE_RATE..MAX_SAMPLE_RATE || output.sampleRate !in MIN_SAMPLE_RATE..MAX_SAMPLE_RATE) {
            return "Sample rate must be between $MIN_SAMPLE_RATE and $MAX_SAMPLE_RATE Hz"
        }
        if (input.channels !in 1..MAX_CHANNELS || output.channels != input.channels) {
            return "Only mono/stereo resampling with unchanged channel count is supported"
        }
        if (pcm.isEmpty() || pcm.size % input.channels != 0) {
            return "PCM must contain at least one complete interleaved frame"
        }
        if (pcm.size / input.channels > MAX_INPUT_FRAMES) {
            return "PCM block exceeds the ${MAX_INPUT_FRAMES}-frame limit"
        }
        return null
    }

    companion object {
        const val MIN_SAMPLE_RATE = 8_000
        const val MAX_SAMPLE_RATE = 192_000
        const val MAX_CHANNELS = 2
        const val MAX_INPUT_FRAMES = 16_384
        const val MAX_OUTPUT_FRAMES = 32_768
        private const val RESAMPLER_DELAY_FRAMES = 64L

        fun create(): FfmpegAudioEngine = FfmpegAudioEngine(NativeBackend)

        private object NativeBackend : Backend {
            override val isAvailable: Boolean by lazy(FfmpegNative::isAvailable)

            override fun resample(
                pcm: FloatArray,
                inputSampleRate: Int,
                outputSampleRate: Int,
                channels: Int,
                outputFramesCapacity: Int,
            ): FloatArray? = FfmpegNative.resample(
                pcm,
                inputSampleRate,
                outputSampleRate,
                channels,
                outputFramesCapacity,
            )
        }
    }
}
