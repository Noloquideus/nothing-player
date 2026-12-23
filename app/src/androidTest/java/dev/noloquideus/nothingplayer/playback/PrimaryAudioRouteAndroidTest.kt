package dev.noloquideus.nothingplayer.playback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Use a short silent PCM track; verify the tracker reports only the supplied AudioTrack. */
@RunWith(AndroidJUnit4::class)
class PrimaryAudioRouteAndroidTest {
    @Test fun ownTrackRouteIsReadFromAudioTrack() {
        val rate = 44_100
        val bytes = rate * 2 * 3
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bytes)
            .build()
        try {
            assertEquals(bytes, track.write(ByteArray(bytes), 0, bytes))
            assertEquals(AudioTrack.STATE_INITIALIZED, track.state)
            val before = SignalPathTracker.routeChanges.value
            SignalPathTracker.reportTrack(track)
            assertTrue(SignalPathTracker.routeChanges.value > before)
            track.play()
            val deadline = System.currentTimeMillis() + 2_000
            while (SignalPathTracker.currentOutputDevices().isEmpty() && System.currentTimeMillis() < deadline) {
                Thread.sleep(20)
            }
            assertNotNull(SignalPathTracker.currentAudioTrack())
            val expected = if (Build.VERSION.SDK_INT >= 36) track.routedDevices else listOfNotNull(track.routedDevice)
            assertTrue("System did not report a route for the silent track", expected.isNotEmpty())
            assertEquals(expected.map { it.id }.toSet(), SignalPathTracker.currentOutputDevices().map { it.id }.toSet())
        } finally {
            runCatching { track.stop() }
            track.release()
        }
        assertTrue(SignalPathTracker.currentOutputDevices().isEmpty())
    }
}
