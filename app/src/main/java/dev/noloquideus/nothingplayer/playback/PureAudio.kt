package dev.noloquideus.nothingplayer.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PureAudioPhase { OFF, WAITING, UNSUPPORTED, REQUEST_ACCEPTED, TRACK_CONFIGURED }

data class PureAudioStatus(
    val phase: PureAudioPhase = PureAudioPhase.OFF,
    val message: String = "Normal playback",
    val sampleRate: Int = 0,
    val channelCount: Int = 0,
    val encoding: Int = 0,
    val routeName: String? = null,
    val requested: Boolean = false,
)

object PureAudioState {
    private val mutableStatus = MutableStateFlow(PureAudioStatus())
    val status = mutableStatus.asStateFlow()
    @Volatile internal var requestHandler: ((Boolean) -> Unit)? = null
    val isBypassed: Boolean
        get() = when (status.value.phase) {
            PureAudioPhase.REQUEST_ACCEPTED, PureAudioPhase.TRACK_CONFIGURED -> true
            else -> false
        }
    val suppressCrossfade: Boolean
        get() = status.value.requested
    fun setRequested(enabled: Boolean) {
        requestHandler?.invoke(enabled) ?: update(
            PureAudioStatus(message = "Start the player before enabling Pure Audio.")
        )
    }
    internal fun update(value: PureAudioStatus) { mutableStatus.value = value }
}

/** Only negotiate the exact 16-bit decoder output that this Media3 sink sends unchanged. */
internal data class PurePcmFormat(val rate: Int, val channels: Int, val encoding: Int) {
    val channelMask: Int get() = when (channels) {
        1 -> AudioFormat.CHANNEL_OUT_MONO
        2 -> AudioFormat.CHANNEL_OUT_STEREO
        else -> 0
    }

    fun eligible(raw: Boolean, identityMapping: Boolean, speed: Float, pitch: Float, volume: Float, skipSilence: Boolean): Boolean =
        raw && identityMapping && rate > 0 && channels in 1..2 &&
            encoding == C.ENCODING_PCM_16BIT && speed == 1f && pitch == 1f &&
            volume == 1f && !skipSilence

    fun matches(rate: Int, mask: Int, encoding: Int): Boolean =
        this.rate == rate && channelMask == mask && this.encoding == encoding
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
internal class PureAudioController(context: Context, private val runtime: PlaybackRuntime) : AutoCloseable {
    private val manager = context.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var systemEffects: (Boolean) -> Unit = {}
    @Volatile private var enabled = false
    @Volatile private var blockWrites = false
    @Volatile private var closed = false
    private var revision = 0L
    @Volatile private var negotiated: PurePcmFormat? = null
    @Volatile private var device: AudioDeviceInfo? = null
    private var lease: MixerLease? = if (Build.VERSION.SDK_INT >= 34) MixerLease(manager) else null
    private val request: (Boolean) -> Unit = { value -> main.post { changeRequest(value) } }

    fun bind(value: ExoPlayer, suspendEffects: (Boolean) -> Unit) {
        player = value
        systemEffects = suspendEffects
        PureAudioState.requestHandler = request
        // Poll while negotiated: Media3 exposes the created AudioTrack via the
        // tracking provider but the physical route may be unknown until play.
        main.postDelayed(routeCheck, 750)
    }

    private val routeCheck = object : Runnable {
        override fun run() {
            if (closed) return
            if (negotiated != null) verifyRoutedTrack()
            main.postDelayed(this, 750)
        }
    }

