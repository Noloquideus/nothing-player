package dev.noloquideus.nothingplayer.playback

import java.io.File
import java.io.FileInputStream
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern
import kotlin.math.pow

/** Reads common ReplayGain comments without changing files or relying on a tag library. */
internal object ReplayGain {
    private val gainPattern = Pattern.compile(
        "(?im)replaygain_(?:track|album)_gain\\s*[:=]\\s*([+-]?[0-9]+(?:\\.[0-9]+)?)\\s*dB",
    )

    fun multiplier(context: android.content.Context, uri: android.net.Uri): Float {
        return runCatching {
            val bytes = ByteArray(2 * 1024 * 1024)
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                var offset = 0
                while (offset < bytes.size) {
                    val read = input.read(bytes, offset, bytes.size - offset)
                    if (read <= 0) break
                    offset += read
                }
                val text = String(bytes, 0, offset, StandardCharsets.ISO_8859_1)
                val db = gainPattern.matcher(text).run { if (find()) group(1)?.toFloatOrNull() else null } ?: return@runCatching 1f
                // Positive ReplayGain is capped at unity to avoid clipping. The
                // limiter in EqualizerController handles EQ-induced peaks.
                (10f.pow(db / 20f)).coerceIn(0.25f, 1f)
            }
        }.getOrDefault(1f)
    }
}
