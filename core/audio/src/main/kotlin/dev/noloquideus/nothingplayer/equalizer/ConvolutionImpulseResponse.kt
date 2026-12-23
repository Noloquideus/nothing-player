package dev.noloquideus.nothingplayer.equalizer

/**
 * Immutable finite impulse response used by [FirConvolutionAudioProcessor].
 *
 * A single channel IR is applied independently to every output channel. For
 * multichannel IRs, the number of IRs must match the PCM channel count.
 * Sample rate 0 means that the IR is rate-independent and may be used for any
 * PCM sample rate.
 */
class ConvolutionImpulseResponse(
    val sampleRate: Int,
    channels: List<List<Float>>,
) {
    val channels: List<List<Float>> = channels.map { it.toList() }

    init {
        require(sampleRate >= 0) { "sampleRate must be non-negative" }
        require(this.channels.isNotEmpty()) { "At least one IR channel is required" }
        require(this.channels.size <= MAX_CHANNELS) { "Too many IR channels" }
        this.channels.forEach { taps ->
            require(taps.isNotEmpty()) { "An IR must contain at least one tap" }
            require(taps.size <= MAX_TAP_COUNT) {
                "IR has ${taps.size} taps; maximum is $MAX_TAP_COUNT"
            }
            require(taps.all(Float::isFinite)) { "IR taps must be finite" }
        }
    }

    val tapCount: Int
        get() = channels.maxOf(List<Float>::size)

    /** Returns a defensive primitive copy for the requested PCM channel. */
    fun tapsForChannel(channel: Int, pcmChannelCount: Int): FloatArray {
        require(channel in 0 until pcmChannelCount) { "Invalid PCM channel: $channel" }
        require(channels.size == 1 || channels.size == pcmChannelCount) {
            "IR has ${channels.size} channels, PCM has $pcmChannelCount"
        }
        return channels[if (channels.size == 1) 0 else channel].toFloatArray()
    }

    companion object {
        /** Keeps the direct FIR implementation bounded for real-time playback. */
        const val MAX_TAP_COUNT: Int = 65_536
        const val MAX_CHANNELS: Int = 8

        fun mono(sampleRate: Int, taps: FloatArray): ConvolutionImpulseResponse =
            ConvolutionImpulseResponse(sampleRate, listOf(taps.toList()))

        fun perChannel(sampleRate: Int, taps: List<FloatArray>): ConvolutionImpulseResponse =
            ConvolutionImpulseResponse(sampleRate, taps.map(FloatArray::toList))

        fun identity(sampleRate: Int = 0, channelCount: Int = 1): ConvolutionImpulseResponse {
            require(channelCount > 0) { "channelCount must be positive" }
            return ConvolutionImpulseResponse(
                sampleRate = sampleRate,
                channels = List(channelCount) { listOf(1f) },
            )
        }
    }
}