    private fun changeRequest(value: Boolean) {
        val exo = player ?: return
        if (closed) return
        if (value && exo.playWhenReady) {
            if (!enabled) PureAudioState.update(PureAudioStatus(message = "Pause playback before enabling Pure Audio."))
            return
        }
        if (enabled == value) return
        if (value) {
            if (Build.VERSION.SDK_INT < 34) {
                PureAudioState.update(PureAudioStatus(PureAudioPhase.UNSUPPORTED, "USB mixer negotiation requires Android 14 or later."))
                return
            }
            if (selectedUsb() == null) {
                PureAudioState.update(PureAudioStatus(PureAudioPhase.UNSUPPORTED, "Connect and select a compatible USB DAC. Normal playback restored."))
                return
            }
        }
        exo.pause()
        synchronized(this) {
            revision++
            enabled = value
            blockWrites = true
            releaseLease()
            PureAudioState.update(
                if (value) PureAudioStatus(PureAudioPhase.WAITING, "Waiting for a decoded PCM format and a compatible USB output.", requested = true)
                else PureAudioStatus()
            )
        }
        systemEffects(value)
        runtime.resetSignalMetrics()
        // Stop releases the existing AudioTrack while preserving queue/position.
        // Prepare negotiates the mixer before creating the next AudioTrack.
        exo.stop()
        if (exo.currentMediaItem != null) exo.prepare()
    }

    @Synchronized fun prepare(format: Format, outputChannels: IntArray?, speed: Float, pitch: Float, volume: Float, skipSilence: Boolean): Boolean {
        blockWrites = false
        if (!enabled || closed) return false
        val pcm = PurePcmFormat(format.sampleRate, format.channelCount, format.pcmEncoding)
        val identity = outputChannels == null ||
            (outputChannels.size == pcm.channels && outputChannels.indices.all { outputChannels[it] == it })
        val wasBypassing = negotiated != null
        if (!pcm.eligible(format.sampleMimeType == MimeTypes.AUDIO_RAW, identity, speed, pitch, volume, skipSilence)) {
            fail("This decoded format or playback setting is not eligible. Use 16-bit mono/stereo PCM, normal speed, no silence skipping.", wasBypassing)
            return false
        }
        if (Build.VERSION.SDK_INT < 34) {
            fail("USB mixer negotiation requires Android 14 or later.", wasBypassing)
            return false
        }
        val route = selectedUsb()
        if (route == null) {
            fail("Connect and select a compatible USB DAC. Normal playback restored.", wasBypassing)
            return false
        }
        // Keep a valid matching lease across track transitions in the same format.
        if (negotiated == pcm && device?.id == route.id && lease?.stillOwned() == true) return true
        if (wasBypassing) {
            fail("The decoded format or USB output changed. Playback paused; enable Pure Audio again for the new format.", true)
            return false
        }
        releaseLease()
        if (lease?.acquire(route, pcm) != true) {
            fail("The USB output did not accept the exact bit-perfect mixer format. Normal playback restored.", wasBypassing)
            return false
        }
        negotiated = pcm
        device = route
        PureAudioState.update(
            PureAudioStatus(PureAudioPhase.REQUEST_ACCEPTED,
                "Android accepted the exact bit-perfect mixer preference. Waiting for the output track.",
                pcm.rate, pcm.channels, pcm.encoding, route.productName.toString(), true)
        )
        return true
    }

    @RequiresApi(34)
    private fun selectedUsb(): AudioDeviceInfo? =
        runCatching { manager.getAudioDevicesForAttributes(MixerLease.MEDIA_ATTRIBUTES) }.getOrNull()
            ?.singleOrNull()?.takeIf { it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY }

    @Synchronized private fun releaseLease() {
        lease?.clear()
        negotiated = null
        device = null
    }

    /** Invoked by the audio sink after the actual output AudioTrack is created. */
    @Synchronized fun trackInitialized(config: AudioSink.AudioTrackConfig) {
        val expected = negotiated ?: return
        if (config.tunneling || config.offload || !expected.matches(config.sampleRate, config.channelConfig, config.encoding)) {
            fail("Actual AudioTrack format does not match the requested USB mixer. Playback paused.", true)
            return
        }
        PureAudioState.update(PureAudioState.status.value.copy(
            phase = PureAudioPhase.TRACK_CONFIGURED,
            message = "AudioTrack format matches the accepted USB mixer. Waiting for actual route confirmation.",
        ))
    }

