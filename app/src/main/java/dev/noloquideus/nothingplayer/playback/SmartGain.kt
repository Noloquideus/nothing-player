package dev.noloquideus.nothingplayer.playback

import android.content.Context
import dev.noloquideus.nothingplayer.dna.AudioDnaEntity
import dev.noloquideus.nothingplayer.dna.AudioDnaRepository
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.AudioEngineType
import dev.noloquideus.nothingplayer.equalizer.ParametricFilterType
import dev.noloquideus.nothingplayer.equalizer.acceptedForRuntime
import dev.noloquideus.nothingplayer.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.log10
import kotlin.math.pow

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

internal object SmartGainPlanner {
    fun sample(track: Track, profile: AudioDnaEntity?): LoudnessSample? {
        if (profile == null || profile.sourceHash != AudioDnaRepository.sourceHash(track)) return null
        val lufs = profile.integratedLufsMeasured?.takeIf { it.isFinite() && it in -70f..10f } ?: return null
        val peak = profile.truePeakDbtpMeasured?.takeIf { it.isFinite() && it in -100f..20f } ?: return null
        val duration = profile.analyzedDurationMs?.takeIf { it > 0L } ?: return null
        // Never apply whole-track normalization based on a truncated measurement.
        if (track.durationMs > 0L && duration + maxOf(1000L, track.durationMs / 100L) < track.durationMs) return null
        return LoudnessSample(lufs, peak, duration)
    }

    fun album(samples: List<LoudnessSample>): LoudnessSample? = SmartGainMath.album(samples)
    fun headroom(settings: EqualizerSettings, sampleRate: Int?, preparedFirDb: Float? = null, preparing: Boolean = false): Float =
        SmartGainMath.headroom(settings, sampleRate, preparedFirDb, preparing)
    fun plan(settings: SmartGainSettings, sample: LoudnessSample?, reserveDb: Float, source: SmartGainSource): SmartGainResult =
        SmartGainMath.plan(settings, sample, reserveDb, source)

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
        val configs = tracks.associate { it.uri to eqForTrack(it) }
        val cache = mutableMapOf<Pair<EqualizerSettings, Int?>, Float>()
        val reserves = tracks.associate { track ->
            val rate = byUri[track.uri]?.sampleRateHz
            track.uri to if (settings.autoHeadroom && measurements[track.uri] != null) {
                val eq = configs.getValue(track.uri)
                cache.getOrPut(eq to rate) { headroom(eq, rate) }
            } else 0f
        }
        val album = if (settings.mode == SmartGainMode.ALBUM && albumSelected && measurements.values.none { it == null })
            album(measurements.values.filterNotNull()) else null
        if (album != null) {
            val result = plan(settings, album, reserves.values.maxOrNull() ?: 0f, SmartGainSource.ALBUM)
            return tracks.associate { it.uri to result.copy(plannedEqualizer = configs[it.uri], plannedPreferences = settings) }
        }
        val source = if (settings.mode == SmartGainMode.ALBUM) SmartGainSource.TRACK_FALLBACK else SmartGainSource.TRACK
        return tracks.associate { it.uri to plan(settings, measurements[it.uri], reserves[it.uri] ?: 0f, source)
            .copy(plannedEqualizer = configs[it.uri], plannedPreferences = settings) }
    }
}
