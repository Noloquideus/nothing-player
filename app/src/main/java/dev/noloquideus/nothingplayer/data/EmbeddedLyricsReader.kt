package dev.noloquideus.nothingplayer.data

import java.io.InputStream
import java.nio.charset.Charset

/** Small dependency-free reader for the ID3 USLT/SYLT lyric frames used by MP3 files. */
internal object EmbeddedLyricsReader {
    data class Result(val plain: String = "", val lrc: String = "")

    fun read(input: InputStream, maxTagBytes: Int = 16 * 1024 * 1024): Result {
        val header = ByteArray(10)
        if (input.readFully(header) != 10 || header.copyOfRange(0, 3).decodeToString() != "ID3") return Result()
        val major = header[3].toInt() and 0xff
        if (major !in 2..4) return Result()
        val tagSize = synchsafe(header, 6).coerceAtMost(maxTagBytes)
        val payload = ByteArray(tagSize)
        val read = input.readAtMost(payload)
        var offset = if (header[5].toInt() and 0x40 != 0) extendedHeaderSize(payload, major) else 0
        var plain = ""
        var lrc = ""
        while (offset + (if (major == 2) 6 else 10) <= read) {
            val idLength = if (major == 2) 3 else 4
            val frameHeader = if (major == 2) 6 else 10
            val id = payload.copyOfRange(offset, offset + idLength).decodeToString()
            if (id.all { it == '\u0000' || it == ' ' }) break
            val size = if (major == 2) u24(payload, offset + 3) else if (major == 4) synchsafe(payload, offset + 4) else u32(payload, offset + 4)
            if (size <= 0 || offset + frameHeader + size > read) break
            val body = payload.copyOfRange(offset + frameHeader, offset + frameHeader + size)
            when (id) {
                "USLT" -> plain = plain.ifBlank { parseUslt(body) }
                "SYLT" -> lrc = lrc.ifBlank { parseSylt(body) }
            }
            offset += frameHeader + size
        }
        if (plain.isBlank() && lrc.isNotBlank()) plain = lrcToPlain(lrc)
        return Result(plain.trim(), lrc.trim())
    }

    private fun parseUslt(body: ByteArray): String {
        if (body.isEmpty()) return ""
        val encoding = body[0].toInt() and 0xff
        val separator = if (encoding == 1 || encoding == 2) byteArrayOf(0, 0) else byteArrayOf(0)
        val start = 1 + 3
        val descriptionEnd = indexOf(body, separator, start).takeIf { it >= 0 } ?: return ""
        val textStart = descriptionEnd + separator.size
        return decode(body.copyOfRange(textStart, body.size), encoding)
    }

    private fun parseSylt(body: ByteArray): String {
        if (body.size < 6) return ""
        val encoding = body[0].toInt() and 0xff
        val timestampFormat = body[4].toInt() and 0xff
        if (timestampFormat != 2 && timestampFormat != 1) return ""
        val separator = if (encoding == 1 || encoding == 2) byteArrayOf(0, 0) else byteArrayOf(0)
        val descriptorEnd = indexOf(body, separator, 6).takeIf { it >= 0 } ?: return ""
        var cursor = descriptorEnd + separator.size
        val lines = mutableListOf<Pair<Long, String>>()
        while (cursor < body.size) {
            val textEnd = indexOf(body, separator, cursor).takeIf { it >= 0 } ?: break
            val text = decode(body.copyOfRange(cursor, textEnd), encoding).trim()
            cursor = textEnd + separator.size
            if (cursor + 4 > body.size) break
            val timestamp = u32(body, cursor)
            cursor += 4
            if (text.isNotBlank()) lines += timestamp.toLong() to text
        }
        return lines.joinToString("\n") { (time, text) ->
            val millis = if (timestampFormat == 1) time else time * 26L
            "[${millis / 60_000}:${((millis % 60_000) / 10).toString().padStart(3, '0')}]$text"
        }
    }

    private fun lrcToPlain(lrc: String) = lrc.lineSequence()
        .map { it.replace(Regex("^\\s*\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?]"), "").trim() }
        .filter(String::isNotBlank)
        .joinToString("\n")

    private fun decode(bytes: ByteArray, encoding: Int): String = runCatching {
        when (encoding) {
            1 -> bytes.toString(Charsets.UTF_16)
            2 -> bytes.toString(Charsets.UTF_16BE)
            3 -> bytes.toString(Charsets.UTF_8)
            else -> bytes.toString(Charset.forName("ISO-8859-1"))
        }
    }.getOrDefault("").trim('\u0000', '\uFEFF')

    private fun indexOf(bytes: ByteArray, needle: ByteArray, from: Int): Int {
        outer@ for (i in from..(bytes.size - needle.size)) {
            for (j in needle.indices) if (bytes[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }

    private fun extendedHeaderSize(payload: ByteArray, major: Int): Int {
        if (payload.size < 4) return 0
        val size = if (major == 4) synchsafe(payload, 0) else u32(payload, 0)
        return (if (major == 4) 4 else 4) + size
    }

    private fun synchsafe(bytes: ByteArray, at: Int) = (0..3).fold(0) { value, index -> (value shl 7) or (bytes.getOrNull(at + index)?.toInt()?.and(0x7f) ?: 0) }
    private fun u24(bytes: ByteArray, at: Int) = (bytes[at].toInt() and 0xff shl 16) or ((bytes[at + 1].toInt() and 0xff) shl 8) or (bytes[at + 2].toInt() and 0xff)
    private fun u32(bytes: ByteArray, at: Int) = ((bytes[at].toLong() and 0xff) shl 24 or ((bytes[at + 1].toLong() and 0xff) shl 16) or ((bytes[at + 2].toLong() and 0xff) shl 8) or (bytes[at + 3].toLong() and 0xff)).toInt()
    private fun InputStream.readFully(target: ByteArray): Int { var total = 0; while (total < target.size) { val n = read(target, total, target.size - total); if (n < 0) break; total += n }; return total }
    private fun InputStream.readAtMost(target: ByteArray): Int { var total = 0; while (total < target.size) { val n = read(target, total, target.size - total); if (n < 0) break; total += n }; return total }
}