    @Synchronized private fun verifyRoutedTrack() {
        val expected = negotiated ?: return
        val route = device ?: return
        if (lease?.stillOwned() != true) {
            fail("Android changed the mixer preference. Playback paused; normal playback restored.", true)
            return
        }
        if (PureAudioState.status.value.phase != PureAudioPhase.TRACK_CONFIGURED) return
        val track = SignalPathTracker.currentAudioTrack() ?: return
        val trackFormat = runCatching { track.format }.getOrNull() ?: return
        if (!expected.matches(trackFormat.sampleRate, trackFormat.channelMask, trackFormat.encoding)) {
            fail("Output format changed. Playback paused; normal playback restored.", true)
            return
        }
        if (track.playState != android.media.AudioTrack.PLAYSTATE_PLAYING) return
        val actualRoutes = runCatching {
            if (Build.VERSION.SDK_INT >= 36) track.routedDevices else listOfNotNull(track.routedDevice)
        }.getOrNull() ?: return
        if (actualRoutes.isEmpty()) return
        if (actualRoutes.size != 1 || actualRoutes.first().id != route.id) {
            fail("Audio is no longer routed only to the selected USB DAC. Playback paused.", true)
            return
        }
        PureAudioState.update(PureAudioState.status.value.copy(
            phase = PureAudioPhase.TRACK_CONFIGURED,
            message = "Exact AudioTrack format and USB route match the accepted bit-perfect mixer. DAC internals are not measurable.",
        ))
    }

    fun onOutputChanged() {
        main.post {
            synchronized(this) {
                val expected = device ?: return@synchronized
                val present = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.id == expected.id }
                if (!present) fail("USB DAC disconnected. Playback paused; normal playback restored.", true)
                else verifyRoutedTrack()
            }
        }
    }

    @Synchronized fun settingsChanged(speed: Float, pitch: Float, volume: Float, skipSilence: Boolean) {
        if (enabled && (speed != 1f || pitch != 1f || volume != 1f || skipSilence)) {
            fail("Playback adjustment requires the normal processing path. Playback paused.", negotiated != null)
        }
    }

    @Synchronized private fun fail(message: String, restart: Boolean) {
        enabled = false
        releaseLease()
        blockWrites = restart
        val version = ++revision
        PureAudioState.update(PureAudioStatus(PureAudioPhase.UNSUPPORTED, message))
        main.post {
            if (closed || version != revision) return@post
            val exo = player ?: return@post
            if (restart) {
                exo.pause()
                exo.stop()
            }
            systemEffects(false)
            runtime.resetSignalMetrics()
            if (restart && exo.currentMediaItem != null) exo.prepare()
        }
    }

    fun mayWrite(): Boolean = !blockWrites

    @Synchronized fun resetSink() {
        releaseLease()
        blockWrites = false
        if (enabled) PureAudioState.update(PureAudioStatus(PureAudioPhase.WAITING,
            "Waiting for the next decoded PCM format.", requested = true))
    }

    override fun close() {
        closed = true
        main.removeCallbacks(routeCheck)
        if (PureAudioState.requestHandler === request) PureAudioState.requestHandler = null
        synchronized(this) {
            enabled = false
            releaseLease()
            lease = null
        }
        PureAudioState.update(PureAudioStatus())
        player = null
    }
}

/** Never replace an unrelated mixer request, and clear only our own current preference. */
@RequiresApi(34)
private class MixerLease(private val manager: AudioManager) {
    private var route: AudioDeviceInfo? = null
    private var owned: AudioMixerAttributes? = null

    fun acquire(device: AudioDeviceInfo, pcm: PurePcmFormat): Boolean = runCatching {
        if (manager.getPreferredMixerAttributes(MEDIA_ATTRIBUTES, device) != null) return false
        val choice = manager.getSupportedMixerAttributes(device).firstOrNull {
            it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT &&
                pcm.matches(it.format.sampleRate, it.format.channelMask, it.format.encoding)
        } ?: return false
        if (!manager.setPreferredMixerAttributes(MEDIA_ATTRIBUTES, device, choice)) return false
        route = device
        owned = choice
        if (!stillOwned()) {
            clear()
            false
        } else true
    }.getOrDefault(false)

