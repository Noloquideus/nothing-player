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
        GlyphMode.HEARTBEAT -> heartbeat(fft, size)
        GlyphMode.VINYL -> vinyl(fft, size)
        GlyphMode.BLACK_HOLE -> blackHole(fft, size)
        GlyphMode.RAIN -> rain(fft, size)
        GlyphMode.FIREWORKS -> fireworks(fft, size)
        GlyphMode.DNA -> dna(fft, size)
        GlyphMode.EQUALIZER -> equalizer(fft, size)
        GlyphMode.PROGRESS -> progress(fft, size)
        GlyphMode.BASS_DROP -> bassDrop(fft, size)
    }

    fun custom(preset: CustomGlyphPreset, waveform: ByteArray?, fft: ByteArray?, size: Int = 13): GlyphFrame {
        val signal = when (preset.reaction) {
            GlyphReaction.STATIC -> 1f
            GlyphReaction.BEAT -> frequencyEnergy(fft, 1, 8)
            GlyphReaction.BASS -> frequencyEnergy(fft, 1, 14)
            GlyphReaction.SPECTRUM -> frequencyEnergy(fft, 1, 36)
            GlyphReaction.WAVE -> waveformEnergy(waveform)
            GlyphReaction.PULSE -> frequencyEnergy(fft, 1, 24)
        }
        val smoothed = (signal * (1f - preset.smoothing) + 0.5f * preset.smoothing)
        val gain = if (preset.reaction == GlyphReaction.STATIC) 1f else (0.25f + smoothed * 0.75f * preset.sensitivity)
        if (preset.phoneProfile != null) return preset.previewFrame(gain)
        return frame(size) { x, y -> preset.mask.getOrElse(y * size + x) { 0f } * gain }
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

    private fun heartbeat(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 1, 12)
        val center = (size - 1) / 2f
        return frame(size) { x, y ->
            val nx = (x - center) / center
            val ny = (y - center) / center
            val heart = kotlin.math.abs(nx * nx + ny * ny - 0.55f * kotlin.math.sin(nx * 2.4f))
            (1f - heart * 5f).coerceIn(0f, 1f) * (0.3f + energy * 0.7f)
        }
    }

    private fun vinyl(fft: ByteArray?, size: Int): GlyphFrame {
        val bass = frequencyEnergy(fft, 1, 10)
        val center = (size - 1) / 2f
        val rotation = ((System.nanoTime() / 1_000_000L) / 120L % 360L).toFloat() * Math.PI.toFloat() / 180f
        return frame(size) { x, y ->
            val distance = hypot(x - center, y - center)
            val angle = kotlin.math.atan2(y - center, x - center) + rotation
            val ring = (1f - abs(distance - (center * 0.72f)) / 1.15f).coerceIn(0f, 1f)
            val groove = (0.55f + 0.45f * sin(angle * 7f)).coerceIn(0f, 1f)
            max(ring * groove, if (distance < center * 0.18f) bass * 0.25f else 0f)
        }
    }

    private fun blackHole(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 1, 24)
        val center = (size - 1) / 2f
        return frame(size) { x, y ->
            val distance = hypot(x - center, y - center)
            val outer = (1f - abs(distance - center * (0.35f + energy * 0.35f)) / 1.3f).coerceIn(0f, 1f)
            if (distance < center * 0.22f) 0f else outer * (0.35f + energy * 0.65f)
        }
    }

    private fun rain(fft: ByteArray?, size: Int): GlyphFrame {
        val time = (System.nanoTime() / 1_000_000L) / 180L
        return frame(size) { x, y ->
            val bin = 1 + x * 4
            val level = frequencyEnergy(fft, bin, bin + 4)
            val head = ((time + x * 3) % (size + 5)).toInt() - 3
            val distance = kotlin.math.abs(y - head)
            if (distance <= 2) (1f - distance / 3f) * level else 0f
        }
    }

    private fun fireworks(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 1, 18)
        val center = (size - 1) / 2f
        val rotation = ((System.nanoTime() / 1_000_000L) / 240L % 360L).toFloat() * Math.PI.toFloat() / 180f
        return frame(size) { x, y ->
            val dx = x - center
            val dy = y - center
            val distance = hypot(dx, dy)
            val angle = kotlin.math.atan2(dy, dx) + rotation
            val spoke = (1f - abs(sin(angle * 6f)) * 4f).coerceIn(0f, 1f)
            val radius = (1f - abs(distance - (1f + energy * center)) / 1.3f).coerceIn(0f, 1f)
            spoke * radius * energy
        }
    }

    private fun dna(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 8, 32)
        val phase = (System.nanoTime() / 1_000_000L) / 240f
        return frame(size) { x, y ->
            val waveA = centerLine(y, size) + sin(x * 0.85f + phase) * (size * 0.25f)
            val waveB = centerLine(y, size) - sin(x * 0.85f + phase) * (size * 0.25f)
            val strand = min(abs(y - waveA), abs(y - waveB))
            (1f - strand / 1.2f).coerceIn(0f, 1f) * (0.3f + energy * 0.7f)
        }
    }

    private fun equalizer(fft: ByteArray?, size: Int): GlyphFrame {
        return frame(size) { x, y ->
            val level = frequencyEnergy(fft, 1 + x * 2, 5 + x * 3)
            val height = (level * size).roundToInt()
            if (y >= size - height) level else 0f
        }
    }

    private fun progress(fft: ByteArray?, size: Int): GlyphFrame {
        val energy = frequencyEnergy(fft, 1, 36)
        val center = (size - 1) / 2f
        val sweep = energy * Math.PI.toFloat() * 2f
        return frame(size) { x, y ->
            val distance = hypot(x - center, y - center)
            val angle = (kotlin.math.atan2(y - center, x - center) + Math.PI.toFloat() * 2f) % (Math.PI.toFloat() * 2f)
            val ring = (1f - abs(distance - center * 0.72f) / 1.2f).coerceIn(0f, 1f)
            if (angle <= sweep) ring * (0.35f + energy * 0.65f) else ring * 0.12f
        }
    }

    private fun bassDrop(fft: ByteArray?, size: Int): GlyphFrame {
        val bass = frequencyEnergy(fft, 1, 8)
        val center = (size - 1) / 2f
        return frame(size) { x, y ->
            val spread = (bass * center * 0.9f).coerceAtLeast(1f)
            val dx = abs(x - center)
            val distance = hypot(dx, (size - 1 - y).toFloat())
            (1f - abs(distance - spread) / 1.8f).coerceIn(0f, 1f) * bass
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

    private fun waveformEnergy(waveform: ByteArray?): Float {
        if (waveform == null || waveform.isEmpty()) return 0f
        return waveform.maxOf { abs((it.toInt() and 0xFF) - 128) } / 128f
    }

    private fun centerLine(value: Int, size: Int): Float = (size - 1) / 2f

    private fun magnitude(fft: ByteArray, bin: Int): Float {
        val real = fft.getOrElse(bin * 2) { 0 }.toFloat()
        val imaginary = fft.getOrElse(bin * 2 + 1) { 0 }.toFloat()
        return (hypot(real, imaginary) / 128f).coerceIn(0f, 1f)
    }
}
