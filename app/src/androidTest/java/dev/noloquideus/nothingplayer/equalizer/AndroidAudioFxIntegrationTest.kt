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
            val settings = EqualizerSettings(enabled = true, preampDb = -3f, bassBoostDb = 2f, clarityEnabled = true, loudnessEnabled = true,
                dynamicBassEnabled = true, compressorEnabled = true, limiterEnabled = true).withEngine(AudioEngineType.ANDROID_AUDIO_FX)
            assertTrue("System EQ preparation failed", controller.attach(track.audioSessionId, settings, activate = false))
            assertTrue("System EQ activation failed", controller.attach(track.audioSessionId, settings, activate = true))
            val status = DspRuntimeStatusRegistry.statuses.value.getValue(AudioEngineType.ANDROID_AUDIO_FX)
            Log.i("AudioFxIntegration", "${status.state}: ${status.message}; dynamics=${AndroidAudioFxController.dynamicsSupport.value}")
            assertTrue(status.state == DspRuntimeState.ACTIVE || status.state == DspRuntimeState.FALLBACK)
            assertTrue("System effects did not disarm", controller.apply(settings.copy(enabled = false), activate = false))
        } finally {
            controller.release()
            track.release()
        }
    }
}
