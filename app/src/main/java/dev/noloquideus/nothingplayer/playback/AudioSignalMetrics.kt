package dev.noloquideus.nothingplayer.playback

import kotlin.math.max
import kotlin.math.min

/**
 * A snapshot of the signal observed by the active audio processor.
 *
 * The dB values are relative to full scale.  [shortTermLoudnessDbfs] is a
 * short-term RMS/loudness estimate calculated from a recent PCM window; it is
 * intentionally named as an estimate until a full BS.1770 K-weighted meter is
 * connected. [truePeakDbtp] is the processor's inter-sample peak approximation.
 */
data class AudioSignalMetrics(
    val leftPeakDbfs: Float = DEFAULT_DBFS,
    val rightPeakDbfs: Float = DEFAULT_DBFS,
    val shortTermLoudnessDbfs: Float = DEFAULT_DBFS,
    val momentaryLufs: Float? = null,
    val shortTermLufs: Float? = null,
    val integratedLufs: Float? = null,
    val truePeakDbtp: Float = DEFAULT_DBFS,
    val gainReductionDb: Float = 0f,
    val clipping: Boolean = false,
    val available: Boolean = false,
    val excludesSystemPostEffect: Boolean = false,
    val incomplete: Boolean = false,
) {
    /** Keeps snapshots safe for UI rendering even if a processor reports bad input. */
    fun sanitized(): AudioSignalMetrics = copy(
        leftPeakDbfs = leftPeakDbfs.toFiniteDb(),
        rightPeakDbfs = rightPeakDbfs.toFiniteDb(),
        shortTermLoudnessDbfs = shortTermLoudnessDbfs.toFiniteDb(),
        momentaryLufs = momentaryLufs?.takeIf { it.isFinite() }?.coerceIn(-120f, 6f),
        shortTermLufs = shortTermLufs?.takeIf { it.isFinite() }?.coerceIn(-120f, 6f),
        integratedLufs = integratedLufs?.takeIf { it.isFinite() }?.coerceIn(-120f, 6f),
        truePeakDbtp = truePeakDbtp.takeIf { it.isFinite() }?.coerceIn(-120f, 6f) ?: Float.NaN,
        gainReductionDb = gainReductionDb.takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: Float.NaN,
    )

    companion object {
        const val DEFAULT_DBFS = -60f
        val DEFAULT = AudioSignalMetrics()
    }
}

private fun Float.toFiniteDb(): Float =
    if (isFinite()) min(6f, max(-120f, this)) else AudioSignalMetrics.DEFAULT_DBFS
