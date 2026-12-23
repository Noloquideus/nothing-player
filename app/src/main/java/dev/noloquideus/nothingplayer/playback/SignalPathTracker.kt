package dev.noloquideus.nothingplayer.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioRouting
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import dev.noloquideus.nothingplayer.equalizer.AudioEngineType
import dev.noloquideus.nothingplayer.equalizer.DspRuntimeStatusRegistry
import dev.noloquideus.nothingplayer.equalizer.DspRuntimeState
import dev.noloquideus.nothingplayer.equalizer.DspPathSnapshot
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Rates and channel counts are null when not reported, never guessed from a file name. */
data class SignalPathFormat(
    val mime: String? = null,
    val codec: String? = null,
    val container: String? = null,
    val rate: Int? = null,
    val channels: Int? = null,
    val encoding: Int? = null,
    val bitrate: Int? = null,
)

data class SignalPathSnapshot(
    val mediaId: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val playing: Boolean = false,
    val playerReady: Boolean = false,
    val source: SignalPathFormat? = null,
    val decoder: String? = null,
    val sinkInput: SignalPathFormat? = null,
    val output: SignalPathFormat? = null,
    val outputRoutes: List<String> = emptyList(),
    val requestedEngine: AudioEngineType? = null,
    val activeEngine: AudioEngineType? = null,
    val engineStatus: DspRuntimeState? = null,
    val engineMessage: String? = null,
    val requestedEnabled: Boolean = false,
    val activeEffectsEnabled: Boolean? = null,
    val activePreampDb: Float? = null,
    val enginePreparing: Boolean = false,
    val requestedPreampDb: Float? = null,
    val playerVolume: Float? = null,
    val gainReductionDb: Float? = null,
    val peakDbtp: Float? = null,
    val clipping: Boolean? = null,
    val excludesSystemEffects: Boolean = false,
    val smartGainDb: Float? = null,
    val smartGainSource: SmartGainSource? = null,
    val pureAudioBypassed: Boolean = false,
    val pureAudioMessage: String? = null,
    val requestedEngineStatus: DspRuntimeState? = null,
    val requestedEngineMessage: String? = null,
) {
    val rateComparison: SignalRateComparison get() = compareSignalRates(sinkInput?.rate, output?.rate)
}

enum class SignalRateComparison { UNMEASURED, MATCH, DIFFERENT }

