package dev.noloquideus.nothingplayer.glyph

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object GlyphFrameRenderer {
    fun render(
        mode: GlyphMode,
        waveform: ByteArray?,
        fft: ByteArray?,
        size: Int = 13,
    ): GlyphFrame = when (mode) {
        GlyphMode.BEAT -> beat(fft, size)
        GlyphMode.BASS -> bass(fft, size)
        GlyphMode.WAVE -> wave(waveform, size)
        GlyphMode.SPECTRUM -> spectrum(fft, size)
    }

    private fun beat(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 1, 8)
        val center = (size - 1) / 2f
        val radius = max(0.7f, energy * center)
        return frame(size) { x, y ->
            val distance = hypot(x - center, y - center)
            (1f - abs(distance - radius) / 1.8f).coerceIn(0f, 1f) * energy
        }
    }

    private fun bass(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 1, 14)
        val center = (size - 1) / 2f
        return frame(size) { x, y ->
            val distance = hypot(x - center, y - center) / max(1f, center)
            val ring = (1f - abs((distance * 3f) % 1f - 0.5f) * 2f).coerceIn(0f, 1f)
            ring * energy
        }
    }

    private fun wave(waveform: ByteArray?, size: Int): GlyphFrame {
        if (waveform == null || waveform.isEmpty()) return GlyphFrame.blank(size)
        val points = IntArray(size) { x ->
            val index = (x.toFloat() / (size - 1).coerceAtLeast(1) * (waveform.size - 1)).roundToInt()
            val normalized = ((waveform[index].toInt() and 0xFF) - 128) / 128f
            ((1f - (normalized + 1f) / 2f) * (size - 1)).roundToInt().coerceIn(0, size - 1)
        }
        return frame(size) { x, y -> (1f - abs(y - points[x]) / 2f).coerceIn(0f, 1f) }
    }

    private fun spectrum(fft: ByteArray?, size: Int): GlyphFrame {
        if (fft == null || fft.size < 4) return GlyphFrame.blank(size)
        val bars = FloatArray(size) { column ->
            val bin = 1 + (column * ((fft.size / 2 - 2).coerceAtLeast(1)) / size)
            magnitude(fft, bin).coerceIn(0f, 1f)
        }
        return frame(size) { x, y ->
            val litRows = (bars[x] * size).roundToInt()
            if (y >= size - litRows) bars[x] else 0f
        }
    }

    private fun frame(size: Int, pixel: (x: Int, y: Int) -> Float): GlyphFrame =
        GlyphFrame(size, size, List(size * size) { index -> pixel(index % size, index / size).coerceIn(0f, 1f) })

    private fun frequencyEnergy(fft: ByteArray?, from: Int, to: Int): Float {
        if (fft == null || fft.size < 4) return 0f
        val upper = min(to, fft.size / 2 - 1)
        if (upper < from) return 0f
        return (from..upper).maxOfOrNull { magnitude(fft, it).toDouble() }?.toFloat() ?: 0f
    }

    private fun magnitude(fft: ByteArray, bin: Int): Float {
        val real = fft.getOrElse(bin * 2) { 0 }.toFloat()
        val imaginary = fft.getOrElse(bin * 2 + 1) { 0 }.toFloat()
        return (hypot(real, imaginary) / 128f).coerceIn(0f, 1f)
    }
}
