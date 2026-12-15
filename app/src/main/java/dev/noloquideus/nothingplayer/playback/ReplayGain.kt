package dev.noloquideus.nothingplayer.playback

import android.content.Context
import android.net.Uri
import dev.noloquideus.nothingplayer.dna.AudioDnaAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.pow

/** Applies measured ReplayGain without changing files or relying on tag heuristics. */
internal object ReplayGain {
    private const val TARGET_LUFS = -14f
    private const val CEILING_DBTP = -1f

    suspend fun multiplier(context: Context, uri: Uri): Float = withContext(Dispatchers.IO) {
        runCatching {
            val measured = AudioDnaAnalyzer(context).analyze(uri, uri.toString(), "replay-gain")
            // Do not fall back to the legacy RMS/sample-peak estimates here:
            // they are intentionally not interchangeable with LUFS and dBTP.
            val lufs = measured.integratedLufsMeasured ?: return@runCatching 1f
            val truePeak = measured.truePeakDbtpMeasured ?: return@runCatching 1f
            if (!lufs.isFinite() || !truePeak.isFinite()) return@runCatching 1f
            val requestedDb = TARGET_LUFS - lufs
            val peakLimitedDb = CEILING_DBTP - truePeak
            val appliedDb = requestedDb.coerceAtMost(peakLimitedDb)
            10f.pow(appliedDb / 20f).coerceIn(0.25f, 1.5f)
        }.getOrDefault(1f)
    }
}
