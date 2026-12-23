package dev.noloquideus.nothingplayer.playback

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.noloquideus.nothingplayer.equalizer.EqualizerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** Real ExoPlayer timeline and temporary silent PCM; never use the user's music or volume. */
@RunWith(AndroidJUnit4::class)
class CrossfadePlaybackAndroidTest {
    @Test fun automaticTransitionContinuesWithCrossfadeEnabled() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val first = File.createTempFile("crossfade-first", ".wav", context.cacheDir)
        val second = File.createTempFile("crossfade-second", ".wav", context.cacheDir)
        writeSilence(first, 3)
        writeSilence(second, 5)
        val finished = CountDownLatch(1)
        val sawFade = AtomicBoolean(false)
        val observed = AtomicReference<String?>(null)
        var cleanup: (() -> Unit)? = null
        try {
            instrumentation.runOnMainSync {
                val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
                val player = ExoPlayer.Builder(context).build()
                cleanup = { scope.cancel(); player.release() }
                player.volume = 0f
                val crossfade = CrossfadeController(
                    context, PlaybackRuntime(), scope, { player }, { ResolvedCrossfade(true, 1_000L, false) },
                    { CrossfadePreset.LINEAR }, { emptyMap() }, { null }, { EqualizerSettings() }, { 0f },
                )
                cleanup = { scope.cancel(); crossfade.close(); player.release() }
                player.addListener(object : Player.Listener {
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        crossfade.onMediaItemTransition(player, mediaItem, reason)
                    }
                })
                player.setMediaItems(listOf(item(first, "first"), item(second, "second")))
                player.prepare()
                player.play()
                scope.launch {
                    while (isActive) {
                        crossfade.maybeStart(player)
                        if (crossfade.visualProgress != null) sawFade.set(true)
                        if (player.currentMediaItem?.mediaId == "second" && player.isPlaying && player.currentPosition > 200L) {
                            observed.set(player.currentMediaItem?.mediaId)
                            finished.countDown()
                            break
                        }
                        delay(25L)
                    }
                }
            }
            assertTrue("Queue stalled at first track", finished.await(12, TimeUnit.SECONDS))
            assertEquals("second", observed.get())
            assertTrue("Overlap never started", sawFade.get())
        } finally {
            instrumentation.runOnMainSync {
                cleanup?.invoke()
            }
            first.delete()
            second.delete()
        }
    }

    private fun item(file: File, id: String): MediaItem = MediaItem.Builder().setMediaId(id).setUri(Uri.fromFile(file)).build()

    private fun writeSilence(file: File, seconds: Int) {
        val rate = 44_100
        val bytes = rate * seconds * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray()).putInt(bytes + 36).put("WAVEfmt ".toByteArray()).putInt(16)
        header.putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        header.put("data".toByteArray()).putInt(bytes)
        file.outputStream().use { out -> out.write(header.array()); out.write(ByteArray(bytes)) }
    }
}
