package dev.noloquideus.nothingplayer.playback

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.NativeRealtimeAudioProcessor
import dev.noloquideus.nothingplayer.equalizer.NativeRealtimeDspRouter
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfile
import dev.noloquideus.nothingplayer.equalizer.applyCorrectionTo
import dev.noloquideus.nothingplayer.equalizer.withStudioImpulse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

internal data class CrossfadeConfig(val enabled: Boolean?, val durationMs: Long?)

internal data class ResolvedCrossfade(
    val enabled: Boolean,
    val durationMs: Long,
    val overridden: Boolean,
)

/** No hand-off for manual skips, a changed queue, or failed/buffering secondary audio. */
internal fun crossfadeHandoffPosition(
    reason: Int,
    expectedMediaId: String?,
    actualMediaId: String?,
    secondaryReady: Boolean,
    secondaryPositionMs: Long,
    durationMs: Long,
): Long? {
    if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || expectedMediaId == null ||
        expectedMediaId != actualMediaId || !secondaryReady) return null
    val position = secondaryPositionMs.coerceAtLeast(0L)
    return if (durationMs > 0) position.coerceAtMost(durationMs - 1L) else position
}

/**
 * Owns the secondary player and the hand-off state used by true crossfade.
 *
 * PlaybackConnection remains the owner of queue and preference state. This
 * class only coordinates the temporary overlap player, keeping the public
 * PlaybackConnection API and transition behavior unchanged.
 */