    fun stillOwned(): Boolean = runCatching {
        val device = route ?: return false
        val value = owned ?: return false
        manager.getPreferredMixerAttributes(MEDIA_ATTRIBUTES, device) == value
    }.getOrDefault(false)

    fun clear() {
        val device = route
        if (device != null && stillOwned()) runCatching { manager.clearPreferredMixerAttributes(MEDIA_ATTRIBUTES, device) }
        route = null
        owned = null
    }

    companion object {
        val MEDIA_ATTRIBUTES = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    }
}

/**
 * Media3 processes only active custom processors. In Pure Audio the gate
 * returns NOT_SET at configuration time: decoded PCM never enters any
 * Smart Gain/DSP buffers, and native processors never claim to be bypassed
 * merely because their gains happen to be zero.
 */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
private class PureProcessorGate(private val delegate: AudioProcessor, private val bypass: () -> Boolean) : AudioProcessor by delegate {
    private var gated = false
    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        gated = bypass()
        if (gated) {
            delegate.reset()
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return delegate.configure(inputAudioFormat)
    }
    override fun isActive(): Boolean = !gated && delegate.isActive
    override fun flush() {
        if (!gated) delegate.flush()
    }
    override fun reset() {
        delegate.reset()
        gated = false
    }
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
internal class PureAudioRenderersFactory(
    context: Context,
    private val controller: PureAudioController,
    private vararg val processors: AudioProcessor,
) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink {
        // Only our supported raw 16-bit decoder path can use bit-perfect mixer.
        var bypass = false
        val wrapped = processors.map { PureProcessorGate(it) { bypass } }.toTypedArray()
        val sink = DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(wrapped)
            .setAudioTrackProvider(SignalPathAudioTrackProvider())
            .build()
        return object : ForwardingAudioSink(sink) {
            private var speed = 1f
            private var pitch = 1f
            private var volume = 1f
            private var skipSilence = false
            override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
                bypass = controller.prepare(inputFormat, outputChannels, speed, pitch, volume, skipSilence)
                super.configure(inputFormat, specifiedBufferSize, outputChannels)
                SignalPathTracker.reportSinkInput(inputFormat)
            }

            override fun setListener(listener: AudioSink.Listener) {
                super.setListener(object : AudioSink.Listener by listener {
                    override fun onAudioTrackInitialized(audioTrackConfig: AudioSink.AudioTrackConfig) {
                        controller.trackInitialized(audioTrackConfig)
                        listener.onAudioTrackInitialized(audioTrackConfig)
                    }
                })
            }

            override fun handleBuffer(buffer: java.nio.ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
                if (!controller.mayWrite()) return false
                return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
            }

            override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
                speed = playbackParameters.speed
                pitch = playbackParameters.pitch
                controller.settingsChanged(speed, pitch, volume, skipSilence)
                super.setPlaybackParameters(playbackParameters)
            }

            override fun setVolume(volume: Float) {
                this.volume = volume
                controller.settingsChanged(speed, pitch, volume, skipSilence)
                super.setVolume(volume)
            }

            override fun setSkipSilenceEnabled(skipSilenceEnabled: Boolean) {
                skipSilence = skipSilenceEnabled
                controller.settingsChanged(speed, pitch, volume, skipSilence)
                super.setSkipSilenceEnabled(skipSilenceEnabled)
            }

            override fun reset() {
                super.reset()
                bypass = false
                controller.resetSink()
                SignalPathTracker.clearSinkInput()
            }

            override fun release() {
                super.release()
                bypass = false
                controller.resetSink()
                SignalPathTracker.clearSinkInput()
            }
        }
    }
}
