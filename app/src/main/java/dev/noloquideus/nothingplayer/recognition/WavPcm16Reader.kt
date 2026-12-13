package dev.noloquideus.nothingplayer.recognition

import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Reads the converter's PCM payload using RIFF chunks instead of a fixed 44-byte offset. */
internal object WavPcm16Reader {
    fun read(file: File, maxSamples: Int): ShortArray = file.inputStream().buffered().use { input ->
        require(input.readFourCc() == "RIFF") { "Invalid WAV header" }
        input.readU32()
        require(input.readFourCc() == "WAVE") { "Invalid WAV format" }
        var formatSeen = false
        while (true) {
            val chunk = input.readFourCcOrNull() ?: error("WAV data chunk missing")
            val size = input.readU32()
            require(size in 0..250_000_000L) { "WAV chunk is too large" }
            when (chunk) {
                "fmt " -> {
                    require(size >= 16) { "Invalid WAV format chunk" }
                    val format = input.readU16()
                    val channels = input.readU16()
                    val sampleRate = input.readU32()
                    input.skipExact(6)
                    val bits = input.readU16()
                    input.skipExact(size - 16)
                    require(format == 1 && channels == 1 && sampleRate == 16_000L && bits == 16) {
                        "Unsupported WAV PCM format"
                    }
                    formatSeen = true
                }
                "data" -> {
                    require(formatSeen) { "WAV format chunk missing" }
                    require(size % 2L == 0L) { "Odd PCM data size" }
                    val bytes = input.readNBytes(minOf(size, maxSamples.toLong() * 2).toInt())
                    require(bytes.size >= 16_000 * 2) { "Audio is too short" }
                    val shorts = ShortArray(bytes.size / 2)
                    ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
                    return@use shorts
                }
                else -> input.skipExact(size)
            }
            if (size and 1L != 0L) input.skipExact(1)
        }
        error("WAV data chunk missing")
    }

    private fun InputStream.readFourCc(): String = readFourCcOrNull() ?: error("Unexpected end of WAV")
    private fun InputStream.readFourCcOrNull(): String? {
        val bytes = readNBytes(4)
        if (bytes.isEmpty()) return null
        require(bytes.size == 4) { "Truncated WAV chunk" }
        return bytes.toString(Charsets.US_ASCII)
    }
    private fun InputStream.readU16(): Int {
        val bytes = readNBytes(2)
        require(bytes.size == 2) { "Truncated WAV field" }
        return (bytes[0].toInt() and 0xff) or ((bytes[1].toInt() and 0xff) shl 8)
    }
    private fun InputStream.readU32(): Long = readU16().toLong() or (readU16().toLong() shl 16)
    private fun InputStream.skipExact(count: Long) {
        require(count >= 0) { "Invalid WAV chunk size" }
        var remaining = count
        while (remaining > 0) {
            val skipped = skip(remaining)
            if (skipped <= 0) {
                require(read() >= 0) { "Truncated WAV chunk" }
                remaining--
            } else remaining -= skipped
        }
    }
}
