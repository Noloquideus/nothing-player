package dev.noloquideus.nothingplayer.progress

import dev.noloquideus.nothingplayer.glyph.AudioAnalysisFrame
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Screen-only response curve. Keep it independent from Glyph mode and DSP gain.
 * Waveform reads actual time-domain samples; Equalizer/Radial use frequency bands.
 */
internal object ProgressSignal {
    const val COUNT = 48

    fun levels(style: ProgressBarStyle, frame: AudioAnalysisFrame): FloatArray {
        val wave = frame.waveform
        val spectrum = frame.spectrum
        if (style == ProgressBarStyle.WAVEFORM && wave.isNotEmpty() || spectrum.isEmpty()) {
            if (wave.isEmpty()) return FloatArray(COUNT)
            val rms = sqrt(wave.sumOf { (safe(it) * safe(it)).toDouble() }.toFloat() / wave.size)
            val energy = waveResponse(rms)
            return FloatArray(COUNT) { i ->
                val from = i * wave.size / COUNT
                val to = ((i + 1) * wave.size / COUNT).coerceIn(from + 1, wave.size)
                var sum = 0f
                for (j in from until to) { val sample = safe(wave[j]); sum += sample * sample }
                (waveResponse(sqrt(sum / (to - from))) * .58f + energy * .42f).coerceIn(0f, 1f)
            }
        }
        // The shared capture has linearly spaced FFT bins. Give more screen space
        // to the lower frequencies and expand quiet bands without normalizing away beats.
        val peak = spectrum.maxOf { abs(safe(it)) }
        val reference = maxOf(.32f, peak)
        val low = spectrum.take(6).map { safe(it).coerceAtLeast(0f) }.average().toFloat()
        val pulse = (waveResponse(frame.rms) * .55f + waveResponse(low) * .45f + if (frame.beatDetected) .18f else 0f).coerceIn(0f, 1f)
        val pulseWeight = if (style == ProgressBarStyle.RADIAL) .72f else .52f
        return FloatArray(COUNT) { i ->
            val position = (i.toFloat() / (COUNT - 1)).pow(1.7f) * spectrum.lastIndex
            val left = position.toInt()
            val right = (left + 1).coerceAtMost(spectrum.lastIndex)
            val sample = (safe(spectrum[left]) + (safe(spectrum[right]) - safe(spectrum[left])) * (position - left)).coerceAtLeast(0f)
            val absolute = response(sample)
            val relative = response(sample / reference)
            ((absolute * .68f + relative * .32f) * (1f - pulseWeight) + pulse * pulseWeight).coerceIn(0f, 1f)
        }
    }

    fun adjustIntensity(level: Float, intensity: Float): Float = 1f - (1f - level.coerceIn(0f, 1f)).pow(progressIntensity(intensity))

    fun levelAt(mode: ProgressReactionMode, levels: FloatArray, index: Int, count: Int, playedCount: Int): Float =
        when (mode) {
            ProgressReactionMode.OFF -> 0f
            ProgressReactionMode.PLAYED -> playedLevel(levels, index, playedCount)
            ProgressReactionMode.ALL -> playedLevel(levels, index, count)
        }

    /** Stretch the current audio response over the entire played section, not just its first bins. */
    fun playedLevel(levels: FloatArray, index: Int, playedCount: Int): Float {
        if (levels.isEmpty() || index !in 0 until playedCount) return 0f
        if (playedCount == 1) return levels.average().toFloat()
        val position = index.toFloat() / (playedCount - 1) * levels.lastIndex
        val left = position.toInt()
        val right = (left + 1).coerceAtMost(levels.lastIndex)
        return levels[left] + (levels[right] - levels[left]) * (position - left)
    }

    /** Explicit synthetic sample for settings previews only. Never used during playback. */
    fun demo(style: ProgressBarStyle, phase: Float): FloatArray = FloatArray(COUNT) { i ->
        val x = i.toFloat() / (COUNT - 1)
        val angle = phase * (2f * Math.PI.toFloat())
        val beat = .38f + .62f * (sin(angle * 2f) * .5f + .5f)
        val ripple = abs(sin(x * 13f + angle)) * .65f + abs(sin(x * 23f - angle * 2f)) * .35f
        val taper = if (style == ProgressBarStyle.EQUALIZER) 1f - .42f * x else 1f
        ((.12f + ripple * .88f) * beat * taper).coerceIn(0f, 1f)
    }

    private fun safe(value: Float): Float = if (value.isFinite()) value.coerceIn(-1f, 1f) else 0f

    // A steeper curve for waveform preserves contrasts in loud, mastered music.
    private fun waveResponse(value: Float): Float =
        ((safe(value).coerceAtLeast(0f) - .012f).coerceAtLeast(0f).pow(1.08f) * 1.48f).coerceIn(0f, 1f)

    private fun response(value: Float): Float =
        ((safe(value).coerceAtLeast(0f) - .012f).coerceAtLeast(0f).pow(.68f) * 1.65f).coerceIn(0f, 1f)
}
