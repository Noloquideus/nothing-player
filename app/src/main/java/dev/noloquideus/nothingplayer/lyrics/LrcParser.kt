package dev.noloquideus.nothingplayer.lyrics

data class LrcLine(val timeMs: Long, val text: String)

object LrcParser {
    private val timestamp = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]\\s*(.*)")

    fun parse(value: String): List<LrcLine> = value.lineSequence().mapNotNull { line ->
        val match = timestamp.matchEntire(line.trim()) ?: return@mapNotNull null
        val minutes = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
        val seconds = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
        val fraction = match.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        LrcLine(minutes * 60_000L + seconds * 1_000L + fraction, match.groupValues[4])
    }.sortedBy { it.timeMs }.toList()

    fun isLrc(value: String): Boolean = parse(value).isNotEmpty()

    fun lineAt(lines: List<LrcLine>, positionMs: Long): Int =
        lines.indexOfLast { it.timeMs <= positionMs }
}
