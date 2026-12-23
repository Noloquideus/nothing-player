package dev.noloquideus.nothingplayer.playback

import dev.noloquideus.nothingplayer.equalizer.DspGainConfiguration
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.acceptedForRuntime
import kotlin.math.pow

internal data class SmartGainCommand(
    val targetDb: Float = 0f,
    val ceilingDb: Float = 0f,
    val reserveDb: Float = 0f,
    val guarding: Boolean = false,
    val protectedConfiguration: EqualizerSettings? = null,
) {
    val targetMultiplier = 10f.pow(targetDb / 20f)
    val ceilingMultiplier = 10f.pow(ceilingDb / 20f)
    companion object { val OFF = SmartGainCommand() }
}

data class SmartGainLiveState(
    val currentGainDb: Float = 0f,
    val ceilingDb: Float = 0f,
    val reserveDb: Float = 0f,
    val guarding: Boolean = false,
    val available: Boolean = false,
)

/** Per PCM chain. Both the requested and installed configurations are considered; a late plan
 * or an async DSP handoff cannot cause an old positive gain to be restored in the meantime.
 * This is a conservative estimate, not a limiter or a guarantee about unobserved hardware PCM.
 */
internal class SmartGainSafetyController {
    private var lastPlan: SmartGainResult? = null
    private var lastPrefs: SmartGainSettings? = null
    private var lastRequested: EqualizerSettings? = null
    private var lastDsp: DspGainConfiguration? = null
    private var lastRate = 0
    private var lastCommand = SmartGainCommand.OFF

    fun command(plan: SmartGainResult, prefs: SmartGainSettings, requested: EqualizerSettings,
                dsp: DspGainConfiguration, sampleRate: Int, bypass: Boolean = false): SmartGainCommand {
        if (bypass || prefs.mode == SmartGainMode.OFF) return SmartGainCommand.OFF
        if (lastPlan === plan && lastPrefs === prefs && lastRequested === requested && lastDsp === dsp && lastRate == sampleRate) return lastCommand
        val rate = sampleRate.takeIf { it > 0 } ?: dsp.rate.takeIf { it > 0 } ?: 48_000
        // The plan must match both its preference snapshot and the exact currently requested DSP.
        val fresh = plan.plannedPreferences == prefs && plan.plannedEqualizer == requested
        val accepted = requested.acceptedForRuntime(rate)
        val installed = dsp.settled && dsp.current == accepted && dsp.rate == rate
        val configured = fresh && installed
        val reserve = if (prefs.autoHeadroom) {
            maxOf(
                SmartGainPlanner.headroom(requested, rate, dsp.currentFirDb.takeIf { installed }, preparing = !installed),
                dsp.current?.let { SmartGainPlanner.headroom(it, dsp.rate.takeIf { r -> r > 0 } ?: rate, dsp.currentFirDb, preparing = !installed) } ?: 0f,
                dsp.previous?.let { SmartGainPlanner.headroom(it, dsp.rate.takeIf { r -> r > 0 } ?: rate, dsp.previousFirDb) } ?: 0f,
                if (!configured) plan.plannedEqualizer?.let { SmartGainPlanner.headroom(it, rate, preparing = true) } ?: 0f else 0f,
                if (plan.source == SmartGainSource.ALBUM) plan.headroomDb else 0f,
            )
        } else 0f
        val peak = plan.truePeakDbtp?.takeIf { it.isFinite() }
        // If automatic DSP headroom is explicitly enabled, even an unmeasured source can
        // be temporarily attenuated using full-scale PCM as a conservative starting point.
        // No guessed loudness and no positive normalization for unmeasured audio.
        val ceiling = when {
            peak != null -> (-1f - peak - reserve).coerceIn(-126f, 6f)
            prefs.autoHeadroom && reserve > 0f -> (-1f - reserve).coerceIn(-126f, 0f)
            else -> 0f
        }
        val normalization = if (configured && peak != null) {
            // A measured track can reclaim headroom after the real DSP comes online. Album
            // normalization keeps the precomputed common gain (never raises an individual track).
            if (plan.source == SmartGainSource.ALBUM) plan.appliedDb else minOf(plan.requestedDb, 6f)
        } else minOf(0f, plan.appliedDb)
        val target = minOf(normalization, ceiling)
        val result = SmartGainCommand(target, ceiling, reserve, !configured || target < plan.appliedDb - .01f, requested)
        lastPlan = plan
        lastPrefs = prefs
        lastRequested = requested
        lastDsp = dsp
        lastRate = sampleRate
        lastCommand = result
        return result
    }
}
