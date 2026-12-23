package dev.noloquideus.nothingplayer.playback

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import dev.noloquideus.nothingplayer.equalizer.NativeRealtimeAudioProcessor
import dev.noloquideus.nothingplayer.equalizer.NativeRealtimeDspRouter
import dev.noloquideus.nothingplayer.equalizer.AudioDeviceProfile
import dev.noloquideus.nothingplayer.equalizer.applyCorrectionTo
import dev.noloquideus.nothingplayer.equalizer.withStudioImpulse
import kotlinx.coroutines.CoroutineScope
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
    private val playerProvider: () -> MediaController?,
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
    private var overlapJob: Job? = null
    private var suppressTransitionFade = false
    // Read-only UI snapshot, updated after the existing gain commands are applied.
    var visualProgress: Float? = null
        private set

    fun maybeStart(player: Player) {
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
        if (!config.enabled || nextIndex == C.INDEX_UNSET || player.duration <= 0L) {
            if (overlapJob != null || overlapMediaId != null) cancel()
            else if (player.volume != baseVolumeProvider(mediaId)) player.volume = baseVolumeProvider(mediaId)
            return
        }
        if (overlapJob != null || overlapMediaId == mediaId) return
        val remaining = player.duration - player.currentPosition
        if (remaining !in 1..config.durationMs) return
        val nextItem = player.getMediaItemAt(nextIndex)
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
        runtime.setPauseAtEnd(true)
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
        overlapJob = scope.launch {
            var handedOff = false
            try {
                // Do not fade in a player that is still buffering. This keeps
                // the overlap continuous instead of fading into silence.
                val readyDeadline = SystemClock.elapsedRealtime() + 2_000L
                while (isActive && secondary.playbackState != Player.STATE_READY && SystemClock.elapsedRealtime() < readyDeadline) {
                    delay(10L)
                }
                if (!isActive || secondary.playbackState != Player.STATE_READY || secondary.playerError != null) return@launch
                val fadeStart = (player.duration - config.durationMs).coerceAtLeast(0L)
                while (isActive && player.currentMediaItem?.mediaId == mediaId && player.currentPosition < player.duration) {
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
                if (!isActive || player.currentMediaItem?.mediaId != mediaId) return@launch
                val nextPosition = secondary.currentPosition.coerceAtLeast(0L)
                secondary.pause()
                visualProgress = null
                suppressTransitionFade = true
                runtime.setPauseAtEnd(false)
                player.seekToNextMediaItem()
                player.seekTo(nextPosition)
                player.volume = baseVolumeProvider(nextItem.mediaId)
                player.play()
                handedOff = true
                secondary.clearMediaItems()
                secondary.volume = 0f
                overlapMediaId = null
            } finally {
                visualProgress = null
                if (!handedOff) {
                    secondary.pause()
                    secondary.clearMediaItems()
                    secondary.volume = 0f
                    overlapMediaId = null
                    runtime.setPauseAtEnd(false)
                    if (player.currentMediaItem?.mediaId == mediaId) player.volume = baseVolumeProvider(mediaId)
                }
                overlapJob = null
            }
        }
    }

    fun cancel() {
        visualProgress = null
        overlapJob?.cancel()
        overlapJob = null
        overlapMediaId = null
        suppressTransitionFade = false
        runtime.setPauseAtEnd(false)
        overlapPlayer?.let { secondary ->
            secondary.pause()
            secondary.clearMediaItems()
            secondary.volume = 0f
        }
        playerProvider()?.let { player ->
            player.volume = baseVolumeProvider(player.currentMediaItem?.mediaId)
        }
    }

    fun consumeSuppressTransitionFade(): Boolean {
        if (!suppressTransitionFade) return false
        suppressTransitionFade = false
        return true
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
