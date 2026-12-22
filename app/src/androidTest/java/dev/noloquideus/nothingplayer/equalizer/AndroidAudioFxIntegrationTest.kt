package dev.noloquideus.nothingplayer.equalizer

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidAudioFxIntegrationTest {
    @Test fun sessionScopedToneAndDynamicsCanBePreparedActivatedAndDisarmed() {
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(48_000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(AudioTrack.getMinBufferSize(48_000, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(4096))
            .build()
        val controller = AndroidAudioFxController()
        try {
            assertTrue(track.audioSessionId > 0)
            track.setVolume(0f)
            track.play()
            track.write(ShortArray(2048), 0, 2048, AudioTrack.WRITE_NON_BLOCKING)
            val flat = EqualizerSettings(enabled = true, limiterEnabled = true).withEngine(AudioEngineType.ANDROID_AUDIO_FX)
            val profiles = listOf(
                flat, // limiter only, the real-world regression on Nothing OS
                flat.copy(dynamicBassEnabled = true),
                flat.copy(compressorEnabled = true),
                flat.copy(preampDb = -3f, bassBoostDb = 2f, clarityEnabled = true, loudnessEnabled = true,
                    dynamicBassEnabled = true, compressorEnabled = true),
                flat.copy(limiterEnabled = false),
                flat,
            )
            val advertised = AndroidAudioFxController.dynamicsSupport.value.available
            assertTrue("System EQ preparation failed", controller.attach(track.audioSessionId, flat, activate = false))
            profiles.forEachIndexed { index, settings ->
                assertTrue("System EQ activation failed for profile " + index, controller.attach(track.audioSessionId, settings, activate = true))
                val status = DspRuntimeStatusRegistry.statuses.value.getValue(AudioEngineType.ANDROID_AUDIO_FX)
                Log.i("AudioFxIntegration", "profile #" + index + ": " + status.state + ": " + status.message)
                assertTrue(status.state == DspRuntimeState.ACTIVE || status.state == DspRuntimeState.FALLBACK)
                if (advertised) assertEquals("Advertised dynamics rejected profile " + index + ": " + status.message,
                    DspRuntimeState.ACTIVE, status.state)
            }
            assertTrue("System effects did not disarm", controller.apply(flat.copy(enabled = false), activate = false))
        } finally {
            controller.release()
            runCatching { track.stop() }
            track.release()
        }
    }
}
