package dev.noloquideus.nothingplayer.equalizer

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin

/**
 * Bounded, uncompressed RIFF/WAVE import. The impulse is never played as a
 * sound. Only its mono or stereo FIR taps are loaded into the convolution DSP.
 */
object ConvolutionWav {
    const val MAX_BYTES = 1_048_576
    const val MAX_SOURCE_TAPS = 16_384
    const val MAX_RUNTIME_TAPS = 32_768
    const val MIN_RATE = 8_000
    const val MAX_RATE = 192_000

    fun read(input: InputStream): ConvolutionImpulseResponse {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) continue
            require(output.size() + count <= MAX_BYTES) { "Impulse file exceeds 1 MiB" }
            output.write(buffer, 0, count)
        }
        return parse(output.toByteArray())
    }

    fun parse(bytes: ByteArray): ConvolutionImpulseResponse {
        require(bytes.size in 12..MAX_BYTES) { "Invalid or oversized WAV" }
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun tag(offset: Int) = String(bytes, offset, 4, Charsets.US_ASCII)
        fun u16(offset: Int) = b.getShort(offset).toInt() and 0xffff
        fun u32(offset: Int) = b.getInt(offset).toLong() and 0xffffffffL
        require(tag(0) == "RIFF" && tag(8) == "WAVE") { "Select a RIFF/WAVE impulse response" }
        val end = u32(4) + 8
        require(end in 12L..bytes.size.toLong()) { "Incomplete WAV file" }
        var fmt = -1
        var fmtSize = 0
        var data = -1
        var dataSize = 0
        var at = 12
        while (at.toLong() < end) {
            require(at.toLong() + 8 <= end) { "Incomplete WAV chunk" }
            val length = u32(at + 4)
            val payload = at + 8
            val next = payload.toLong() + length + (length and 1L)
            require(next <= end) { "Incomplete WAV chunk" }
            when (tag(at)) {
                "fmt " -> {
                    require(fmt == -1) { "Multiple WAV formats" }
                    fmt = payload
                    fmtSize = length.toInt()
                }
                "data" -> {
                    require(data == -1) { "Multiple WAV data chunks" }
                    data = payload
                    dataSize = length.toInt()
                }
            }
            at = next.toInt()
        }
        require(fmt >= 0 && fmtSize >= 16 && data >= 0) { "Missing WAV format or audio data" }
        var encoding = u16(fmt)
        if (encoding == 0xfffe) {
            require(fmtSize >= 40 && u16(fmt + 16) >= 22) { "Invalid extensible WAV format" }
            val guidSuffix = byteArrayOf(0, 0, 0, 0, 0x10, 0, 0x80.toByte(), 0, 0, 0xaa.toByte(), 0, 0x38, 0x9b.toByte(), 0x71)
            require(bytes.copyOfRange(fmt + 26, fmt + 40).contentEquals(guidSuffix)) { "Unsupported extensible WAV subformat" }
            encoding = u16(fmt + 24)
            require(u16(fmt + 18) == u16(fmt + 14)) { "Packed valid-bit WAV is not supported" }
        }
        val channels = u16(fmt + 2)
        val rate = u32(fmt + 4)
        val blockAlign = u16(fmt + 12)
        val bits = u16(fmt + 14)
        require(channels in 1..2) { "Impulse must be mono or stereo" }
        require(rate in MIN_RATE.toLong()..MAX_RATE.toLong()) { "Unsupported impulse sample rate" }
        require((encoding == 1 && bits in listOf(16, 24, 32)) || (encoding == 3 && bits == 32)) {
            "Use 16/24/32-bit PCM or 32-bit float WAV"
        }
        val width = bits / 8
        require(blockAlign == channels * width && dataSize % blockAlign == 0) { "Misaligned WAV samples" }
        require(u32(fmt + 8) == rate * blockAlign) { "Invalid WAV byte rate" }
        val frames = dataSize / blockAlign
        require(frames in 1..MAX_SOURCE_TAPS) { "Impulse must contain 1 to 16,384 samples per channel" }
        val taps = List(channels) { FloatArray(frames) }
        for (frame in 0 until frames) for (channel in 0 until channels) {
            val offset = data + frame * blockAlign + channel * width
            val value = when {
                encoding == 3 -> b.getFloat(offset)
                bits == 16 -> b.getShort(offset) / 32768f
                bits == 24 -> {
                    val raw = (bytes[offset].toInt() and 255) or
                        ((bytes[offset + 1].toInt() and 255) shl 8) or
                        (bytes[offset + 2].toInt() shl 16)
                    raw / 8388608f
                }
                else -> (b.getInt(offset) / 2147483648.0).toFloat()
            }
            require(value.isFinite() && abs(value) <= 16f) { "Invalid impulse sample" }
            taps[channel][frame] = value
        }
        require(taps.any { row -> row.any { abs(it) > 1e-10f } }) { "The impulse response is silent" }
        return ConvolutionImpulseResponse.perChannel(rate.toInt(), taps)
    }

    /** Conservative amplitude bound: never boost an imported IR above unity. */
    fun safeScale(taps: List<FloatArray>): Float {
        val maxSum = taps.maxOf { row -> row.sumOf { abs(it.toDouble()) } }
        return if (maxSum > 1.0) (1.0 / maxSum).toFloat() else 1f
    }

    fun safeAttenuationDb(response: ConvolutionImpulseResponse): Float = 20f * log10(safeScale(response.channels.map { it.toFloatArray() }))

    /**
     * Windowed-sinc conversion with downsampling anti-aliasing. Preserve the
     * discrete-time impulse area (filter gain) across different sample rates.
     * A stereo IR is averaged for mono; mono is shared across stereo.
     */
    fun forPlayback(response: ConvolutionImpulseResponse, rate: Int, channels: Int): List<FloatArray> {
        require(rate in MIN_RATE..MAX_RATE && channels in 1..2) { "Impulse requires mono/stereo PCM at 8–192 kHz" }
        val sourceRate = response.sampleRate
        require(sourceRate in MIN_RATE..MAX_RATE)
        val mapped = when {
            response.channels.size == 1 -> List(channels) { response.channels[0].toFloatArray() }
            channels == 1 -> listOf(FloatArray(response.tapCount) {
                (response.channels[0].getOrElse(it) { 0f } + response.channels[1].getOrElse(it) { 0f }) * .5f
            })
            else -> response.channels.map { it.toFloatArray() }
        }
        val converted = mapped.map { resample(it, sourceRate, rate) }
        val gain = safeScale(converted)
        return converted.map { row -> FloatArray(row.size) { row[it] * gain } }
    }

    private fun resample(taps: FloatArray, sourceRate: Int, targetRate: Int): FloatArray {
        if (sourceRate == targetRate || taps.size == 1) return taps
        val ratio = targetRate.toDouble() / sourceRate
        val count = ceil(taps.size * ratio).toInt().coerceAtLeast(1)
        require(count <= MAX_RUNTIME_TAPS) { "Impulse is too long at the playback sample rate" }
        val cutoff = minOf(1.0, ratio)
        val radius = ceil(16.0 / cutoff).toInt().coerceAtMost(384)
        return FloatArray(count) { index ->
            val t = index / ratio
            val center = t.toInt()
            var value = 0.0
            for (j in (center - radius).coerceAtLeast(0)..(center + radius).coerceAtMost(taps.lastIndex)) {
                val x = t - j
                if (abs(x) > radius) continue
                val phase = PI * x * cutoff
                val sinc = if (abs(phase) < 1e-12) 1.0 else sin(phase) / phase
                val window = .5 + .5 * cos(PI * x / radius)
                value += taps[j] * sinc * cutoff * window / ratio
            }
            value.toFloat()
        }
    }
}