internal class CrossfadeController(
    private val appContext: Context,
    private val runtime: PlaybackRuntime,
    private val scope: CoroutineScope,
    private val playerProvider: () -> Player?,
    private val configProvider: (String?) -> ResolvedCrossfade,
    private val presetProvider: () -> CrossfadePreset,
    private val equalizerProvider: () -> Map<String, EqualizerSettings?>,
    private val deviceProfileProvider: () -> AudioDeviceProfile?,
    private val baseEqualizerProvider: () -> EqualizerSettings,
    private val baseVolumeProvider: (String?) -> Float,
) : AutoCloseable {
    private val overlapSmartGain = SmartGainAudioProcessor()
    private val overlapParametricEq = dev.noloquideus.nothingplayer.equalizer.ParametricEqAudioProcessor()
    private val overlapNativeRouter = NativeRealtimeDspRouter()
    private val overlapNativeDsp = NativeRealtimeAudioProcessor(overlapNativeRouter)
    private val overlapGainSafety = SmartGainSafetyController()
    @Volatile private var overlapGainMediaId: String? = null
    @Volatile private var overlapGainSettings = EqualizerSettings()
    @Volatile private var overlapProtectedConfiguration: EqualizerSettings? = null

    init {
        overlapSmartGain.gainProvider = { rate ->
            overlapGainSafety.command(runtime.smartGainForMediaId(overlapGainMediaId), runtime.smartGainSettings,
                overlapGainSettings, overlapNativeRouter.gainConfiguration(), rate, PureAudioState.isBypassed)
        }
        overlapSmartGain.onCommandProcessed = { overlapProtectedConfiguration = it.protectedConfiguration }
        overlapNativeRouter.settingsReadyForAudio = { requested ->
            runtime.smartGainSettings.mode == SmartGainMode.OFF || !runtime.smartGainSettings.autoHeadroom ||
                PureAudioState.isBypassed || overlapProtectedConfiguration == requested
        }
    }
    private var overlapPlayer: ExoPlayer? = null
    private var overlapMediaId: String? = null
    private var overlapNextMediaId: String? = null
    private var overlapJob: Job? = null
    private var attemptedMediaId: String? = null
    private var generation = 0L
    private var handingOff = false
    // Read-only UI snapshot, updated after the existing gain commands are applied.
    var visualProgress: Float? = null
        private set

    fun maybeStart(player: Player) {
        if (handingOff) return
        // A paused track must never prepare or start the secondary player.
        // publish() is also called from pause events, so checking only the
        // remaining duration would incorrectly start a crossfade in the
        // background when the user pauses near the end of the track.
        if (!player.isPlaying) {
            if (overlapJob != null || overlapMediaId != null) cancel()
            return
        }
        val mediaId = player.currentMediaItem?.mediaId ?: return
        val config = configProvider(mediaId)
        val nextIndex = player.nextMediaItemIndex
        if (!config.enabled || player.repeatMode == Player.REPEAT_MODE_ONE || nextIndex == C.INDEX_UNSET || player.duration <= 0L) {
            if (overlapJob != null || overlapMediaId != null) cancel()
            else if (player.volume != baseVolumeProvider(mediaId)) player.volume = baseVolumeProvider(mediaId)
            return
        }
        val remaining = player.duration - player.currentPosition
        if (remaining > config.durationMs) attemptedMediaId = null
        if (overlapJob != null || overlapMediaId != null || attemptedMediaId == mediaId) return
        if (remaining !in 1..config.durationMs) return
        val nextItem = player.getMediaItemAt(nextIndex)
        if (nextItem.mediaId == mediaId) return
        attemptedMediaId = mediaId
        val secondary = overlapPlayer ?: ExoPlayer.Builder(appContext)
            .setRenderersFactory(ParametricEqRenderersFactory(appContext, overlapSmartGain, overlapParametricEq, overlapNativeDsp))
            .build().also { created ->
                created.setAudioAttributes(
                    AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                    false,
                )
                created.repeatMode = Player.REPEAT_MODE_OFF
                created.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        // A secondary failure must abort the overlap before the
                        // primary reaches the hand-off boundary.
                        if (overlapPlayer === created && overlapMediaId != null) cancel()
                    }
                })
                overlapPlayer = created
            }
        overlapMediaId = mediaId
        overlapNextMediaId = nextItem.mediaId
        val token = ++generation
        try {
            secondary.stop()
            secondary.clearMediaItems()
            secondary.setMediaItem(nextItem)
            // The overlap player is a second ExoPlayer instance, so it does not
            // inherit the primary player's current speed/pitch automatically.
            secondary.setPlaybackParameters(player.playbackParameters)
            // Playlist/member settings have already been applied to the queue
            // Track. Apply that profile only to the incoming player; the main
            // service independently owns the current player's profile.
            // runtime.equalizerSettings already contains device correction for
            // the current track. Use the raw global settings for a track with
            // no personal override, then apply correction exactly once below.
            val baseSettings = equalizerProvider()[nextItem.mediaId] ?: baseEqualizerProvider()
            // The overlap player is a separate ExoPlayer, so resolve the same
            // device-correction layer as the primary playback path. Track EQ
            // must not bypass the active headphone/speaker correction.
            val nextSettings = (deviceProfileProvider()?.applyCorrectionTo(baseSettings) ?: baseSettings).withStudioImpulse()
            overlapGainMediaId = nextItem.mediaId
            overlapGainSettings = nextSettings
            overlapProtectedConfiguration = null
            overlapParametricEq.setSettings(nextSettings)
            overlapNativeDsp.setSettings(nextSettings)
            secondary.volume = 0f
            secondary.prepare()
            secondary.play()
        } catch (_: Exception) {
            cancel()
            return
        }
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                // Do not fade in a player that is still buffering. This keeps
                // the overlap continuous instead of fading into silence.
                val readyDeadline = SystemClock.elapsedRealtime() + 2_000L
                while (isActive && secondary.playbackState != Player.STATE_READY && SystemClock.elapsedRealtime() < readyDeadline) {
                    delay(10L)
                }
                if (!isActive || secondary.playbackState != Player.STATE_READY || secondary.playerError != null) return@launch
                val fadeStart = (player.duration - config.durationMs).coerceAtLeast(0L)
                // The primary Media3 timeline must always own automatic
                // advancement. Never pause it at the boundary, and never
                // race it with a second explicit seek-to-next command.
                while (isActive && token == generation && player.currentMediaItem?.mediaId == mediaId) {
                    if (!player.playWhenReady || player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) return@launch
                    val expectedNext = player.nextMediaItemIndex
                    if (!configProvider(mediaId).enabled || player.repeatMode == Player.REPEAT_MODE_ONE ||
                        expectedNext == C.INDEX_UNSET || player.getMediaItemAt(expectedNext).mediaId != nextItem.mediaId) return@launch
                    if (secondary.playerError != null || secondary.playbackState == Player.STATE_IDLE || secondary.playbackState == Player.STATE_ENDED) {
                        return@launch
                    }
                    if (secondary.playbackParameters != player.playbackParameters) {
                        secondary.setPlaybackParameters(player.playbackParameters)
                    }
                    val progress = ((player.currentPosition - fadeStart).toFloat() / config.durationMs).coerceIn(0f, 1f)
                    val (outgoing, incoming, safetyGain) = crossfadeGains(presetProvider(), progress)
                    player.volume = baseVolumeProvider(mediaId) * outgoing * safetyGain
                    secondary.volume = baseVolumeProvider(nextItem.mediaId) * incoming * safetyGain
                    visualProgress = progress
                    delay(20L)
                }
            } finally {
                if (token == generation) {
                    // A stale cancelled coroutine cannot clear a newer overlap.
                    stopOverlap(cancelJob = false)
                    player.volume = baseVolumeProvider(player.currentMediaItem?.mediaId)
                }
            }
        }
        overlapJob = job
        job.start()
    }

    /** Called on Media3's actual queue transition, before publishing UI state. */
    fun onMediaItemTransition(player: Player, mediaItem: MediaItem?, reason: Int) {
        val secondary = overlapPlayer
        val nextId = mediaItem?.mediaId
        val nextPosition = crossfadeHandoffPosition(
            reason = reason, expectedMediaId = overlapNextMediaId, actualMediaId = nextId,
            secondaryReady = overlapMediaId != null && secondary != null && secondary.playbackState == Player.STATE_READY && secondary.playerError == null,
            secondaryPositionMs = secondary?.currentPosition ?: 0L,
            durationMs = player.duration,
        )
        handingOff = true
        try {
            stopOverlap()
            attemptedMediaId = null
            // Media3 has already selected the next item. Seeking within it is
            // safe only on the matching automatic transition, not manual skips.
            if (nextPosition != null && player.playWhenReady) player.seekTo(nextPosition)
            player.volume = baseVolumeProvider(nextId)
        } finally {
            handingOff = false
        }
    }

    private fun stopOverlap(cancelJob: Boolean = true) {
        generation++
        visualProgress = null
        val job = overlapJob
        overlapJob = null
        overlapMediaId = null
        overlapNextMediaId = null
        if (cancelJob) job?.cancel()
        overlapPlayer?.let { secondary ->
            secondary.pause()
            secondary.clearMediaItems()
            secondary.volume = 0f
        }
    }

    fun cancel() {
        stopOverlap()
        playerProvider()?.let { player ->
            player.volume = baseVolumeProvider(player.currentMediaItem?.mediaId)
        }
    }

    override fun close() {
        cancel()
        overlapPlayer?.release()
        overlapPlayer = null
        overlapNativeDsp.reset()
    }

    private fun crossfadeGains(preset: CrossfadePreset, progress: Float): Triple<Float, Float, Float> {
        val p = progress.coerceIn(0f, 1f)
        return when (preset) {
            CrossfadePreset.EQUAL_POWER -> {
                val angle = p * (Math.PI.toFloat() / 2f)
                Triple(cos(angle), sin(angle), EQUAL_POWER_GAIN)
            }
            CrossfadePreset.LINEAR -> Triple(1f - p, p, 1f)
            CrossfadePreset.SMOOTH -> {
                val smooth = p * p * (3f - 2f * p)
                Triple(1f - smooth, smooth, 1f)
            }
            CrossfadePreset.LONG_BLEND -> {
                val smooth = p * p * p * (p * (p * 6f - 15f) + 10f)
                Triple(1f - smooth, smooth, .92f)
            }
            CrossfadePreset.QUICK_CUT -> {
                val cut = ((p - .65f) / .35f).coerceIn(0f, 1f)
                Triple(1f - cut, if (p < .65f) 0f else (p - .65f) / .35f, 1f)
            }
        }
    }

    private companion object {
        const val EQUAL_POWER_GAIN = 0.70710677f
    }
}
