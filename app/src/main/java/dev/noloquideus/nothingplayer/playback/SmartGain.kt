package dev.noloquideus.nothingplayer.playback

import android.content.Context
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.FrequencyResponseCalculator
import dev.noloquideus.nothingplayer.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.log10
import kotlin.math.abs
import kotlin.math.pow

enum class SmartGainMode { OFF, TRACK, ALBUM }

data class SmartGainSettings(
    val mode: SmartGainMode = SmartGainMode.OFF,
    val targetLufs: Float = -14f,
    val autoHeadroom: Boolean = true,
)

enum class SmartGainSource { OFF, UNMEASURED, TRACK, ALBUM, TRACK_FALLBACK }

data class SmartGainResult(
    val source: SmartGainSource = SmartGainSource.OFF,
    val measuredLufs: Float? = null,
    val truePeakDbtp: Float? = null,
    val requestedDb: Float = 0f,
    val appliedDb: Float = 0f,
    val headroomDb: Float = 0f,
) {
    val multiplier: Float get() = 10f.pow(appliedDb / 20f)
}

class SmartGainPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("smart_gain", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(
        SmartGainSettings(
            mode = runCatching { SmartGainMode.valueOf(preferences.getString("mode", "OFF").orEmpty()) }
                .getOrDefault(SmartGainMode.OFF),
            targetLufs = preferences.getFloat("target_lufs", -14f).takeIf { it.isFinite() }?.coerceIn(-24f, -10f) ?: -14f,
            autoHeadroom = preferences.getBoolean("auto_headroom", true),
        )
    )
    val settings = state.asStateFlow()

    fun set(value: SmartGainSettings) {
        val safe = value.copy(targetLufs = value.targetLufs.takeIf { it.isFinite() }?.coerceIn(-24f, -10f) ?: -14f)
        preferences.edit().putString("mode", safe.mode.name).putFloat("target_lufs", safe.targetLufs)
            .putBoolean("auto_headroom", safe.autoHeadroom).apply()
        state.value = safe
    }
}

internal data class LoudnessSample(val lufs: Float, val peak: Float, val durationMs: Long)

internal object SmartGainPlanner {
    private const val CEILING_DBTP = -1f
    private const val MAX_BOOST_DB = 6f

    fun sample(track: Track, profile: AudioDnaEntity?): LoudnessSample? {
        if (profile == null || profile.sourceHash != AudioDnaRepository.sourceHash(track)) return null
        val lufs = profile.integratedLufsMeasured?.takeIf { it.isFinite() && it in -70f..10f } ?: return null
        val peak = profile.truePeakDbtpMeasured?.takeIf { it.isFinite() && it in -100f..20f } ?: return null
        val duration = profile.analyzedDurationMs?.takeIf { it > 0L } ?: return null
        // Never apply whole-track normalization based on a truncated measurement.
        if (track.durationMs > 0L && duration + maxOf(1000L, track.durationMs / 100L) < track.durationMs) return null
        return LoudnessSample(lufs, peak, duration)
    }

    /** Energy-weighted estimate from complete per-track measurements, not a new gated album LUFS reading. */
    fun album(samples: List<LoudnessSample>): LoudnessSample? {
        if (samples.isEmpty()) return null
        val total = samples.sumOf { it.durationMs.toDouble() }
        if (total <= 0.0) return null
        val meanEnergy = samples.sumOf { 10.0.pow(it.lufs / 10.0) * it.durationMs } / total
        return LoudnessSample((10.0 * log10(meanEnergy)).toFloat(), samples.maxOf { it.peak }, total.toLong())
    }

    /** Estimated maximum steady-state EQ boost, with additional reserve for dynamic/stereo processing. */
    fun headroom(settings: EqualizerSettings, sampleRate: Int?): Float {
        if (!settings.enabled) return 0f
        val rate = (sampleRate ?: 48_000).coerceIn(8_000, 192_000).toFloat()
        val maximum = (rate / 2f - 20f).coerceAtMost(20_000f)
        val curve = settings.copy(parametric = true)
        val response = maxOf(0f, (0..256).maxOf { i ->
            FrequencyResponseCalculator.responseDb(curve, (20.0 * (maximum / 20.0).pow(i / 256.0)).toFloat(), rate)
        })
        val dynamicReserve = if (settings.dynamicBassEnabled || settings.compressorEnabled) 6f else 0f
        val stereoReserve = 20f * log10(settings.stereoWidth.coerceAtLeast(1f))
        // An imported convolution kernel may amplify peaks in addition to
        // EQ. Its L1 norm is a conservative amplitude bound at the source rate.
        val firReserve = settings.externalImpulse?.channels?.maxOfOrNull { taps ->
            20f * log10(taps.sumOf { abs(it.toDouble()) }.toFloat().coerceAtLeast(1f))
        } ?: 0f
        return response + dynamicReserve + stereoReserve + firReserve + 1f
    }

    fun plan(settings: SmartGainSettings, sample: LoudnessSample?, reserveDb: Float, source: SmartGainSource): SmartGainResult {
        if (settings.mode == SmartGainMode.OFF) return SmartGainResult()
        val reserve = if (settings.autoHeadroom) reserveDb.takeIf { it.isFinite() }?.coerceIn(0f, 120f) ?: 120f else 0f
        if (sample == null) return SmartGainResult(source = SmartGainSource.UNMEASURED)
        val requested = settings.targetLufs - sample.lufs
        val gain = minOf(requested, MAX_BOOST_DB, CEILING_DBTP - sample.peak - reserve)
        return SmartGainResult(source, sample.lufs, sample.peak, requested, gain, reserve)
    }

    fun plans(
        settings: SmartGainSettings,
        tracks: List<Track>,
        profiles: List<AudioDnaEntity>,
        albumSelected: Boolean,
        eqForTrack: (Track) -> EqualizerSettings,
    ): Map<String, SmartGainResult> {
        if (settings.mode == SmartGainMode.OFF || tracks.isEmpty()) return emptyMap()
        val byUri = profiles.associateBy { it.trackUri }
        val measurements = tracks.associate { it.uri to sample(it, byUri[it.uri]) }
        val cache = mutableMapOf<Pair<EqualizerSettings, Int?>, Float>()
        val reserves = tracks.associate { track ->
            val rate = byUri[track.uri]?.sampleRateHz
            track.uri to if (settings.autoHeadroom && measurements[track.uri] != null) {
                val eq = eqForTrack(track)
                cache.getOrPut(eq to rate) { headroom(eq, rate) }
            } else 0f
        }
        val album = if (settings.mode == SmartGainMode.ALBUM && albumSelected && measurements.values.none { it == null })
            album(measurements.values.filterNotNull()) else null
        if (album != null) {
            val result = plan(settings, album, reserves.values.maxOrNull() ?: 0f, SmartGainSource.ALBUM)
            return tracks.associate { it.uri to result }
        }
        val source = if (settings.mode == SmartGainMode.ALBUM) SmartGainSource.TRACK_FALLBACK else SmartGainSource.TRACK
        return tracks.associate { it.uri to plan(settings, measurements[it.uri], reserves[it.uri] ?: 0f, source) }
    }
}