/** Only compares the app-visible stages, not the HAL, Bluetooth codec or DAC clock. */
internal fun compareSignalRates(first: Int?, second: Int?): SignalRateComparison = when {
    first == null || second == null || first <= 0 || second <= 0 -> SignalRateComparison.UNMEASURED
    first == second -> SignalRateComparison.MATCH
    else -> SignalRateComparison.DIFFERENT
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
private fun Format.asSignalPathFormat() = SignalPathFormat(
    mime = sampleMimeType,
    codec = codecs,
    container = containerMimeType,
    rate = sampleRate.takeIf { it > 0 },
    channels = channelCount.takeIf { it > 0 },
    encoding = pcmEncoding.takeIf { it != C.ENCODING_INVALID && it > 0 },
    bitrate = averageBitrate.takeIf { it > 0 } ?: peakBitrate.takeIf { it > 0 },
)

/**
 * Observes only the primary local Media3 player. No capture, resampling, or settings
 * mutations are performed here. The optional crossfade player and remote player
 * are intentionally NOT presented as the same signal path.
 */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
object SignalPathTracker {
    @Volatile private var primary: WeakReference<ExoPlayer>? = null
    private var primaryDsp: (() -> DspPathSnapshot?)? = null
    @Volatile private var output: WeakReference<AudioTrack>? = null
    private val routeRevision = MutableStateFlow(0L)
    val routeChanges = routeRevision.asStateFlow()
    private val routingListener = AudioRouting.OnRoutingChangedListener { routing ->
        if (output?.get() === routing) routeRevision.update { it + 1 }
    }
    @Volatile private var sinkInput: SignalPathFormat? = null
    @Volatile private var decoder: String? = null
    private val listener = object : AnalyticsListener {
        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) { decoder = decoderName }

        override fun onAudioDecoderReleased(eventTime: AnalyticsListener.EventTime, decoderName: String) {
            if (decoder == decoderName) decoder = null
        }
    }

    /** Called on the service's main looper when its sole local primary player is created. */
    internal fun attach(player: ExoPlayer, dspPath: () -> DspPathSnapshot?) {
        primary?.get()?.let { previous -> previous.removeAnalyticsListener(listener) }
        clearTrack()
        sinkInput = null
        decoder = null
        primary = WeakReference(player)
        primaryDsp = dspPath
        player.addAnalyticsListener(listener)
    }

    fun detach(player: ExoPlayer) {
        if (primary?.get() !== player) return
        player.removeAnalyticsListener(listener)
        primary = null
        primaryDsp = null
        clearTrack()
        sinkInput = null
        decoder = null
    }

    /** Called during confirmed AudioSink configuration, before any app PCM effects. */
    fun reportSinkInput(format: Format) { sinkInput = format.asSignalPathFormat() }
    fun clearSinkInput() { sinkInput = null }
    @Synchronized
    internal fun reportTrack(track: AudioTrack) {
        if (output?.get() === track) return
        clearTrack()
        output = WeakReference(track)
        runCatching { track.addOnRoutingChangedListener(routingListener, Handler(Looper.getMainLooper())) }
        routeRevision.update { it + 1 }
    }

    @Synchronized
    private fun clearTrack() {
        output?.get()?.let { track -> runCatching { track.removeOnRoutingChangedListener(routingListener) } }
        output = null
        routeRevision.update { it + 1 }
    }

    /** An initialized app-owned AudioTrack, not AudioManager's guessed output device. */
    fun currentAudioTrack(): AudioTrack? = output?.get()?.takeIf {
        runCatching { it.state == AudioTrack.STATE_INITIALIZED }.getOrDefault(false)
    }

    /** A route actually reported by the primary AudioTrack; empty while not routed. */
    fun currentOutputDevices(): List<AudioDeviceInfo> = currentAudioTrack()?.let { track ->
        runCatching {
            if (Build.VERSION.SDK_INT >= 36) track.routedDevices else listOfNotNull(track.routedDevice)
        }.getOrDefault(emptyList())
    }.orEmpty()

    /** All Player calls happen on its application looper (currently Main). */
    fun snapshot(runtime: PlaybackRuntime): SignalPathSnapshot {
        val player = primary?.get() ?: return SignalPathSnapshot(
            requestedEngine = runtime.equalizerSettings.value.engine,
            requestedEnabled = runtime.equalizerSettings.value.enabled,
        )
        return runCatching {
            val current = player.currentMediaItem
            val mediaId = current?.mediaId
            val playing = player.isPlaying
            val selectedAudio = player.currentTracks.groups.asSequence()
                .filter { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                .mapNotNull { group -> (0 until group.length).firstOrNull(group::isTrackSelected)?.let(group::getTrackFormat) }
                .firstOrNull()
            val track = currentAudioTrack()
            val realFormat = track?.let {
                runCatching {
                    val format = it.format
                    SignalPathFormat(
                        rate = it.sampleRate.takeIf { rate -> rate > 0 },
                        channels = format.channelCount.takeIf { channels -> channels > 0 },
                        encoding = format.encoding.takeIf { encoding -> encoding > 0 },
                    )
                }.getOrNull()
            }
            val pureStatus = PureAudioState.status.value
            val pure = PureAudioState.isBypassed
            // Only report the active engine when decoded PCM really reaches the local sink.
            // A default coordinator value alone is not proof that an engine is processing.
            val input = sinkInput.takeIf { current != null && realFormat != null }
            val installed = primaryDsp?.invoke()?.takeIf {
                input?.mime == "audio/raw" && !pure && current != null && realFormat != null
            }
            val requested = runtime.equalizerSettings.value
            val statuses = DspRuntimeStatusRegistry.statuses.value
            val status = installed?.status
            val actualEngine = installed?.engine.takeIf { status?.state == DspRuntimeState.ACTIVE }
            val requestedStatus = statuses[requested.engine]
            val gainPlan = runtime.smartGainForMediaId(mediaId).takeIf { mediaId != null && !pure }
            val metrics = runtime.signalMetrics.value.takeIf { playing && !pure && input?.mime == "audio/raw" && it.available }
            SignalPathSnapshot(
                mediaId = mediaId,
                title = current?.mediaMetadata?.title?.toString(),
                artist = current?.mediaMetadata?.artist?.toString(),
                playing = playing,
                playerReady = player.playbackState == Player.STATE_READY,
                source = selectedAudio?.asSignalPathFormat(),
                decoder = decoder.takeIf { current != null && input != null },
                sinkInput = input,
                output = realFormat.takeIf { current != null },
                outputRoutes = if (playing) routedNames(currentOutputDevices()) else emptyList(),
                requestedEngine = requested.engine,
                activeEngine = actualEngine,
                engineStatus = status?.state,
                engineMessage = status?.message,
                requestedEnabled = requested.enabled,
                activeEffectsEnabled = installed?.enabled,
                activePreampDb = installed?.takeIf { it.enabled }?.preampDb,
                enginePreparing = installed?.transitioning == true,
                requestedPreampDb = requested.preampDb.takeIf { requested.enabled && !pure },
                playerVolume = player.volume.takeIf { current != null },
                gainReductionDb = metrics?.gainReductionDb?.takeIf(Float::isFinite),
                peakDbtp = metrics?.truePeakDbtp?.takeIf(Float::isFinite),
                clipping = metrics?.clipping,
                excludesSystemEffects = metrics?.excludesSystemPostEffect == true,
                smartGainDb = gainPlan?.appliedDb,
                smartGainSource = gainPlan?.source,
                pureAudioBypassed = pure,
                pureAudioMessage = pureStatus.message.takeIf { pureStatus.phase != PureAudioPhase.OFF },
                requestedEngineStatus = requestedStatus?.state,
                requestedEngineMessage = requestedStatus?.message,
            )
        }.getOrElse { SignalPathSnapshot(requestedEngine = runtime.equalizerSettings.value.engine) }
    }

    private fun routedNames(devices: List<AudioDeviceInfo>): List<String> = runCatching {
        devices.map { device ->
            val kind = when (device.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
                AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired"
                AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_ACCESSORY, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB"
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth"
                AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC, AudioDeviceInfo.TYPE_HDMI_EARC -> "HDMI"
                else -> "Audio output"
            }
            device.productName?.toString()?.takeIf(String::isNotBlank)?.let { "$kind / $it" } ?: kind
        }.distinct()
    }.getOrDefault(emptyList())
}

/**
 * Delegate the normal Media3 creation path, including the default channel mask,
 * and hold only a weak reference to the resulting track. AudioSink still owns
 * its lifetime. This is used on the primary player only.
 */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class SignalPathAudioTrackProvider(
    private val delegate: DefaultAudioSink.AudioTrackProvider = DefaultAudioSink.AudioTrackProvider.DEFAULT,
) : DefaultAudioSink.AudioTrackProvider {
    override fun getAudioTrack(
        audioTrackConfig: AudioSink.AudioTrackConfig,
        audioAttributes: AudioAttributes,
        audioSessionId: Int,
        context: Context?,
    ): AudioTrack = delegate.getAudioTrack(audioTrackConfig, audioAttributes, audioSessionId, context)
        .also(SignalPathTracker::reportTrack)

    override fun getAudioTrackChannelConfig(channelCount: Int): Int = delegate.getAudioTrackChannelConfig(channelCount)
}
