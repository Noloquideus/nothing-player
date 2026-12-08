package dev.noloquideus.nothingplayer.glyph

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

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
        GlyphMode.PULSE -> pulse(fft, size)
        GlyphMode.VU_METER -> vuMeter(fft, size)
        GlyphMode.RIPPLE -> ripple(fft, size)
        GlyphMode.STARFIELD -> starfield(fft, size)
        GlyphMode.DUAL_BARS -> dualBars(fft, size)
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

    private fun pulse(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 1, 24)
        val center = (size - 1) / 2f
        val radius = 1f + energy * center
        return frame(size) { x, y ->
            val distance = hypot(x - center, y - center)
            (1f - abs(distance - radius) / 1.4f).coerceIn(0f, 1f) * (0.35f + energy * 0.65f)
        }
    }

    private fun vuMeter(fft: ByteArray?, size: Int): GlyphFrame {
        val level = frequencyEnergy(fft, 1, 24)
        val half = size / 2
        return frame(size) { x, y ->
            val distance = minOf(x, size - 1 - x)
            val height = (level * size * (0.65f + distance / size.toFloat() * 0.35f)).roundToInt()
            if (y >= size - height) level else 0f
        }
    }

    private fun ripple(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 1, 18)
        val bass = frequencyEnergy(fft, 1, 6)
        val center = (size - 1) / 2f
        return frame(size) { x, y ->
            val distance = hypot(x - center, y - center)
            val ringA = (1f - abs(distance - (1f + energy * center)) / 1.25f).coerceIn(0f, 1f)
            val ringB = (1f - abs(distance - (3f + bass * center)) / 1.25f).coerceIn(0f, 1f)
            max(ringA * energy, ringB * bass)
        }
    }

    private fun starfield(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 2, 28)
        return frame(size) { x, y ->
            val seed = (x * 31 + y * 17 + x * y * 7) % 29
            val threshold = 0.72f - (seed / 100f)
            if (energy > threshold) (energy - threshold).coerceIn(0f, 1f) * 3f else 0f
        }
    }

    private fun dualBars(fft: ByteArray?, size: Int): GlyphFrame {
        val low = frequencyEnergy(fft, 1, 8)
        val high = frequencyEnergy(fft, 12, 36)
        return frame(size) { x, y ->
            val centerDistance = abs(x - (size - 1) / 2f) / size
            val lowHeight = (low * size * (1f - centerDistance)).roundToInt()
            val highHeight = (high * size * (0.7f + centerDistance)).roundToInt()
            when {
                y >= size - lowHeight -> low
                y < highHeight -> high
                else -> 0f
            }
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
